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
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.DetailsWidgetState
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.GetMediaDetailsUseCase
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.GetRecommendationsUseCase
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.GetSeasonDetailsUseCase
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.GetSimilarUseCase
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.MediaDetailsState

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
        mediaDetailsStatesMap.getOrPut(key) { MutableStateFlow(MediaDetailsState(isLoading = true)) }.asStateFlow()

    fun getRecommendationsState(key: MediaKey): StateFlow<DetailsWidgetState> =
        recommendationsStatesMap.getOrPut(key) { MutableStateFlow(DetailsWidgetState(isLoading = true)) }.asStateFlow()

    fun getSimilarState(key: MediaKey): StateFlow<DetailsWidgetState> =
        similarStatesMap.getOrPut(key) { MutableStateFlow(DetailsWidgetState(isLoading = true)) }.asStateFlow()

    fun loadMediaDetailsInitial(key: MediaKey, force: Boolean = false, language: String = "ru") {
        val flow = mediaDetailsStatesMap.getOrPut(key) { MutableStateFlow(MediaDetailsState(isLoading = true)) }
        val cachedMetadata = flow.value.metadata
        if (cachedMetadata != null && !force) {
            ensureSelectedSeasonLoaded(key, flow.value, cachedMetadata, language)
            return
        }

        flow.update { it.copy(isLoading = true, error = null) }
        scope.launch {
            suspendRunCatching { getMediaDetailsUseCase(key, language) }
                .onSuccess { metadata ->
                    flow.update { it.copy(metadata = metadata, isLoading = false, error = null) }
                    ensureSelectedSeasonLoaded(key, flow.value, metadata, language)
                }
                .onFailure { error ->
                    flow.update {
                        it.copy(isLoading = false, error = error.message ?: "Ошибка получения деталей фильма")
                    }
                }
        }
    }

    private fun ensureSelectedSeasonLoaded(
        key: MediaKey,
        state: MediaDetailsState,
        metadata: MediaMetadata,
        language: String
    ) {
        if (metadata.seasons.isEmpty()) return
        val selected = state.selectedSeasonNumber
        val targetSeason = metadata.seasons.firstOrNull { it.seasonNumber == selected }
            ?: metadata.seasons.firstOrNull { it.seasonNumber == 1 }
            ?: metadata.seasons.first()
        if (state.seasonContents[targetSeason.seasonNumber]?.episodes.isNullOrEmpty()) {
            loadSeasonDetails(key, targetSeason.seasonNumber, language = language)
        }
    }

    fun loadSeasonDetails(key: MediaKey, seasonNumber: Int, language: String = "ru") {
        var shouldLoad = false
        val flow = mediaDetailsStatesMap.getOrPut(key) { MutableStateFlow(MediaDetailsState()) }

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
            suspendRunCatching { getSeasonDetailsUseCase(key, seasonNumber, language) }
                .onSuccess { episodes -> applySeasonContent(flow, seasonNumber, episodes) }
                .onFailure { applySeasonContent(flow, seasonNumber, null) }
        }
    }

    fun loadRecommendationsInitial(key: MediaKey, language: String = "ru") {
        loadWidgetInitial(
            scope = scope,
            flow = recommendationsStatesMap.getOrPut(key) { MutableStateFlow(DetailsWidgetState(isLoading = true)) },
            errorMessage = "Ошибка получения рекомендаций"
        ) { getRecommendationsUseCase(key, 1, language) }
    }

    fun loadMoreRecommendations(key: MediaKey, page: Int, language: String = "ru") {
        loadWidgetPage(
            scope = scope,
            flow = recommendationsStatesMap.getOrPut(key) { MutableStateFlow(DetailsWidgetState()) },
            page = page
        ) { getRecommendationsUseCase(key, page, language) }
    }

    fun loadSimilarInitial(key: MediaKey, language: String = "ru") {
        loadWidgetInitial(
            scope = scope,
            flow = similarStatesMap.getOrPut(key) { MutableStateFlow(DetailsWidgetState(isLoading = true)) },
            errorMessage = "Ошибка получения похожих фильмов"
        ) { getSimilarUseCase(key, 1, language) }
    }

    fun loadMoreSimilar(key: MediaKey, page: Int, language: String = "ru") {
        loadWidgetPage(
            scope = scope,
            flow = similarStatesMap.getOrPut(key) { MutableStateFlow(DetailsWidgetState()) },
            page = page
        ) { getSimilarUseCase(key, page, language) }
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
    flow.update { it.copy(isLoading = true, error = null) }
    scope.launch {
        suspendRunCatching { loader() }
            .onSuccess { movies ->
                flow.update { it.copy(movies = movies, page = 1, isLoading = false, error = null) }
            }
            .onFailure { error ->
                flow.update { it.copy(isLoading = false, error = error.message ?: errorMessage) }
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
        if (currentState.isLoading || currentState.page == page) {
            currentState
        } else {
            shouldLoad = true
            currentState.copy(isLoading = true)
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
                            isLoading = false
                        )
                    } else {
                        currentState.copy(isLoading = false)
                    }
                }
            }
            .onFailure { error ->
                flow.update { it.copy(isLoading = false, error = error.message ?: "Ошибка получения данных") }
            }
    }
}
