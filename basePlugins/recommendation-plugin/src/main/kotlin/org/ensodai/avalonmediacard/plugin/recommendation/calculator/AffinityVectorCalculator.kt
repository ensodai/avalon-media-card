package org.ensodai.avalonmediacard.plugin.recommendation.calculator

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.AffinityVector
import org.ensodai.avalonmediacard.contract.model.ClickstreamEventType
import org.ensodai.avalonmediacard.contract.model.ClickstreamPayload
import org.ensodai.avalonmediacard.contract.model.ClickstreamTargetType
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.model.TelemetryEvent
import org.ensodai.avalonmediacard.contract.model.UserMovieItem
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.Uuid

private const val MAX_TELEMETRY_EVENTS = 2000
private const val HOURS_IN_DAY = 24.0
private const val RECENT_BINGE_DAYS = 2.0
private const val DEEP_SCROLL_THRESHOLD = 0.8
private const val DEEP_SCROLL_POSITION_INDEX = 20
private const val MAX_RECENT_WATCHED_IDS = 50

/**
 * Heavy calculator for user affinity vector. Fetches telemetry and explicit user library data,
 * preloads metadata into an in-memory cache, projects weighted signals across all target spaces,
 * and stores the normalized vector.
 */
class AffinityVectorCalculator(
    private val context: PluginContext
) {
    suspend fun recalculateVector(userId: Uuid) {
        val currentEventCount = context.affinityStore.getUserEventCount(userId)
        val cachedEventCount = context.affinityStore.getCachedEventCount(userId)

        if (cachedEventCount != null && currentEventCount == cachedEventCount) {
            context.logger.info(
                "Skip recalculating vector for user $userId: no new events (events=$currentEventCount)"
            )
            return
        }

        context.logger.info(
            "Recalculating affinity vector for user $userId (events: ${cachedEventCount ?: 0} -> $currentEventCount)"
        )

        val events = fetchTelemetryEvents(userId)
        val userMovies = fetchUserMovies(userId)
        if (events.isEmpty() && userMovies.isEmpty()) {
            context.affinityStore.saveVector(userId, AffinityVector(), 0)
            return
        }

        val now = Clock.System.now()
        val mediaCache = AffinityMediaCache(context).apply { preload(events, userMovies) }
        val accumulator = AffinityScoreAccumulator()

        processTelemetryEvents(events, now, mediaCache, accumulator)
        processUserMovies(userMovies, now, mediaCache, accumulator)

        val vector = accumulator.toAffinityVector(
            recentWatchedIds = extractRecentWatchedIds(userMovies),
            sessionBingeVector = computeSessionBingeVector(events, now, mediaCache)
        )

        context.affinityStore.saveVector(userId, vector, currentEventCount)
        context.feedCache.invalidateUser(userId)
        context.logger.info("Successfully recalculated vector for user $userId. RESULT: $vector")
    }

    private suspend fun fetchTelemetryEvents(userId: Uuid): List<TelemetryEvent> =
        suspendRunCatching { context.telemetry.getUserEvents(userId, limit = MAX_TELEMETRY_EVENTS) }
            .onFailure { error -> context.logger.error("Failed to fetch telemetry for user $userId", error) }
            .getOrDefault(emptyList())

    private suspend fun fetchUserMovies(userId: Uuid): List<UserMovieItem> =
        suspendRunCatching { context.userMovies.getUserMovies(userId) }
            .onFailure { error -> context.logger.error("Failed to fetch user movies for user $userId", error) }
            .getOrDefault(emptyList())

    private suspend fun processTelemetryEvents(
        events: List<TelemetryEvent>,
        now: Instant,
        mediaCache: AffinityMediaCache,
        accumulator: AffinityScoreAccumulator
    ) {
        for (event in events) {
            val targets = extractTargets(event)
            val daysAgo = calculateDaysAgo(event.timestamp, now)
            for ((targetId, targetType) in targets) {
                projectSingleEventTarget(event, targetId, targetType, daysAgo, mediaCache, accumulator)
            }
        }
    }

    private suspend fun projectSingleEventTarget(
        event: TelemetryEvent,
        targetId: String,
        targetType: ClickstreamTargetType,
        daysAgo: Double,
        mediaCache: AffinityMediaCache,
        accumulator: AffinityScoreAccumulator
    ) {
        if (targetType == ClickstreamTargetType.PERSON) {
            val wBase = RecSysConstants.EVENT_WEIGHTS[event.eventType] ?: 1.0
            val wContext = RecSysConstants.CONTEXT_WEIGHTS[event.context] ?: 1.0
            val eventScore = wBase * wContext * calculateDwellTimeMultiplier(event.dwellTimeMs)
            accumulator.projectPersonSignal(targetId, eventScore, daysAgo)
        } else {
            val mediaKey = toMediaKeyOrNull(targetType, targetId)
            val mediaInfo = mediaKey?.let { mediaCache.getOrFetch(it) }
            if (mediaKey != null && mediaInfo != null) {
                val eventScore = calculateMediaEventScore(event)
                accumulator.projectMediaSignal(mediaKey, mediaInfo, eventScore, daysAgo)
            }
        }
    }

    private suspend fun processUserMovies(
        userMovies: List<UserMovieItem>,
        now: Instant,
        mediaCache: AffinityMediaCache,
        accumulator: AffinityScoreAccumulator
    ) {
        for (userMovie in userMovies) {
            val explicitScore = getStatusWeight(userMovie.status) +
                calculateRatingWeight(userMovie.userRating) +
                calculateWatchProgressWeight(userMovie.progressSeconds, userMovie.durationSeconds) +
                getCollectionWeight(userMovie.inCollection)
            if (explicitScore != 0.0) {
                val mediaKey = userMovie.toMediaKey()
                val mediaInfo = mediaCache.getOrFetch(mediaKey)
                if (mediaInfo != null) {
                    val daysAgo = (now - userMovie.lastWatchedAt).inWholeHours / HOURS_IN_DAY
                    accumulator.projectMediaSignal(mediaKey, mediaInfo, explicitScore, daysAgo)
                }
            }
        }
    }

    private fun computeSessionBingeVector(
        events: List<TelemetryEvent>,
        now: Instant,
        mediaCache: AffinityMediaCache
    ): Map<String, Double> {
        val rawBinge = mutableMapOf<String, Double>()
        events.asSequence()
            .filter { calculateDaysAgo(it.timestamp, now) <= RECENT_BINGE_DAYS }
            .filter { it.targetType == ClickstreamTargetType.MEDIA_MOVIE }
            .mapNotNull { event ->
                val targetId = event.targetId ?: return@mapNotNull null
                mediaCache.getCached(MediaKey(MediaProvider.Tmdb, EntityType.MOVIE, targetId))
            }
            .flatMap { it.genres.asSequence() }
            .forEach { genre ->
                val gKey = genre.id.toString()
                rawBinge[gKey] = (rawBinge[gKey] ?: 0.0) + 1.0
            }

        val maxCount = rawBinge.values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
        return rawBinge.mapValues { it.value / maxCount }
    }

    private fun extractRecentWatchedIds(userMovies: List<UserMovieItem>): List<String> =
        userMovies
            .filter { it.status == MediaStatus.COMPLETED || it.status == MediaStatus.WATCHING }
            .sortedByDescending { it.lastWatchedAt }
            .take(MAX_RECENT_WATCHED_IDS)
            .map { it.mediaId }
}

