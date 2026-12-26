package org.ensodai.avalonmediacard.plugin.recommendation.interpreter

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.i18n.EmptyPluginI18n
import org.ensodai.avalonmediacard.contract.model.AffinityVector
import org.ensodai.avalonmediacard.contract.model.DynamicSection
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.plugin.recommendation.RecommendationI18nHelper
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.MovieTabBlueprints
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.TrendTabBlueprints
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.TvShowTabBlueprints
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

private const val MAX_SIDE_TAB_SHELVES = 15
private const val SECONDS_PER_DAY = 86_400
private const val SECONDS_PER_HOUR = 3_600
private const val HOURS_PER_DAY = 24
private const val MOSCOW_TZ_OFFSET_HOURS = 3
private const val MILLIS_PER_SECOND = 1_000
private const val DAYS_PER_WEEK = 7
private const val THURSDAY_EPOCH_OFFSET = 3
private const val SATURDAY_INDEX = 5
private const val SUNDAY_INDEX = 6

enum class SidebarTabScope {
    MOVIES,
    TV_SHOWS,
    TRENDS
}

/**
 * Специализированный генератор макетов для выделенных вкладок сайдбара.
 * Производит вычисление, трансляцию жанров, ранжирование атрибутов и дедупликацию.
 */
@OptIn(ExperimentalUuidApi::class)
class SideTabGenerator(
    private val pluginContext: PluginContext,
    private val movieBlueprints: List<InterpreterBlueprint> = MovieTabBlueprints,
    private val tvBlueprints: List<InterpreterBlueprint> = TvShowTabBlueprints,
    private val trendBlueprints: List<InterpreterBlueprint> = TrendTabBlueprints
) {

    suspend fun generateTab(userId: Uuid, scope: SidebarTabScope, language: String = "ru"): List<DynamicSection> {
        val context = buildInterpreterContext(userId, scope, language)
        val activeBlueprints = when (scope) {
            SidebarTabScope.MOVIES -> movieBlueprints
            SidebarTabScope.TV_SHOWS -> tvBlueprints
            SidebarTabScope.TRENDS -> trendBlueprints
        }
        val sortedSegments = activeBlueprints
            .mapNotNull { it.evaluate(context) }
            .sortedByDescending { it.relevanceScore }
        return orchestrateSideTabSections(sortedSegments, scope)
    }

    private suspend fun buildInterpreterContext(
        userId: Uuid,
        scope: SidebarTabScope,
        language: String
    ): InterpreterContext {
        val vector = loadAffinityVector(pluginContext, userId, scope)
        val (hour, isWeekend) = currentLocalTimeWindow()
        val targetEntityType = if (scope == SidebarTabScope.TV_SHOWS) EntityType.TV else EntityType.MOVIE
        val continueKeys = buildContinueWatchingKeys(pluginContext, userId, targetEntityType)
        val lastWatchedTitle = loadMediaTitleSafe(
            pluginContext,
            vector.recentWatchedIds.firstOrNull(),
            targetEntityType,
            language
        )
        val topActorName = loadPersonNameSafe(
            pluginContext,
            vector.actorWeights.maxByOrNull { it.value }?.key,
            language
        )
        val topDirectorName = loadPersonNameSafe(
            pluginContext,
            vector.directorWeights.maxByOrNull { it.value }?.key,
            language
        )
        return InterpreterContext(
            affinityVector = vector,
            topGenres = vector.genreWeights.entries.sortedByDescending { it.value }.map { it.key },
            topKeywords = vector.keywordWeights.entries.sortedByDescending { it.value }.map { it.key },
            localHour = hour,
            localizedGenres = loadLocalizedGenresSafe(pluginContext, language),
            isWeekend = isWeekend,
            lastWatchedTitle = lastWatchedTitle,
            topActorName = topActorName,
            topDirectorName = topDirectorName,
            continueWatchingKeys = continueKeys,
            i18n = if (pluginContext.i18n is EmptyPluginI18n) RecommendationI18nHelper.load() else pluginContext.i18n,
            locale = language
        )
    }
}

private fun currentLocalTimeWindow(): Pair<Int, Boolean> {
    val secondsSinceEpoch = Clock.System.now().toEpochMilliseconds() / MILLIS_PER_SECOND
    val daysSinceEpoch = secondsSinceEpoch / SECONDS_PER_DAY
    val dayOfWeekIndex = ((daysSinceEpoch + THURSDAY_EPOCH_OFFSET) % DAYS_PER_WEEK).toInt()
    val isWeekend = dayOfWeekIndex == SATURDAY_INDEX || dayOfWeekIndex == SUNDAY_INDEX
    val hour = (((secondsSinceEpoch % SECONDS_PER_DAY) / SECONDS_PER_HOUR).toInt() + MOSCOW_TZ_OFFSET_HOURS) %
        HOURS_PER_DAY
    return hour to isWeekend
}

