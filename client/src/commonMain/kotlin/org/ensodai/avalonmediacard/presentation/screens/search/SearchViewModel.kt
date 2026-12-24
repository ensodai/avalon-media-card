package org.ensodai.avalonmediacard.presentation.screens.search

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.contract.slot.ScreenStreamEvent
import org.ensodai.avalonmediacard.contract.slot.SearchQueryCommand
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.slot.SlotUpdate
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.domain.useCases.core.ExecuteServerActionUseCase
import org.ensodai.avalonmediacard.domain.useCases.core.StreamScreenSlotsUseCase
import org.ensodai.avalonmediacard.presentation.core.SduiSlot
import org.ensodai.avalonmediacard.presentation.core.SduiViewModel
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.core.extractSlot
import org.ensodai.avalonmediacard.presentation.screens.search.viewState.SearchViewState
import org.ensodai.avalonmediacard.presentation.telemetry.TelemetryTracker
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel
import kotlin.time.Duration.Companion.milliseconds

private const val SEARCH_DEBOUNCE_MS = 500L

@KoinViewModel
class SearchViewModel(
    @InjectedParam private val screen: Screen.Search,
    private val streamScreenSlots: StreamScreenSlotsUseCase,
    private val executeServerAction: ExecuteServerActionUseCase,
    private val telemetryTracker: TelemetryTracker
) : SduiViewModel<SearchViewState>(SearchViewState()) {

    private val logger = AppLogging.logger("SearchViewModel")

    private val searchQueries = MutableSharedFlow<String>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    init {
        updateViewState {
            it.copy(
                resultsGrid = SduiSlot(
                    "mirage",
                    SlotUiState(isLoading = true)
                )
            )
        }
        loadSlots()
        setupSearchDebounce()
    }

    @OptIn(FlowPreview::class)
    private fun setupSearchDebounce() {
        viewModelScope.launch {
            searchQueries
                .debounce(SEARCH_DEBOUNCE_MS.milliseconds)
                .collect { query ->
                    telemetryTracker.logSearch(query)
                    val _ = executeServerAction(SearchQueryCommand(query))
                }
        }
    }

    fun onSearchQueryChanged(query: String) {
        searchQueries.tryEmit(query)
    }

    private fun loadSlots() {
        viewModelScope.launch {
            try {
                val currentSlotsMap = mutableMapOf<SlotId, MutableMap<String, SlotUpdate>>()

                streamScreenSlots(screen).collect { event ->
                    when (event) {
                        is ScreenStreamEvent.Layout -> Unit
                        is ScreenStreamEvent.Update -> handleSlotUpdate(event.update, currentSlotsMap)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.w(e) { "Failed to load search slots" }
            }
        }
    }

    private fun handleSlotUpdate(
        update: SlotUpdate,
        currentSlotsMap: MutableMap<SlotId, MutableMap<String, SlotUpdate>>
    ) {
        val slotMap = currentSlotsMap.getOrPut(update.slotId) { mutableMapOf() }
        slotMap[update.nodeId] = update

        updateViewState { state ->
            val updatedGrid = if (currentSlotsMap[SlotId.SearchResults] == null) {
                state.resultsGrid
            } else {
                currentSlotsMap.extractSlot<SlotData.Grid>(
                    SlotId.SearchResults,
                    oldSlot = state.resultsGrid
                )
            }
            state.copy(resultsGrid = updatedGrid)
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

