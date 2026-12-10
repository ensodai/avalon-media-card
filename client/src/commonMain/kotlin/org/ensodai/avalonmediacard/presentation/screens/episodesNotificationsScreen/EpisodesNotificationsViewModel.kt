package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.contract.slot.ScreenStreamEvent
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.slot.SlotUpdate
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.data.AppSettingsStorage
import org.ensodai.avalonmediacard.data.repository.GlobalManifestRepository
import org.ensodai.avalonmediacard.domain.useCases.core.ExecuteServerActionUseCase
import org.ensodai.avalonmediacard.domain.useCases.core.StreamScreenSlotsUseCase
import org.ensodai.avalonmediacard.presentation.core.SduiSlot
import org.ensodai.avalonmediacard.presentation.core.SduiViewModel
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.core.extractSlot
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.viewState.EpisodeFilter
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.viewState.EpisodesNotificationsViewState
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class EpisodesNotificationsViewModel(
    private val streamScreenSlots: StreamScreenSlotsUseCase,
    private val executeServerAction: ExecuteServerActionUseCase,
    private val manifestRepository: GlobalManifestRepository,
    private val appSettingsStorage: AppSettingsStorage
) : SduiViewModel<EpisodesNotificationsViewState>(EpisodesNotificationsViewState()) {

    private val logger = AppLogging.logger("EpisodesNotificationsViewModel")
    private var streamJob: Job? = null

    init {
        val screenName = Screen.EpisodesNotifications::class.simpleName ?: "EpisodesNotifications"
        val manifest = manifestRepository.getScreenManifest(screenName)
        val initialFeedNode = manifest?.layout?.firstOrNull { it.slotId == SlotId.EpisodesFeed }

        updateViewState {
            it.copy(
                feedSlot = initialFeedNode?.let { node ->
                    SduiSlot(node.nodeId, SlotUiState(isLoading = true))
                } ?: SduiSlot("", SlotUiState(isLoading = true))
            )
        }
        loadSlots()

        viewModelScope.launch {
            appSettingsStorage.settingsVersion.drop(1).collect {
                updateViewState { state ->
                    state.copy(
                        feedSlot = state.feedSlot?.copy(state = SlotUiState(isLoading = true))
                    )
                }
                loadSlots()
            }
        }
    }

    private fun loadSlots() {
        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            try {
                val currentSlotsMap = mutableMapOf<SlotId, MutableMap<String, SlotUpdate>>()
                streamScreenSlots(Screen.EpisodesNotifications).collect { event ->
                    when (event) {
                        is ScreenStreamEvent.Layout -> handleLayoutEvent(event)
                        is ScreenStreamEvent.Update -> handleUpdateEvent(event.update, currentSlotsMap)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.w(e) { "Failed to load episodes notifications slots" }
            }
        }
    }

    private fun handleLayoutEvent(event: ScreenStreamEvent.Layout) {
        val feedNode = event.nodes.firstOrNull { it.slotId == SlotId.EpisodesFeed } ?: return
        updateViewState { state ->
            val currentSlot = state.feedSlot
            if (currentSlot == null || currentSlot.nodeId != feedNode.nodeId) {
                val slotState = currentSlot?.state ?: SlotUiState(isLoading = true)
                state.copy(feedSlot = SduiSlot(feedNode.nodeId, slotState))
            } else {
                state
            }
        }
    }

    private fun handleUpdateEvent(
        update: SlotUpdate,
        currentSlotsMap: MutableMap<SlotId, MutableMap<String, SlotUpdate>>
    ) {
        val slotMap = currentSlotsMap.getOrPut(update.slotId) { mutableMapOf() }
        slotMap[update.nodeId] = update

        updateViewState { state ->
            val slot = currentSlotsMap.extractSlot<SlotData.EpisodesFeed>(
                SlotId.EpisodesFeed,
                oldSlot = state.feedSlot
            )
            state.copy(feedSlot = slot ?: state.feedSlot)
        }
    }

    fun onFilterSelected(filter: EpisodeFilter) {
        updateViewState { it.copy(selectedFilter = filter) }
    }

    override suspend fun executeServerAction(action: ServerAction): ActionResult {
        if (action in viewState.value.loadingActions) {
            return ActionResult.NoOp
        }

        updateViewState { current ->
            val slot = current.feedSlot
            val feedData = slot?.state?.data
            if (slot == null || feedData == null) {
                current
            } else {
                current.copy(
                    feedSlot = slot.copy(
                        state = slot.state.copy(data = feedData.applyOptimisticAction(action))
                    )
                )
            }
        }

        updateViewState { it.copy(loadingActions = it.loadingActions + action) }
        return try {
            executeServerAction.invoke(action)
        } finally {
            updateViewState { it.copy(loadingActions = it.loadingActions - action) }
        }
    }
}