private suspend fun loadAffinityVector(
    pluginContext: PluginContext,
    userId: Uuid,
    scope: SidebarTabScope
): AffinityVector = suspendRunCatching {
    pluginContext.affinityStore.getVector(userId) ?: AffinityVector()
}.getOrElse { e ->
    pluginContext.logger.error("Failed to read affinity vector for tab $scope, using empty", e)
    AffinityVector()
}

private suspend fun loadLocalizedGenresSafe(
    pluginContext: PluginContext,
    language: String
): Map<String, String> = suspendRunCatching {
    pluginContext.genreDictionary.getLocalizedGenres(language)
}.getOrElse { e ->
    pluginContext.logger.warn("SideTabGenerator: Failed to load genres for $language: ${e.message.orEmpty()}")
    emptyMap()
}

private suspend fun buildContinueWatchingKeys(
    pluginContext: PluginContext,
    userId: Uuid,
    targetEntityType: EntityType
): List<MediaKey> {
    val userMovies = suspendRunCatching {
        pluginContext.userMovies.getUserMovies(userId)
    }.getOrElse { e ->
        pluginContext.logger.warn("SideTabGenerator: Failed to load user movies for $userId: ${e.message.orEmpty()}")
        emptyList()
    }
    val expectedMediaType = if (targetEntityType == EntityType.TV) MediaType.TV else MediaType.MOVIE
    return userMovies
        .filter { it.mediaType == expectedMediaType && it.progressSeconds > 0 && it.status != MediaStatus.COMPLETED }
        .sortedByDescending { it.lastWatchedAt }
        .map { item ->
            val provider = if (item.catalogId == "tmdb") MediaProvider.Tmdb else MediaProvider.Custom(item.catalogId)
            MediaKey(provider, targetEntityType, item.mediaId)
        }
}

private suspend fun loadMediaTitleSafe(
    pluginContext: PluginContext,
    mediaId: String?,
    entityType: EntityType,
    language: String
): String? = mediaId?.let { id ->
    suspendRunCatching {
        val key = MediaKey(MediaProvider.Tmdb, entityType, id)
        pluginContext.catalog.getMediaDetails(key, requireSeasons = false, requireVideos = false, language = language)
            .title
    }.getOrElse { e ->
        pluginContext.logger.warn("SideTabGenerator: Failed to load media title for $id: ${e.message.orEmpty()}")
        null
    }
}

private suspend fun loadPersonNameSafe(
    pluginContext: PluginContext,
    personId: String?,
    language: String
): String? = personId?.let { id ->
    suspendRunCatching {
        val key = MediaKey(MediaProvider.Tmdb, EntityType.MOVIE, id)
        pluginContext.catalog.getPersonDetails(key, language = language).name
    }.getOrElse { e ->
        pluginContext.logger.warn("SideTabGenerator: Failed to load person $id: ${e.message.orEmpty()}")
        null
    }
}

private fun orchestrateSideTabSections(
    sortedSegments: List<SemanticSegment>,
    scope: SidebarTabScope
): List<DynamicSection> {
    val orchestratedSections = mutableListOf<DynamicSection>()
    val seenGenres = mutableSetOf<String>()
    val seenCompanies = mutableSetOf<String>()

    for ((index, segment) in sortedSegments.withIndex()) {
        if (orchestratedSections.size >= MAX_SIDE_TAB_SHELVES) break
        val genreParam = segment.queryParams["with_genres"]
        val companyParam = segment.queryParams["with_companies"]
        val hasDuplicate = (genreParam != null && genreParam in seenGenres) ||
            (companyParam != null && companyParam in seenCompanies)

        if (!hasDuplicate || segment.relevanceScore >= 1.0) {
            orchestratedSections.add(
                DynamicSection(
                    id = "${segment.blueprintId.lowercase()}_${scope.name.lowercase()}_$index",
                    title = segment.displayTitle,
                    description = segment.displaySubtitle,
                    type = segment.visualLayout,
                    targetType = segment.targetType,
                    weight = segment.relevanceScore,
                    queryParams = segment.queryParams,
                    mediaIds = segment.mediaIds
                )
            )
            genreParam?.let(seenGenres::add)
            companyParam?.let(seenCompanies::add)
        }
    }
    return orchestratedSections
}
