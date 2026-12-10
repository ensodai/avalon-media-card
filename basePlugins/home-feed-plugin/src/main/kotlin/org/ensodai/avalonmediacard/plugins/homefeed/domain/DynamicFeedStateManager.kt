package org.ensodai.avalonmediacard.plugins.homefeed.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.DynamicSection
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.model.TitleDisplayMode
import org.ensodai.avalonmediacard.contract.model.TmdbMovieDto
import org.ensodai.avalonmediacard.contract.model.resolveTargetLanguage
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.RecommendationEngine
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.milliseconds
import kotlin.uuid.Uuid

private const val MAX_DISCOVER_ATTEMPTS = 3
private const val RETRY_BACKOFF_BASE_MS = 1000L
private const val INITIAL_PAGE = 1
private const val SCOPE_DASHBOARD = "dashboard"
private const val FALLBACK_ERROR_MESSAGE = "Ошибка загрузки"

internal class DynamicFeedStateManager(
    private val context: PluginContext
) {
    private val dynamicSectionStatesMap = ConcurrentHashMap<String, MutableStateFlow<FeedSectionState>>()
    private val dynamicSectionPagesMap = ConcurrentHashMap<String, MutableStateFlow<Int>>()
    private val activeDynamicSections = ConcurrentHashMap<String, DynamicSection>()

    fun getDynamicSectionState(
        sectionId: String,
        userId: Uuid?,
        language: String
    ): MutableStateFlow<FeedSectionState> =
        dynamicSectionStatesMap.getOrPut(buildSectionCacheKey(sectionId, userId, language)) {
            MutableStateFlow(FeedSectionState.Loading)
        }

    fun getDynamicSectionPage(
        sectionId: String,
        userId: Uuid?,
        language: String
    ): MutableStateFlow<Int> =
        dynamicSectionPagesMap.getOrPut(buildSectionCacheKey(sectionId, userId, language)) {
            MutableStateFlow(INITIAL_PAGE)
        }

    fun registerActiveSection(section: DynamicSection, userId: Uuid?, language: String) {
        activeDynamicSections["${section.id}_${userId}_$language"] = section
    }

    fun findActiveSection(sectionId: String, userId: Uuid?, language: String): DynamicSection? =
        activeDynamicSections["${sectionId}_${userId}_$language"]
            ?: activeDynamicSections["${sectionId}_$userId"]

    suspend fun getOrGenerateSections(
        userId: Uuid,
        scopeName: String,
        language: String
    ): List<DynamicSection> {
        val dbSections = context.feedCache.getSections(userId, scopeName, language)
        return if (!dbSections.isNullOrEmpty()) {
            dbSections
        } else {
            val generated = generateSectionsForScope(userId, scopeName, language)
            if (generated.isNotEmpty()) {
                context.feedCache.saveSections(userId, scopeName, language, generated)
            }
            generated
        }
    }

    fun loadDynamicSectionInitial(section: DynamicSection, userId: Uuid?, language: String) {
        val flow = getDynamicSectionState(section.id, userId, language)
        val pageFlow = getDynamicSectionPage(section.id, userId, language)
        if (flow.value !is FeedSectionState.Loading && flow.value !is FeedSectionState.Error) return

        flow.value = FeedSectionState.Loading
        pageFlow.value = INITIAL_PAGE

        context.scope.launch {
            suspendRunCatching { fetchDynamicMovies(section, INITIAL_PAGE, language) }
                .onSuccess { movies -> flow.value = FeedSectionState.Success(movies) }
                .onFailure { error -> flow.value = FeedSectionState.Error(error.message ?: FALLBACK_ERROR_MESSAGE) }
        }
    }

    fun loadDynamicSectionPage(
        section: DynamicSection,
        page: Int,
        userId: Uuid?,
        language: String
    ) {
        val currentState = getDynamicSectionState(section.id, userId, language).value as? FeedSectionState.Success
        if (section.mediaIds.isNotEmpty() || currentState == null) return

        val flow = getDynamicSectionState(section.id, userId, language)
        context.scope.launch {
            suspendRunCatching { fetchDynamicMovies(section, page, language) }
                .onSuccess { newMovies ->
                    if (newMovies.isNotEmpty()) {
                        flow.value = FeedSectionState.Success((currentState.movies + newMovies).distinctBy { it.id })
                        getDynamicSectionPage(section.id, userId, language).value = page
                    }
                }
                .onFailure { error ->
                    context.logger.warn("Failed to load page $page for section ${section.id}: ${error.message}")
                }
        }
    }

    suspend fun fetchDynamicMovies(
        section: DynamicSection,
        page: Int,
        language: String
    ): List<TmdbMovieDto> = if (section.mediaIds.isNotEmpty()) {
        fetchBatchSectionMovies(section.mediaIds, page, language)
    } else {
        discoverWithRetry(section, page, language)
    }

    private suspend fun generateSectionsForScope(
        userId: Uuid,
        scopeName: String,
        language: String
    ): List<DynamicSection> {
        val engine = context.recommendations as? RecommendationEngine ?: return emptyList()
        return suspendRunCatching {
            if (scopeName == SCOPE_DASHBOARD) {
                engine.generateDashboard(userId, language)
            } else {
                engine.generateTab(userId, scopeName, language)
            }
        }.onFailure { error ->
            context.logger.warn("Failed to generate sections for $scopeName: ${error.message}")
        }.getOrDefault(emptyList())
    }

    private suspend fun fetchBatchSectionMovies(
        mediaIds: List<MediaKey>,
        page: Int,
        language: String
    ): List<TmdbMovieDto> {
        if (page > INITIAL_PAGE) return emptyList()
        val batchMap: Map<MediaKey, MediaMetadata> = suspendRunCatching {
            context.catalog.getMediaDetailsBatch(
                keys = mediaIds,
                requireSeasons = false,
                requireVideos = false,
                language = language
            )
        }.onFailure { error ->
            context.logger.warn("Failed to load media batch for section: ${error.message}")
        }.getOrDefault(emptyMap())

        return mediaIds.mapNotNull { key -> batchMap[key]?.toSectionMovieDto(key) }
    }

    private suspend fun discoverWithRetry(
        section: DynamicSection,
        page: Int,
        language: String
    ): List<TmdbMovieDto> {
        var lastError: Throwable? = null
        var movies: List<TmdbMovieDto>? = null
        for (attempt in 1..MAX_DISCOVER_ATTEMPTS) {
            val result = suspendRunCatching {
                context.catalog.discoverMediaByParams(section.queryParams, section.targetType, page, language)
            }
            if (result.isSuccess) {
                movies = result.getOrThrow()
                break
            }
            val error = result.exceptionOrNull()
            if (error is CancellationException) throw error
            lastError = error
            if (attempt < MAX_DISCOVER_ATTEMPTS) {
                delay((RETRY_BACKOFF_BASE_MS * attempt).milliseconds)
            }
        }
        return movies ?: throw (lastError ?: IllegalStateException("Discover failed for section ${section.id}"))
    }
}

internal suspend fun PluginContext.resolveDisplaySettings(userId: Uuid): UserDisplaySettings {
    val userSettings = suspendRunCatching { userGlobalSettings.getUserSettings(userId) }.getOrNull()
    return UserDisplaySettings(
        targetLanguage = userSettings.resolveTargetLanguage(),
        titleMode = userSettings?.titleMode ?: TitleDisplayMode.LOCALIZED
    )
}

private fun buildSectionCacheKey(sectionId: String, userId: Uuid?, language: String): String {
    val normLang = language.lowercase().substringBefore("-").substringBefore("_")
    return "${sectionId}_${userId}_$normLang"
}

private fun MediaMetadata.toSectionMovieDto(key: MediaKey): TmdbMovieDto = TmdbMovieDto(
    id = key.id.substringAfterLast(":").toIntOrNull() ?: 0,
    title = title,
    name = title,
    originalTitle = originalTitle,
    originalName = originalTitle,
    posterPath = posterUrl,
    backdropPath = backgroundUrl,
    releaseDate = releaseDate,
    voteAverage = rating?.toDoubleOrNull(),
    overview = description
)
