package org.ensodai.avalonmediacard.plugins.mediadetails.presentation

import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.i18n.PluginI18n
import org.ensodai.avalonmediacard.contract.model.ClickstreamContext
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.model.TitleDisplayMode
import org.ensodai.avalonmediacard.contract.model.TmdbMovieDto
import org.ensodai.avalonmediacard.contract.model.UserSettingsDto
import org.ensodai.avalonmediacard.contract.model.resolveTargetLanguage
import org.ensodai.avalonmediacard.contract.plugins.UserGlobalSettingsProvider
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionNavigate
import org.ensodai.avalonmediacard.contract.slot.MovieCarouselItem
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.slot.SlotState
import org.ensodai.avalonmediacard.contract.slot.SlotUpdate
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.contract.utils.toProxyImageUrl
import org.ensodai.avalonmediacard.plugins.mediadetails.LoadMoreRecommendations
import org.ensodai.avalonmediacard.plugins.mediadetails.LoadMoreSimilar
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.DetailsWidgetState

internal data class RelatedCarouselConfig(
    val nodeId: String,
    val carouselId: String,
    val resolveTitle: suspend () -> String,
    val listType: String,
    val telemetryContext: ClickstreamContext,
    val createLoadMoreAction: (Int) -> Action,
    val startLoader: (String) -> Unit
)

internal data class RelatedGridConfig(
    val nodeId: String,
    val gridId: String,
    val createLoadMoreAction: (Int) -> Action,
    val startLoader: (String) -> Unit
)

