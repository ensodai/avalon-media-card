package org.ensodai.avalonmediacard.presentation.screens.tvShowsScreen

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.contract.slot.ScreenStreamEvent
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.data.AppSettingsStorage
import org.ensodai.avalonmediacard.domain.useCases.core.ExecuteServerActionUseCase
import org.ensodai.avalonmediacard.domain.useCases.core.StreamScreenSlotsUseCase
import org.ensodai.avalonmediacard.presentation.core.SduiViewModel
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.screens.dashboardScreen.toLoading
import org.ensodai.avalonmediacard.presentation.screens.dashboardScreen.viewState.DashboardViewState
import org.ensodai.avalonmediacard.presentation.screens.dashboardScreen.viewState.FeedItem
import org.ensodai.avalonmediacard.presentation.screens.dashboardScreen.withUpdate
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class TvShowsViewModel(
    @InjectedParam private val screen: Screen,
    private val streamDashboardSlots: StreamScreenSlotsUseCase,
    private val executeServerAction: ExecuteServerActionUseCase,
    private val appSettingsStorage: AppSettingsStorage
) : SduiViewModel<DashboardViewState>(
    initialState = DashboardViewState()
) {
    private val logger = AppLogging.logger("TvShowsViewModel")
    private var streamJob: Job? = null

    init {
        updateViewState { it.copy(feedItems = emptyList()) }
        loadSlots()

        viewModelScope.launch {
            appSettingsStorage.settingsVersion.drop(1).collect {
                updateViewState { state ->
                    state.copy(feedItems = state.feedItems.map { it.toLoading() })
                }
                loadSlots()
            }
        }
    }

    private fun loadSlots() {
        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            try {
                streamDashboardSlots(screen).collect { event ->
                    when (event) {
                        is ScreenStreamEvent.Layout -> applyLayoutEvent(event)
                        is ScreenStreamEvent.Update -> applyUpdateEvent(event)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.e(e) { "streamDashboardSlots error: ${e.message.orEmpty()}" }
            }
        }
    }

    private fun applyLayoutEvent(event: ScreenStreamEvent.Layout) {
        logger.d { "Layout received nodes: ${event.nodes.map { "${it.slotId}->${it.nodeId}" }}" }
        updateViewState { state ->
            val newItems = event.nodes.map { node ->
                state.feedItems.find { it.nodeId == node.nodeId }
                    ?: createPlaceholderFeedItem(node.slotId, node.nodeId)
            }
            state.copy(feedItems = newItems)
        }
    }

    private fun createPlaceholderFeedItem(slotId: SlotId, nodeId: String): FeedItem = when (slotId) {
        SlotId.HeroBanner -> FeedItem.HeroBanner(nodeId, SlotUiState(isLoading = true))
        SlotId.CarouselBackdrops -> FeedItem.Backdrops(nodeId, SlotUiState(isLoading = true))
        SlotId.Exploration -> FeedItem.Exploration(nodeId, SlotUiState(isLoading = true))
        SlotId.Banner -> FeedItem.Banner(nodeId, SlotUiState(isLoading = true))
        SlotId.Header,
        SlotId.PlayButtons,
        SlotId.CollectionButtons,
        SlotId.ContinueWatching,
        SlotId.UserActions,
        SlotId.SyncStatus,
        SlotId.Description,
        SlotId.TvSeasons,
        SlotId.Cast,
        SlotId.Carousels,
        SlotId.Comments,
        SlotId.Sidebar,
        SlotId.HomeWidget,
        SlotId.Integrations,
        SlotId.PersonHeader,
        SlotId.PersonImages,
        SlotId.PersonBio,
        SlotId.PersonCredits,
        SlotId.MediaList,
        SlotId.MediaGrid,
        SlotId.MediaSources,
        SlotId.TorrentInspector,
        SlotId.SearchResults,
        SlotId.EpisodesFeed -> FeedItem.Carousel(nodeId, SlotUiState(isLoading = true))
    }

    private fun applyUpdateEvent(event: ScreenStreamEvent.Update) {
        val update = event.update
        logger.d {
            "Update received for slot=${update.slotId}, node=${update.nodeId}, " +
                "stateClass=${update.state::class.simpleName ?: "none"}"
        }
        updateViewState { state ->
            val newItems = state.feedItems.map { item ->
                if (item.nodeId == update.nodeId) item.withUpdate(update.state) else item
            }
            state.copy(feedItems = newItems)
        }
    }

    override suspend fun executeServerAction(action: ServerAction): ActionResult {
        updateViewState { it.copy(loadingActions = it.loadingActions + action) }
        return try {
            executeServerAction.invoke(action)
        } finally {
            updateViewState { it.copy(loadingActions = it.loadingActions - action) }
        }
    }
}
