package org.ensodai.avalonmediacard.presentation.screens.person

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
import org.ensodai.avalonmediacard.presentation.core.extractSlot
import org.ensodai.avalonmediacard.presentation.core.extractSlots
import org.ensodai.avalonmediacard.presentation.screens.person.viewState.PersonViewState
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class PersonViewModel(
    @InjectedParam private val screen: Screen.Person,
    private val streamScreenSlots: StreamScreenSlotsUseCase,
    private val executeServerAction: ExecuteServerActionUseCase
) : SduiViewModel<PersonViewState>(PersonViewState()) {

    private val logger = AppLogging.logger("PersonViewModel")

    init {
        updateViewState {
            it.copy(
                header = SduiSlot("mirage", SlotUiState(isLoading = true)),
                bio = SduiSlot("mirage", SlotUiState(isLoading = true)),
                credits = listOf(SduiSlot("mirage", SlotUiState(isLoading = true)))
            )
        }
        loadSlots()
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
                logger.w(e) { "Failed to load person slots" }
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
            state.copy(
                header = if (currentSlotsMap[SlotId.PersonHeader] == null) {
                    state.header
                } else {
                    currentSlotsMap.extractSlot<SlotData.Header>(
                        SlotId.PersonHeader,
                        oldSlot = state.header
                    )
                },
                bio = if (currentSlotsMap[SlotId.PersonBio] == null) {
                    state.bio
                } else {
                    currentSlotsMap.extractSlot<SlotData.Text>(
                        SlotId.PersonBio,
                        oldSlot = state.bio
                    )
                },
                credits = if (currentSlotsMap[SlotId.PersonCredits] == null) {
                    state.credits
                } else {
                    currentSlotsMap.extractSlots<SlotData.Carousel>(
                        SlotId.PersonCredits,
                        oldSlots = state.credits
                    )
                }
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