private fun extractTargets(event: TelemetryEvent): List<Pair<String, ClickstreamTargetType>> =
    if (event.eventType == ClickstreamEventType.IMPRESSION_BATCH) {
        val payload = event.payload as? ClickstreamPayload.ImpressionBatch
        payload?.items?.map { it.id to it.targetType }.orEmpty()
    } else {
        val targetId = event.targetId
        if (targetId != null) {
            listOf(targetId to (event.targetType ?: ClickstreamTargetType.MEDIA_MOVIE))
        } else {
            emptyList()
        }
    }

private fun calculateMediaEventScore(event: TelemetryEvent): Double {
    val wBase = RecSysConstants.EVENT_WEIGHTS[event.eventType] ?: 1.0
    val wContext = RecSysConstants.CONTEXT_WEIGHTS[event.context] ?: 1.0
    val dwellMultiplier = calculateDwellTimeMultiplier(event.dwellTimeMs)

    return when (event.eventType) {
        ClickstreamEventType.PLAYBACK_STOP -> {
            val payload = event.payload as? ClickstreamPayload.PlaybackStop
            if (payload != null) {
                calculateWatchProgressWeightFromRatio(payload.completionPercentage) * wContext
            } else {
                wBase * wContext
            }
        }

        ClickstreamEventType.SCROLL -> {
            val payload = event.payload as? ClickstreamPayload.ScrollDepth
            val posMultiplier = if (payload != null && payload.maxScrollDepthPercentage >= DEEP_SCROLL_THRESHOLD) {
                calculatePositionMultiplier(DEEP_SCROLL_POSITION_INDEX)
            } else {
                1.0
            }
            wBase * wContext * posMultiplier * dwellMultiplier
        }

        ClickstreamEventType.CLICK,
        ClickstreamEventType.PAGE_VIEW,
        ClickstreamEventType.SEARCH,
        ClickstreamEventType.DWELL,
        ClickstreamEventType.IMPRESSION_BATCH -> {
            val payload = event.payload as? ClickstreamPayload.CarouselInteraction
            val posMultiplier = calculatePositionMultiplier(payload?.positionIndex)
            wBase * wContext * posMultiplier * dwellMultiplier
        }
    }
}

private fun calculateDaysAgo(timestamp: Instant?, now: Instant): Double =
    if (timestamp != null) (now - timestamp).inWholeHours / HOURS_IN_DAY else 0.0