internal class MediaDetailsRelatedFlows(
    private val pluginId: String,
    private val stateManager: MediaDetailsStateManager,
    private val i18n: PluginI18n
) {
    fun buildRecommendationsFlow(
        key: MediaKey,
        userId: Uuid?,
        userSettingsProvider: UserGlobalSettingsProvider?
    ): Flow<SlotUpdate> = buildRelatedCarouselFlow(
        key = key,
        userId = userId,
        userSettingsProvider = userSettingsProvider,
        stateFlow = stateManager.getRecommendationsState(key),
        config = RelatedCarouselConfig(
            nodeId = "${pluginId}_recs",
            carouselId = "recs_${key.id}",
            resolveTitle = { i18n.t("details.recommendations") },
            listType = "recommendations",
            telemetryContext = ClickstreamContext.CAROUSEL_DETAILS_RECOMMENDATIONS,
            createLoadMoreAction = { page -> LoadMoreRecommendations(key, page) },
            startLoader = { lang -> stateManager.loadRecommendationsInitial(key, language = lang) }
        )
    )

    fun buildSimilarFlow(
        key: MediaKey,
        userId: Uuid?,
        userSettingsProvider: UserGlobalSettingsProvider?
    ): Flow<SlotUpdate> = buildRelatedCarouselFlow(
        key = key,
        userId = userId,
        userSettingsProvider = userSettingsProvider,
        stateFlow = stateManager.getSimilarState(key),
        config = RelatedCarouselConfig(
            nodeId = "${pluginId}_similar",
            carouselId = "similar_${key.id}",
            resolveTitle = {
                if (key.type == EntityType.TV) i18n.t("details.similar_tv") else i18n.t("details.similar_movies")
            },
            listType = "similar",
            telemetryContext = ClickstreamContext.CAROUSEL_DETAILS_SIMILAR,
            createLoadMoreAction = { page -> LoadMoreSimilar(key, page) },
            startLoader = { lang -> stateManager.loadSimilarInitial(key, language = lang) }
        )
    )

    fun buildRecommendationsGridFlow(
        key: MediaKey,
        userId: Uuid?,
        userSettingsProvider: UserGlobalSettingsProvider?
    ): Flow<SlotUpdate> = buildRelatedGridFlow(
        key = key,
        userId = userId,
        userSettingsProvider = userSettingsProvider,
        stateFlow = stateManager.getRecommendationsState(key),
        config = RelatedGridConfig(
            nodeId = "${pluginId}_recs_grid",
            gridId = "recs_grid_${key.id}",
            createLoadMoreAction = { page -> LoadMoreRecommendations(key, page) },
            startLoader = { lang -> stateManager.loadRecommendationsInitial(key, language = lang) }
        )
    )

    fun buildSimilarGridFlow(
        key: MediaKey,
        userId: Uuid?,
        userSettingsProvider: UserGlobalSettingsProvider?
    ): Flow<SlotUpdate> = buildRelatedGridFlow(
        key = key,
        userId = userId,
        userSettingsProvider = userSettingsProvider,
        stateFlow = stateManager.getSimilarState(key),
        config = RelatedGridConfig(
            nodeId = "${pluginId}_similar_grid",
            gridId = "similar_grid_${key.id}",
            createLoadMoreAction = { page -> LoadMoreSimilar(key, page) },
            startLoader = { lang -> stateManager.loadSimilarInitial(key, language = lang) }
        )
    )

    private fun buildRelatedCarouselFlow(
        key: MediaKey,
        userId: Uuid?,
        userSettingsProvider: UserGlobalSettingsProvider?,
        stateFlow: StateFlow<DetailsWidgetState>,
        config: RelatedCarouselConfig
    ): Flow<SlotUpdate> = stateFlow
        .map { state -> mapCarouselSlotUpdate(key, userId, userSettingsProvider, state, config) }
        .onStart {
            val targetLang = fetchUserSettings(userId, userSettingsProvider).resolveTargetLanguage()
            emit(SlotUpdate(slotId = SlotId.Carousels, nodeId = config.nodeId, state = SlotState.Loading()))
            config.startLoader(targetLang)
        }

    private suspend fun mapCarouselSlotUpdate(
        key: MediaKey,
        userId: Uuid?,
        userSettingsProvider: UserGlobalSettingsProvider?,
        state: DetailsWidgetState,
        config: RelatedCarouselConfig
    ): SlotUpdate {
        val items = mapMoviesToItems(userId, userSettingsProvider, state)
        val slotState = when {
            state.isLoading && items.isEmpty() -> SlotState.Loading()
            items.isEmpty() -> SlotState.Empty
            state.isLoading -> SlotState.Loading()
            else -> {
                val resolvedTitle = config.resolveTitle()
                val loadMore = if (state.error == null) config.createLoadMoreAction(state.page + 1) else null
                SlotState.Content(
                    SlotData.Carousel(
                        id = config.carouselId,
                        title = resolvedTitle,
                        items = items,
                        loadMoreAction = loadMore,
                        titleAction = ActionNavigate(Screen.MediaList(key, config.listType, resolvedTitle)),
                        telemetryContext = config.telemetryContext
                    )
                )
            }
        }
        return SlotUpdate(slotId = SlotId.Carousels, nodeId = config.nodeId, state = slotState)
    }

    private fun buildRelatedGridFlow(
        key: MediaKey,
        userId: Uuid?,
        userSettingsProvider: UserGlobalSettingsProvider?,
        stateFlow: StateFlow<DetailsWidgetState>,
        config: RelatedGridConfig
    ): Flow<SlotUpdate> = stateFlow
        .map { state -> mapGridSlotUpdate(userId, userSettingsProvider, state, config) }
        .onStart {
            val targetLang = fetchUserSettings(userId, userSettingsProvider).resolveTargetLanguage()
            emit(SlotUpdate(slotId = SlotId.MediaList, nodeId = config.nodeId, state = SlotState.Loading()))
            config.startLoader(targetLang)
        }

    private suspend fun mapGridSlotUpdate(
        userId: Uuid?,
        userSettingsProvider: UserGlobalSettingsProvider?,
        state: DetailsWidgetState,
        config: RelatedGridConfig
    ): SlotUpdate {
        val items = mapMoviesToItems(userId, userSettingsProvider, state)
        val loadMore = if (!state.isLoading && state.error == null) {
            config.createLoadMoreAction(state.page + 1)
        } else {
            null
        }
        val slotState = when {
            state.isLoading && items.isEmpty() -> SlotState.Loading()
            items.isEmpty() -> SlotState.Empty
            else -> SlotState.Content(
                SlotData.Grid(id = config.gridId, items = items, loadMoreAction = loadMore)
            )
        }
        return SlotUpdate(slotId = SlotId.MediaList, nodeId = config.nodeId, state = slotState)
    }

    private suspend fun mapMoviesToItems(
        userId: Uuid?,
        userSettingsProvider: UserGlobalSettingsProvider?,
        state: DetailsWidgetState
    ): List<MovieCarouselItem> {
        val userSettings = fetchUserSettings(userId, userSettingsProvider)
        val titleMode = userSettings?.titleMode ?: TitleDisplayMode.LOCALIZED
        val untitled = i18n.t("details.untitled")
        return state.movies.map { it.toCarouselItem(untitled, titleMode) }
    }

    private fun TmdbMovieDto.toCarouselItem(
        fallbackTitle: String,
        titleMode: TitleDisplayMode
    ): MovieCarouselItem {
        val posterUrl = posterPath.toProxyImageUrl("w342")
        val type = if (title != null) EntityType.MOVIE else EntityType.TV
        val effectiveTitle = displayTitle(titleMode).ifBlank { fallbackTitle }
        return MovieCarouselItem(
            key = MediaKey(MediaProvider.Tmdb, type, id.toString()),
            title = effectiveTitle,
            posterUrl = posterUrl
        )
    }

    private suspend fun fetchUserSettings(
        userId: Uuid?,
        userSettingsProvider: UserGlobalSettingsProvider?
    ): UserSettingsDto? {
        if (userId == null || userSettingsProvider == null) return null
        return suspendRunCatching { userSettingsProvider.getUserSettings(userId) }.getOrNull()
    }
}
