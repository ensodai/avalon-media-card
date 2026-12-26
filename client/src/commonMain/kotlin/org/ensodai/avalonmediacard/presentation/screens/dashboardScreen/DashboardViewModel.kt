package org.ensodai.avalonmediacard.presentation.screens.dashboardScreen

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.contract.slot.LayoutNode
import org.ensodai.avalonmediacard.contract.slot.ScreenStreamEvent
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.slot.SlotState
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.data.AppSettingsStorage
import org.ensodai.avalonmediacard.data.repository.GlobalManifestRepository
import org.ensodai.avalonmediacard.domain.useCases.core.ExecuteServerActionUseCase
import org.ensodai.avalonmediacard.domain.useCases.core.StreamScreenSlotsUseCase
import org.ensodai.avalonmediacard.presentation.core.SduiViewModel
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.screens.dashboardScreen.viewState.DashboardViewState
import org.ensodai.avalonmediacard.presentation.screens.dashboardScreen.viewState.FeedItem
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class DashboardViewModel(
    @InjectedParam private val screen: Screen,
    private val streamDashboardSlots: StreamScreenSlotsUseCase,
    private val executeServerAction: ExecuteServerActionUseCase,
    private val manifestRepository: GlobalManifestRepository,
    private val appSettingsStorage: AppSettingsStorage
) : SduiViewModel<DashboardViewState>(
    initialState = DashboardViewState()
) {
    private val logger = AppLogging.logger("DashboardViewModel")
    private var streamJob: Job? = null

    init {
        val manifest = manifestRepository.getScreenManifest("Dashboard")
        val layout = manifest?.layout.orEmpty()
        val initialItems = layout.map(::createFeedItem)

        updateViewState { it.copy(feedItems = initialItems) }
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
                streamDashboardSlots(screen).collect(::handleStreamEvent)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                logger.e(e) { "streamDashboardSlots error: ${e.message.orEmpty()}" }
            }
        }
    }

    private fun handleStreamEvent(event: ScreenStreamEvent) {
        when (event) {
            is ScreenStreamEvent.Layout -> handleLayoutEvent(event)
            is ScreenStreamEvent.Update -> handleUpdateEvent(event)
        }
    }

    private fun handleLayoutEvent(event: ScreenStreamEvent.Layout) {
        logger.d { "Layout received nodes: ${event.nodes.map { "${it.slotId}->${it.nodeId}" }}" }
        updateViewState { state ->
            val newItems = event.nodes.map { node ->
                state.feedItems.find { it.nodeId == node.nodeId } ?: createFeedItem(node)
            }
            state.copy(feedItems = newItems)
        }
    }

    private fun handleUpdateEvent(event: ScreenStreamEvent.Update) {
        val update = event.update
        logger.d {
            val stateName = update.state::class.simpleName
            "Update received for slot=${update.slotId}, node=${update.nodeId}, stateClass=${stateName ?: "none"}"
        }
        updateViewState { state ->
            val newItems = state.feedItems.map { item ->
                if (item.nodeId == update.nodeId) item.withUpdate(update.state) else item
            }
            state.copy(feedItems = newItems)
        }
    }

    private fun createFeedItem(node: LayoutNode): FeedItem {
        return when (node.slotId) {
            SlotId.HeroBanner -> FeedItem.HeroBanner(node.nodeId, SlotUiState(isLoading = true))
            SlotId.CarouselBackdrops -> FeedItem.Backdrops(node.nodeId, SlotUiState(isLoading = true))
            SlotId.Exploration -> FeedItem.Exploration(node.nodeId, SlotUiState(isLoading = true))
            SlotId.Banner -> FeedItem.Banner(node.nodeId, SlotUiState(isLoading = true))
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
            SlotId.EpisodesFeed -> FeedItem.Carousel(node.nodeId, SlotUiState(isLoading = true))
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

/**
 * Сбрасывает состояние FeedItem в Loading без сохранения старых данных.
 */
fun FeedItem.toLoading(): FeedItem {
    return when (this) {
        is FeedItem.HeroBanner -> copy(state = SlotUiState(isLoading = true))
        is FeedItem.Carousel -> copy(state = SlotUiState(isLoading = true))
        is FeedItem.Backdrops -> copy(state = SlotUiState(isLoading = true))
        is FeedItem.Exploration -> copy(state = SlotUiState(isLoading = true))
        is FeedItem.Banner -> copy(state = SlotUiState(isLoading = true))
    }
}

/**
 * Обновляет state внутри FeedItem, сохраняя его тип.
 * Старые данные сохраняются при Loading (чтобы не моргал контент).
 */
fun FeedItem.withUpdate(slotState: SlotState): FeedItem {
    return when (this) {
        is FeedItem.HeroBanner -> copy(state = slotState.toUiState(state.data))
        is FeedItem.Carousel -> copy(state = slotState.toUiState(state.data))
        is FeedItem.Backdrops -> copy(state = slotState.toUiState(state.data))
        is FeedItem.Exploration -> copy(state = slotState.toUiState(state.data))
        is FeedItem.Banner -> copy(state = slotState.toUiState(state.data))
    }
}

/**
 * Конвертирует серверный SlotState в клиентский SlotUiState.
 * При Loading сохраняет предыдущие данные (oldData).
 */
@Suppress("UNCHECKED_CAST")
private fun <T> SlotState.toUiState(oldData: T?): SlotUiState<T> {
    return when (this) {
        is SlotState.Loading -> SlotUiState(isLoading = true, data = oldData)
        is SlotState.Content -> SlotUiState(data = this.data as? T ?: oldData)
        is SlotState.Error -> SlotUiState(error = this.message, retryAction = this.retryAction, data = oldData)
        is SlotState.Empty -> SlotUiState()
    }
}
