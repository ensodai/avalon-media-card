package org.ensodai.avalonmediacard.plugins.homefeed.domain

import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.milliseconds
import kotlin.uuid.Uuid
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

private const val MAX_DISCOVER_ATTEMPTS = 3
private const val RETRY_BACKOFF_BASE_MS = 1000L
private const val INITIAL_PAGE = 1
private const val SCOPE_DASHBOARD = "dashboard"
private const val FALLBACK_ERROR_MESSAGE = "Ошибка загрузки"

internal class DynamicFeedStateManager(
    private val context: PluginContext
) {
    private val dynamicSectionStatesMap = ConcurrentHashMap<SectionCacheKey, MutableStateFlow<FeedSectionState>>()
    private val dynamicSectionPagesMap = ConcurrentHashMap<SectionCacheKey, MutableStateFlow<Int>>()
    private val activeDynamicSections = ConcurrentHashMap<String, DynamicSection>()

    fun getDynamicSectionState(
        sectionId: SectionId,
        owner: SectionOwner,
        language: LanguageCode
    ): MutableStateFlow<FeedSectionState> =
        dynamicSectionStatesMap.getOrPut(buildSectionCacheKey(sectionId, owner, language)) {
            MutableStateFlow(FeedSectionState.Loading)
        }

    fun getDynamicSectionPage(
        sectionId: SectionId,
        owner: SectionOwner,
        language: LanguageCode
    ): MutableStateFlow<Int> =
        dynamicSectionPagesMap.getOrPut(buildSectionCacheKey(sectionId, owner, language)) {
            MutableStateFlow(INITIAL_PAGE)
        }

    fun registerActiveSection(section: DynamicSection, owner: SectionOwner, language: LanguageCode) {
        activeDynamicSections["${section.id}_${owner.keySegment.value}_${language.value}"] = section
    }

    fun findActiveSection(
        sectionId: SectionId,
        owner: SectionOwner,
        language: LanguageCode
    ): ActiveSectionLookup {
        val section = activeDynamicSections["${sectionId.value}_${owner.keySegment.value}_${language.value}"]
            ?: activeDynamicSections["${sectionId.value}_${owner.keySegment.value}"]
        return if (section != null) ActiveSectionLookup.Found(section) else ActiveSectionLookup.NotFound
    }

    suspend fun getOrGenerateSections(
        userId: Uuid,
        scopeName: FeedScopeName,
        language: LanguageCode
    ): List<DynamicSection> {
        val dbSections = context.feedCache.getSections(userId, scopeName.value, language.value)
        return if (!dbSections.isNullOrEmpty()) {
            dbSections
        } else {
            val generated = generateSectionsForScope(userId, scopeName, language)
            if (generated.isNotEmpty()) {
                context.feedCache.saveSections(userId, scopeName.value, language.value, generated)
            }
            generated
        }
    }

    fun loadDynamicSectionInitial(section: DynamicSection, owner: SectionOwner, language: LanguageCode) {
        val sectionId = SectionId(section.id)
        val flow = getDynamicSectionState(sectionId, owner, language)
        val pageFlow = getDynamicSectionPage(sectionId, owner, language)
        if (flow.value !is FeedSectionState.Loading && flow.value !is FeedSectionState.Error) return

        flow.value = FeedSectionState.Loading
        pageFlow.value = INITIAL_PAGE

        context.scope.launch {
            suspendRunCatching { fetchDynamicMovies(section, INITIAL_PAGE, language) }
                .onSuccess { movies -> flow.value = FeedSectionState.Success(movies) }
                .onFailure { error ->
                    val message = error.message ?: FALLBACK_ERROR_MESSAGE
                    flow.value = FeedSectionState.Error(FeedErrorMessage(message))
                }
        }
    }

    fun loadDynamicSectionPage(
        section: DynamicSection,
        page: Int,
        owner: SectionOwner,
        language: LanguageCode
    ) {
        val sectionId = SectionId(section.id)
        val currentState = getDynamicSectionState(sectionId, owner, language).value as? FeedSectionState.Success
        if (section.mediaIds.isNotEmpty() || currentState == null) return

        val flow = getDynamicSectionState(sectionId, owner, language)
        context.scope.launch {
            suspendRunCatching { fetchDynamicMovies(section, page, language) }
                .onSuccess { newMovies ->
                    if (newMovies.isNotEmpty()) {
                        flow.value = FeedSectionState.Success((currentState.movies + newMovies).distinctBy { it.id })
                        getDynamicSectionPage(sectionId, owner, language).value = page
                    }
                }
                .onFailure { error ->
                    val message = error.message.orEmpty()
                    context.logger.warn("Failed to load page $page for section ${section.id}: $message")
                }
        }
    }

    suspend fun fetchDynamicMovies(
        section: DynamicSection,
        page: Int,
        language: LanguageCode
    ): List<TmdbMovieDto> = if (section.mediaIds.isNotEmpty()) {
        fetchBatchSectionMovies(section.mediaIds, page, language)
    } else {
        discoverWithRetry(section, page, language)
    }

    private suspend fun generateSectionsForScope(
        userId: Uuid,
        scopeName: FeedScopeName,
        language: LanguageCode
    ): List<DynamicSection> {
        val engine = context.recommendations as? RecommendationEngine ?: return emptyList()
        return suspendRunCatching {
            if (scopeName.value == SCOPE_DASHBOARD) {
                engine.generateDashboard(userId, language.value)
            } else {
                engine.generateTab(userId, scopeName.value, language.value)
            }
        }.onFailure { error ->
            val message = error.message.orEmpty()
            context.logger.warn("Failed to generate sections for ${scopeName.value}: $message")
        }.getOrDefault(emptyList())
    }

    private suspend fun fetchBatchSectionMovies(
        mediaIds: List<MediaKey>,
        page: Int,
        language: LanguageCode
    ): List<TmdbMovieDto> {
        if (page > INITIAL_PAGE) return emptyList()
        val batchMap: Map<MediaKey, MediaMetadata> = suspendRunCatching {
            context.catalog.getMediaDetailsBatch(
                keys = mediaIds,
                requireSeasons = false,
                requireVideos = false,
                language = language.value
            )
        }.onFailure { error ->
            val message = error.message.orEmpty()
            context.logger.warn("Failed to load media batch for section: $message")
        }.getOrDefault(emptyMap())

        return mediaIds.mapNotNull { key -> batchMap[key]?.toSectionMovieDto(key) }
    }

    private suspend fun discoverWithRetry(
        section: DynamicSection,
        page: Int,
        language: LanguageCode
    ): List<TmdbMovieDto> {
        for (attempt in 1 until MAX_DISCOVER_ATTEMPTS) {
            val result = suspendRunCatching {
                context.catalog.discoverMediaByParams(
                    section.queryParams,
                    section.targetType,
                    page,
                    language.value
                )
            }
            if (result.isSuccess) return result.getOrThrow()
            val error = result.exceptionOrNull()
            if (error is CancellationException) throw error
            delay((RETRY_BACKOFF_BASE_MS * attempt).milliseconds)
        }
        return context.catalog.discoverMediaByParams(
            section.queryParams,
            section.targetType,
            page,
            language.value
        )
    }
}

internal suspend fun PluginContext.resolveDisplaySettings(userId: Uuid): UserDisplaySettings {
    val userSettings = suspendRunCatching { userGlobalSettings.getUserSettings(userId) }.getOrNull()
    return UserDisplaySettings(
        targetLanguage = LanguageCode(userSettings.resolveTargetLanguage()),
        titleMode = userSettings?.titleMode ?: TitleDisplayMode.LOCALIZED
    )
}

private fun buildSectionCacheKey(
    sectionId: SectionId,
    owner: SectionOwner,
    language: LanguageCode
): SectionCacheKey {
    val normLang = language.value.lowercase().substringBefore("-").substringBefore("_")
    return SectionCacheKey("${sectionId.value}_${owner.keySegment.value}_$normLang")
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
