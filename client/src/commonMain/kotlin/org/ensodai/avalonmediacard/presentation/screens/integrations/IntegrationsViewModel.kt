package org.ensodai.avalonmediacard.presentation.screens.integrations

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
import org.ensodai.avalonmediacard.presentation.core.SduiSlot
import org.ensodai.avalonmediacard.presentation.core.SduiViewModel
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.core.extractSlots
import org.ensodai.avalonmediacard.presentation.screens.integrations.viewState.IntegrationsViewState
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class IntegrationsViewModel(
    private val streamScreenSlots: StreamScreenSlotsUseCase,
    private val executeServerAction: ExecuteServerActionUseCase
) : SduiViewModel<IntegrationsViewState>(IntegrationsViewState()) {

    private val logger = AppLogging.logger("IntegrationsViewModel")

    init {
        updateViewState {
            it.copy(
                settingsGroups = listOf(
                    SduiSlot("mirage", SlotUiState(isLoading = true))
                )
            )
        }
        loadSlots()
    }

    private fun loadSlots() {
        viewModelScope.launch {
            try {
                val currentSlotsMap = mutableMapOf<SlotId, MutableMap<String, SlotUpdate>>()
                streamScreenSlots(Screen.Integrations).collect { event ->
                    if (event is ScreenStreamEvent.Update) {
                        val update = event.update
                        val slotMap = currentSlotsMap.getOrPut(update.slotId) { mutableMapOf() }
                        slotMap[update.nodeId] = update
                        applySlotUpdates(currentSlotsMap)
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                logger.w(e) { "Failed to load integration slots" }
            }
        }
    }

    private fun applySlotUpdates(currentSlotsMap: Map<SlotId, Map<String, SlotUpdate>>) {
        if (currentSlotsMap[SlotId.Integrations] == null) return
        updateViewState {
            it.copy(
                settingsGroups = currentSlotsMap.extractSlots<SlotData.SettingsGroup>(
                    SlotId.Integrations,
                    oldSlots = it.settingsGroups
                )
            )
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
