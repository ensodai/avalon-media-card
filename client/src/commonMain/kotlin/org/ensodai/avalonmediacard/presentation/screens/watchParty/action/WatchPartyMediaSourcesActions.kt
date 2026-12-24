package org.ensodai.avalonmediacard.presentation.screens.watchParty.action

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.slot.ScreenStreamEvent
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.slot.SlotUpdate
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.domain.model.RoomMediaId
import org.ensodai.avalonmediacard.presentation.core.extractSlot
import org.ensodai.avalonmediacard.presentation.core.extractSlots
import org.ensodai.avalonmediacard.presentation.screens.watchParty.WatchPartyViewModel

fun WatchPartyViewModel.loadSavedRooms(mediaId: String) {
    savedRoomsStreamJob?.cancel()
    savedRoomsStreamJob = viewModelScope.launch {
        updateViewState { it.copy(isLoadingSavedRooms = true) }
        try {
            getSavedWatchRoomsUseCase.stream(RoomMediaId(mediaId)).collect { rooms ->
                updateViewState { it.copy(savedRooms = rooms, isLoadingSavedRooms = false) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            updateViewState { it.copy(isLoadingSavedRooms = false) }
        }
    }
}

fun WatchPartyViewModel.searchSources(key: MediaKey) {
    viewModelScope.launch {
        try {
            searchMediaSourcesUseCase(key).let { }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }
}

fun WatchPartyViewModel.subscribeToMediaSources(key: MediaKey) {
    sourcesStreamJob?.cancel()
    sourcesStreamJob = viewModelScope.launch {
        val currentSlotsMap = mutableMapOf<SlotId, MutableMap<String, SlotUpdate>>()
        try {
            streamScreenSlotsUseCase(Screen.Details(key)).collect { event ->
                if (event is ScreenStreamEvent.Update) applyMediaSourceSlotUpdate(currentSlotsMap, event.update)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }
}

private fun WatchPartyViewModel.applyMediaSourceSlotUpdate(
    currentSlotsMap: MutableMap<SlotId, MutableMap<String, SlotUpdate>>,
    update: SlotUpdate
) {
    if (update.slotId != SlotId.MediaSources && update.slotId != SlotId.TorrentInspector) return
    val slotMap = currentSlotsMap.getOrPut(update.slotId) { mutableMapOf() }
    slotMap[update.nodeId] = update
    val sources = currentSlotsMap.extractSlots<SlotData.MediaSources>(
        SlotId.MediaSources,
        oldSlots = viewState.value.mediaSourcesList
    )
    val inspector = currentSlotsMap.extractSlot<SlotData.TorrentInspector>(
        SlotId.TorrentInspector,
        oldSlot = viewState.value.torrentInspectorSlot
    )
    updateViewState { it.copy(mediaSourcesList = sources, torrentInspectorSlot = inspector) }
}

fun WatchPartyViewModel.onRefreshSources() {
    val key = viewState.value.mediaKey ?: return
    viewModelScope.launch {
        try {
            searchMediaSourcesUseCase(key, forceRefresh = true).let { }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }
}

fun WatchPartyViewModel.onExecuteServerAction(action: ServerAction) {
    viewModelScope.launch {
        try {
            executeServerActionUseCase(action).let { }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }
}
