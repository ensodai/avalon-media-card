package org.ensodai.avalonmediacard.plugin.recommendation.calculator

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.ClickstreamEventType
import org.ensodai.avalonmediacard.contract.model.ClickstreamPayload
import org.ensodai.avalonmediacard.contract.model.ClickstreamTargetType
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.TelemetryEvent
import org.ensodai.avalonmediacard.contract.model.UserMovieItem
import org.ensodai.avalonmediacard.contract.plugins.PluginContext

internal class AffinityMediaCache(
    private val context: PluginContext
) {
    private val cache = mutableMapOf<String, MediaMetadata?>()

    suspend fun preload(events: List<TelemetryEvent>, userMovies: List<UserMovieItem>) {
        val keysToFetch = collectMediaKeys(events, userMovies)
        if (keysToFetch.isEmpty()) return

        suspendRunCatching {
            context.catalog.getMediaDetailsBatch(
                keys = keysToFetch.toList(),
                requireSeasons = false,
                requireVideos = false
            )
        }.onSuccess { batch ->
            batch.forEach { (key, meta) -> cache[cacheKeyFor(key)] = meta }
        }.onFailure { error ->
            context.logger.error("Failed to fetch batch metadata", error)
        }
    }

    suspend fun getOrFetch(mediaKey: MediaKey): MediaMetadata? {
        val cacheKey = cacheKeyFor(mediaKey)
        if (cache.containsKey(cacheKey)) {
            return cache[cacheKey]
        }

        val fetched = suspendRunCatching {
            context.catalog.getMediaDetails(mediaKey, requireSeasons = false, requireVideos = false)
        }.onFailure { error ->
            context.logger.warn("Failed to fetch metadata for $cacheKey: ${error.message.orEmpty()}")
        }.getOrNull()

        cache[cacheKey] = fetched
        return fetched
    }

    fun getCached(mediaKey: MediaKey): MediaMetadata? = cache[cacheKeyFor(mediaKey)]

    private fun collectMediaKeys(
        events: List<TelemetryEvent>,
        userMovies: List<UserMovieItem>
    ): Set<MediaKey> = buildSet {
        events.forEach { event -> addKeysFromEvent(event) }
        userMovies.forEach { userMovie -> add(userMovie.toMediaKey()) }
    }

    private fun MutableSet<MediaKey>.addKeysFromEvent(event: TelemetryEvent) {
        if (event.eventType == ClickstreamEventType.IMPRESSION_BATCH) {
            val payload = event.payload as? ClickstreamPayload.ImpressionBatch ?: return
            payload.items.forEach { item ->
                toMediaKeyOrNull(item.targetType, item.id)?.let(::add)
            }
        } else {
            val targetId = event.targetId ?: return
            val targetType = event.targetType ?: ClickstreamTargetType.MEDIA_MOVIE
            toMediaKeyOrNull(targetType, targetId)?.let(::add)
        }
    }
}

internal fun toMediaKeyOrNull(targetType: ClickstreamTargetType, targetId: String): MediaKey? =
    when (targetType) {
        ClickstreamTargetType.MEDIA_MOVIE -> MediaKey(MediaProvider.Tmdb, EntityType.MOVIE, targetId)
        ClickstreamTargetType.MEDIA_TV -> MediaKey(MediaProvider.Tmdb, EntityType.TV, targetId)
        ClickstreamTargetType.PERSON,
        ClickstreamTargetType.GENRE,
        ClickstreamTargetType.UI_ELEMENT -> null
    }

internal fun UserMovieItem.toMediaKey(): MediaKey {
    val entityType = when (mediaType) {
        MediaType.TV -> EntityType.TV
        MediaType.MOVIE -> EntityType.MOVIE
    }
    return MediaKey(MediaProvider.Tmdb, entityType, mediaId)
}

private fun cacheKeyFor(mediaKey: MediaKey): String = "${mediaKey.type}:${mediaKey.id}"
