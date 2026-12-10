package org.ensodai.avalonmediacard.presentation.screens.watchParty.action

import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.WatchRoomControlMode
import org.ensodai.avalonmediacard.presentation.screens.watchParty.WatchPartyViewModel
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyStep
import kotlin.uuid.Uuid

private const val PIN_MAX_LENGTH = 6

fun WatchPartyViewModel.initialize(
    mediaKey: MediaKey?,
    title: String?,
    initialStep: WatchPartyStep? = null
) {
    val currentUid = tokenStorage.cachedUserId?.let(Uuid::parseOrNull)
    val currentState = viewState.value
    val isDifferentMedia = mediaKey != null && mediaKey != currentState.mediaKey

    if (initialStep == WatchPartyStep.ENTRY) {
        initializeEntryStep(mediaKey, title, currentUid)
        return
    }

    if (!isDifferentMedia && currentState.activeRoom != null && currentState.step == WatchPartyStep.LOBBY) {
        if (initialStep == null || initialStep == WatchPartyStep.LOBBY) {
            updateViewState {
                it.copy(
                    isStartingPlayback = false,
                    isActionPending = false,
                    mediaTitle = if (title != null && it.mediaTitle.isBlank()) title else it.mediaTitle
                )
            }
            return
        }
    }

    if (isDifferentMedia || initialStep == WatchPartyStep.SETUP) {
        eventStreamJob?.cancel()
        eventStreamJob = null
    }
    initializeSetupOrDefault(mediaKey, title, initialStep, isDifferentMedia, currentUid)
    if (mediaKey != null) startMediaStreams(mediaKey)
}

private fun WatchPartyViewModel.initializeEntryStep(mediaKey: MediaKey?, title: String?, currentUid: Uuid?) {
    eventStreamJob?.cancel()
    eventStreamJob = null
    updateViewState {
        it.copy(
            activeRoom = null,
            participantsMap = emptyMap(),
            isHost = false,
            step = WatchPartyStep.ENTRY,
            mediaKey = mediaKey,
            mediaTitle = title.orEmpty(),
            pinInput = "",
            selectedSeason = null,
            selectedEpisode = null,
            selectedSourceType = null,
            selectedSourceId = null,
            selectedSourceName = null,
            isSelectingSource = false,
            isSourceVerified = false,
            isTestingSource = false,
            roomTitleInput = "",
            joinError = null,
            createError = null,
            myIsReady = false,
            myIntent = null,
            isActionPending = false,
            isStartingPlayback = false,
            myUserId = currentUid,
            savedRooms = emptyList()
        )
    }
    if (mediaKey != null) startMediaStreams(mediaKey)
}

private fun WatchPartyViewModel.initializeSetupOrDefault(
    mediaKey: MediaKey?,
    title: String?,
    initialStep: WatchPartyStep?,
    isDifferentMedia: Boolean,
    currentUid: Uuid?
) {
    val clearEpisodeSelection = isDifferentMedia || mediaKey?.type == EntityType.MOVIE
    val resolvedStep = initialStep ?: if (mediaKey != null) WatchPartyStep.SETUP else WatchPartyStep.ENTRY
    updateViewState { current ->
        var next = current
        if (isDifferentMedia || initialStep == WatchPartyStep.SETUP) {
            next = next.copy(activeRoom = null, participantsMap = emptyMap(), isHost = false)
        }
        if (isDifferentMedia) next = clearMediaSelectionFields(next)
        next.copy(
            step = resolvedStep,
            mediaKey = mediaKey,
            mediaTitle = resolveSetupMediaTitle(mediaKey, title, current.mediaTitle),
            myUserId = currentUid,
            selectedSeason = if (clearEpisodeSelection) null else current.selectedSeason,
            selectedEpisode = if (clearEpisodeSelection) null else current.selectedEpisode,
            isTestingSource = false,
            isSelectingSource = false,
            createError = null,
            joinError = null,
            isStartingPlayback = false,
            isActionPending = false
        )
    }
}

private fun resolveSetupMediaTitle(mediaKey: MediaKey?, title: String?, existing: String): String =
    title ?: if (mediaKey == null) "" else existing

private fun clearMediaSelectionFields(
    state: org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyViewState
) = state.copy(
    selectedSourceType = null,
    selectedSourceId = null,
    selectedSourceName = null,
    isSourceVerified = false,
    roomTitleInput = ""
)

private fun WatchPartyViewModel.startMediaStreams(mediaKey: MediaKey) {
    loadSavedRooms(mediaKey.id)
    searchSources(mediaKey)
    subscribeToMediaSources(mediaKey)
}

fun WatchPartyViewModel.onSetStep(step: WatchPartyStep) {
    updateViewState { it.copy(step = step, joinError = null, createError = null) }
}

fun WatchPartyViewModel.onPinChanged(pin: String) {
    updateViewState { it.copy(pinInput = pin.take(PIN_MAX_LENGTH).uppercase(), joinError = null) }
}

fun WatchPartyViewModel.onRoomTitleChanged(title: String) {
    updateViewState { it.copy(roomTitleInput = title) }
}

fun WatchPartyViewModel.onControlModeChanged(mode: WatchRoomControlMode) {
    updateViewState { it.copy(controlMode = mode) }
}

fun WatchPartyViewModel.onSeasonEpisodeChanged(season: Int?, episode: Int?) {
    updateViewState { it.copy(selectedSeason = season, selectedEpisode = episode) }
}

fun WatchPartyViewModel.onToggleSelectSource(isSelecting: Boolean) {
    updateViewState { it.copy(isSelectingSource = isSelecting) }
    if (isSelecting && viewState.value.mediaSourcesList.isEmpty()) onRefreshSources()
}

fun WatchPartyViewModel.onTestSource() {
    updateViewState { it.copy(isTestingSource = true) }
}

fun WatchPartyViewModel.onTestSourceVerified(verified: Boolean) {
    updateViewState { it.copy(isSourceVerified = verified, isTestingSource = false) }
}

fun WatchPartyViewModel.onTestSourceCancel() {
    updateViewState { it.copy(isTestingSource = false) }
}

internal fun WatchPartyViewModel.isCurrentMediaMovie(): Boolean {
    val state = viewState.value
    return state.mediaKey?.type == EntityType.MOVIE || state.activeRoom?.mediaType == MediaType.MOVIE
}
