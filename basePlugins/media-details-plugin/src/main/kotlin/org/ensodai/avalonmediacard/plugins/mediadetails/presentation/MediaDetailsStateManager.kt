package org.ensodai.avalonmediacard.plugins.mediadetails.presentation

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.model.TmdbMovieDto
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.contract.slot.SeasonContent
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.DetailsErrorMessage
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.DetailsLanguageCode
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.DetailsWidgetState
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.DetailsWidgetStatus
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.GetMediaDetailsUseCase
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.GetRecommendationsUseCase
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.GetSeasonDetailsUseCase
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.GetSimilarUseCase
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.MediaDetailsState
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.MediaDetailsStatus

private const val DEFAULT_LANGUAGE = "ru"
private const val INITIAL_PAGE = 1
private const val INITIAL_SEASON = 1

private fun initialDetailsState(): MediaDetailsState = MediaDetailsState(
    status = MediaDetailsStatus.Loading,
    selectedSeasonNumber = INITIAL_SEASON,
    seasonContents = emptyMap()
)

private fun initialWidgetState(status: DetailsWidgetStatus = DetailsWidgetStatus.Loading): DetailsWidgetState =
    DetailsWidgetState(movies = emptyList(), page = INITIAL_PAGE, status = status)

class MediaDetailsStateManager(
    private val scope: CoroutineScope,
    private val getMediaDetailsUseCase: GetMediaDetailsUseCase,
    private val getRecommendationsUseCase: GetRecommendationsUseCase,
    private val getSimilarUseCase: GetSimilarUseCase,
    private val getSeasonDetailsUseCase: GetSeasonDetailsUseCase
) {
    private val mediaDetailsStatesMap = ConcurrentHashMap<MediaKey, MutableStateFlow<MediaDetailsState>>()
    private val recommendationsStatesMap = ConcurrentHashMap<MediaKey, MutableStateFlow<DetailsWidgetState>>()
    private val similarStatesMap = ConcurrentHashMap<MediaKey, MutableStateFlow<DetailsWidgetState>>()

    fun getMediaDetailsState(key: MediaKey): StateFlow<MediaDetailsState> =
        mediaDetailsStatesMap.getOrPut(key) { MutableStateFlow(initialDetailsState()) }.asStateFlow()

    fun getRecommendationsState(key: MediaKey): StateFlow<DetailsWidgetState> =
        recommendationsStatesMap.getOrPut(key) { MutableStateFlow(initialWidgetState()) }.asStateFlow()

    fun getSimilarState(key: MediaKey): StateFlow<DetailsWidgetState> =
        similarStatesMap.getOrPut(key) { MutableStateFlow(initialWidgetState()) }.asStateFlow()

    fun loadMediaDetailsInitial(key: MediaKey, force: Boolean = false, language: String = DEFAULT_LANGUAGE) {
        val lang = DetailsLanguageCode(language)
        val flow = mediaDetailsStatesMap.getOrPut(key) { MutableStateFlow(initialDetailsState()) }
        val loadedStatus = flow.value.status as? MediaDetailsStatus.Loaded
        if (loadedStatus != null && !force) {
            ensureSelectedSeasonLoaded(key, flow.value, loadedStatus.metadata, lang)
            return
        }

        flow.update { it.copy(status = MediaDetailsStatus.Loading) }
        scope.launch {
            suspendRunCatching { getMediaDetailsUseCase(key, lang) }
                .onSuccess { metadata ->
                    flow.update { it.copy(status = MediaDetailsStatus.Loaded(metadata)) }
                    ensureSelectedSeasonLoaded(key, flow.value, metadata, lang)
                }
                .onFailure { error ->
                    val message = DetailsErrorMessage(error.message ?: "Ошибка получения деталей фильма")
                    flow.update { it.copy(status = MediaDetailsStatus.Failed(message)) }
                }
        }
    }

    private fun ensureSelectedSeasonLoaded(
        key: MediaKey,
        state: MediaDetailsState,
        metadata: MediaMetadata,
        language: DetailsLanguageCode
    ) {
        if (metadata.seasons.isEmpty()) return
        val selected = state.selectedSeasonNumber
        val targetSeason = metadata.seasons.firstOrNull { it.seasonNumber == selected }
            ?: metadata.seasons.firstOrNull { it.seasonNumber == INITIAL_SEASON }
            ?: metadata.seasons.first()
        if (state.seasonContents[targetSeason.seasonNumber]?.episodes.isNullOrEmpty()) {
            loadSeasonDetails(key, targetSeason.seasonNumber, language = language.value)
        }
    }

    fun loadSeasonDetails(key: MediaKey, seasonNumber: Int, language: String = DEFAULT_LANGUAGE) {
        var shouldLoad = false
        val flow = mediaDetailsStatesMap.getOrPut(key) { MutableStateFlow(initialDetailsState()) }

        flow.update { currentState ->
            if (currentState.seasonContents[seasonNumber]?.isLoading == true) return@update currentState
            val existingEpisodes = currentState.seasonContents[seasonNumber]?.episodes
            val hasExisting = !existingEpisodes.isNullOrEmpty()
            shouldLoad = !hasExisting
            val currentContents = currentState.seasonContents.toMutableMap()
            currentContents[seasonNumber] = SeasonContent(isLoading = !hasExisting, episodes = existingEpisodes)
            currentState.copy(selectedSeasonNumber = seasonNumber, seasonContents = currentContents)
        }
        if (!shouldLoad) return

        scope.launch {
            suspendRunCatching { getSeasonDetailsUseCase(key, seasonNumber, DetailsLanguageCode(language)) }
                .onSuccess { episodes -> applySeasonContent(flow, seasonNumber, episodes) }
                .onFailure { applySeasonContent(flow, seasonNumber, null) }
        }
    }

    fun loadRecommendationsInitial(key: MediaKey, language: String = DEFAULT_LANGUAGE) {
        loadWidgetInitial(
            scope = scope,
            flow = recommendationsStatesMap.getOrPut(key) { MutableStateFlow(initialWidgetState()) },
            errorMessage = "Ошибка получения рекомендаций"
        ) { getRecommendationsUseCase(key, INITIAL_PAGE, DetailsLanguageCode(language)) }
    }

    fun loadMoreRecommendations(key: MediaKey, page: Int, language: String = DEFAULT_LANGUAGE) {
        loadWidgetPage(
            scope = scope,
            flow = recommendationsStatesMap.getOrPut(key) {
                MutableStateFlow(initialWidgetState(DetailsWidgetStatus.Idle))
            },
            page = page
        ) { getRecommendationsUseCase(key, page, DetailsLanguageCode(language)) }
    }

    fun loadSimilarInitial(key: MediaKey, language: String = DEFAULT_LANGUAGE) {
        loadWidgetInitial(
            scope = scope,
            flow = similarStatesMap.getOrPut(key) { MutableStateFlow(initialWidgetState()) },
            errorMessage = "Ошибка получения похожих фильмов"
        ) { getSimilarUseCase(key, INITIAL_PAGE, DetailsLanguageCode(language)) }
    }

    fun loadMoreSimilar(key: MediaKey, page: Int, language: String = DEFAULT_LANGUAGE) {
        loadWidgetPage(
            scope = scope,
            flow = similarStatesMap.getOrPut(key) {
                MutableStateFlow(initialWidgetState(DetailsWidgetStatus.Idle))
            },
            page = page
        ) { getSimilarUseCase(key, page, DetailsLanguageCode(language)) }
    }
}

