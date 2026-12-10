package org.ensodai.avalonmediacard.presentation.screens.dynamic

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.contract.slot.ScreenStreamEvent
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.slot.SlotUpdate
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.domain.useCases.core.ExecuteServerActionUseCase
import org.ensodai.avalonmediacard.domain.useCases.core.StreamScreenSlotsUseCase
import org.ensodai.avalonmediacard.presentation.core.SduiViewModel
import org.ensodai.avalonmediacard.presentation.core.extractSlot
import org.ensodai.avalonmediacard.presentation.core.extractSlots
import org.ensodai.avalonmediacard.presentation.screens.dynamic.viewState.DynamicViewState
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class DynamicViewModel(
    @InjectedParam private val screen: Screen.Dynamic,
    private val streamScreenSlots: StreamScreenSlotsUseCase,
    private val executeServerAction: ExecuteServerActionUseCase
) : SduiViewModel<DynamicViewState>(DynamicViewState()) {

    private val logger = AppLogging.logger("DynamicViewModel")

    init {
        loadSlots()
    }

    private fun loadSlots() {
        viewModelScope.launch {
            try {
                val currentSlotsMap = mutableMapOf<SlotId, MutableMap<String, SlotUpdate>>()
                streamScreenSlots(screen).collect { event ->
                    if (event is ScreenStreamEvent.Update) {
                        applySlotUpdate(event.update, currentSlotsMap)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.w(e) { "Failed to stream dynamic screen slots" }
            }
        }
    }

    private fun applySlotUpdate(
        update: SlotUpdate,
        currentSlotsMap: MutableMap<SlotId, MutableMap<String, SlotUpdate>>
    ) {
        val slotMap = currentSlotsMap.getOrPut(update.slotId) { mutableMapOf() }
        slotMap[update.nodeId] = update
        updateViewState {
            val nextGrid = if (currentSlotsMap[SlotId.MediaGrid] == null) {
                it.grid
            } else {
                currentSlotsMap.extractSlot<SlotData.Grid>(SlotId.MediaGrid, oldSlot = it.grid)
            }
            val nextDesc = if (currentSlotsMap[SlotId.Description] == null) {
                it.description
            } else {
                currentSlotsMap.extractSlots<SlotData.Text>(SlotId.Description, oldSlots = it.description)
            }
            it.copy(grid = nextGrid, description = nextDesc)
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