private fun applySeasonContent(
    flow: MutableStateFlow<MediaDetailsState>,
    seasonNumber: Int,
    episodes: List<EpisodeItem>?
) {
    flow.update { currentState ->
        val updatedContents = currentState.seasonContents.toMutableMap()
        updatedContents[seasonNumber] = SeasonContent(
            isLoading = false,
            episodes = episodes ?: updatedContents[seasonNumber]?.episodes
        )
        currentState.copy(seasonContents = updatedContents)
    }
}

private fun loadWidgetInitial(
    scope: CoroutineScope,
    flow: MutableStateFlow<DetailsWidgetState>,
    errorMessage: String,
    loader: suspend () -> List<TmdbMovieDto>
) {
    if (flow.value.movies.isNotEmpty()) return
    flow.update { it.copy(status = DetailsWidgetStatus.Loading) }
    scope.launch {
        suspendRunCatching { loader() }
            .onSuccess { movies ->
                flow.update { it.copy(movies = movies, page = INITIAL_PAGE, status = DetailsWidgetStatus.Idle) }
            }
            .onFailure { error ->
                val message = DetailsErrorMessage(error.message ?: errorMessage)
                flow.update { it.copy(status = DetailsWidgetStatus.Failed(message)) }
            }
    }
}

private fun loadWidgetPage(
    scope: CoroutineScope,
    flow: MutableStateFlow<DetailsWidgetState>,
    page: Int,
    loader: suspend () -> List<TmdbMovieDto>
) {
    var shouldLoad = false
    flow.update { currentState ->
        if (currentState.status is DetailsWidgetStatus.Loading || currentState.page == page) {
            currentState
        } else {
            shouldLoad = true
            currentState.copy(status = DetailsWidgetStatus.Loading)
        }
    }
    if (!shouldLoad) return

    scope.launch {
        suspendRunCatching { loader() }
            .onSuccess { newMovies ->
                flow.update { currentState ->
                    if (newMovies.isNotEmpty()) {
                        currentState.copy(
                            movies = (currentState.movies + newMovies).distinctBy { it.id },
                            page = page,
                            status = DetailsWidgetStatus.Idle
                        )
                    } else {
                        currentState.copy(status = DetailsWidgetStatus.Idle)
                    }
                }
            }
            .onFailure { error ->
                val message = DetailsErrorMessage(error.message ?: "Ошибка получения данных")
                flow.update { it.copy(status = DetailsWidgetStatus.Failed(message)) }
            }
    }
}
