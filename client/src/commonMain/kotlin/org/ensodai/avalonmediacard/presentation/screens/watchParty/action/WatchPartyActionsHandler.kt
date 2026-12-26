package org.ensodai.avalonmediacard.presentation.screens.watchParty.action

import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.presentation.screens.watchParty.WatchPartyViewModel
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyStep
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyViewState
import kotlin.uuid.Uuid

fun WatchPartyViewModel.initialize(
    mediaKey: MediaKey?,
    title: String?,
    initialStep: WatchPartyStep? = null
) {
    val currentUid = tokenStorage.cachedUserId?.let(Uuid::parseOrNull)
    val currentState = viewState.value
    val isDifferentMedia = mediaKey != null && mediaKey != currentState.mediaKey

    when {
        initialStep == WatchPartyStep.ENTRY -> initializeEntryStep(mediaKey, title, currentUid)
        shouldResumeExistingLobby(currentState, isDifferentMedia, initialStep) -> {
            resumeLobbyState(title)
        }
        else -> {
            if (isDifferentMedia || initialStep == WatchPartyStep.SETUP) {
                eventStreamJob?.cancel()
                eventStreamJob = null
            }
            initializeSetupOrDefault(mediaKey, title, initialStep, isDifferentMedia, currentUid)
            if (mediaKey != null) startMediaStreams(mediaKey)
        }
    }
}

private fun shouldResumeExistingLobby(
    currentState: WatchPartyViewState,
    isDifferentMedia: Boolean,
    initialStep: WatchPartyStep?
): Boolean {
    val inActiveLobby = !isDifferentMedia &&
        currentState.activeRoom != null &&
        currentState.step == WatchPartyStep.LOBBY
    val targetsLobby = initialStep == null || initialStep == WatchPartyStep.LOBBY
    return inActiveLobby && targetsLobby
}

private fun WatchPartyViewModel.resumeLobbyState(title: String?) {
    updateViewState {
        it.copy(
            isStartingPlayback = false,
            isActionPending = false,
            mediaTitle = if (title != null && it.mediaTitle.isBlank()) title else it.mediaTitle
        )
    }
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
    val shouldResetRoom = isDifferentMedia || initialStep == WatchPartyStep.SETUP
    val clearEpisodeSelection = isDifferentMedia || mediaKey?.type == EntityType.MOVIE
    val resolvedStep = initialStep ?: resolveDefaultStep(mediaKey)
    updateViewState { current ->
        val base = prepareBaseState(current, shouldResetRoom, isDifferentMedia)
        base.copy(
            step = resolvedStep,
            mediaKey = mediaKey,
            mediaTitle = resolveSetupMediaTitle(mediaKey, title, current.mediaTitle),
            myUserId = currentUid,
            selectedSeason = keepUnlessCleared(clearEpisodeSelection, current.selectedSeason),
            selectedEpisode = keepUnlessCleared(clearEpisodeSelection, current.selectedEpisode),
            isTestingSource = false,
            isSelectingSource = false,
            createError = null,
            joinError = null,
            isStartingPlayback = false,
            isActionPending = false
        )
    }
}

private fun resolveDefaultStep(mediaKey: MediaKey?): WatchPartyStep =
    if (mediaKey != null) WatchPartyStep.SETUP else WatchPartyStep.ENTRY

private fun prepareBaseState(
    current: WatchPartyViewState,
    shouldResetRoom: Boolean,
    isDifferentMedia: Boolean
): WatchPartyViewState {
    val withRoom = if (shouldResetRoom) {
        current.copy(activeRoom = null, participantsMap = emptyMap(), isHost = false)
    } else {
        current
    }
    return if (isDifferentMedia) clearMediaSelectionFields(withRoom) else withRoom
}

private fun <T> keepUnlessCleared(clear: Boolean, value: T?): T? =
    if (clear) null else value

private fun resolveSetupMediaTitle(mediaKey: MediaKey?, title: String?, existing: String): String =
    title ?: if (mediaKey == null) "" else existing

private fun clearMediaSelectionFields(state: WatchPartyViewState) = state.copy(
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

internal fun WatchPartyViewModel.isCurrentMediaMovie(): Boolean {
    val state = viewState.value
    return state.mediaKey?.type == EntityType.MOVIE || state.activeRoom?.mediaType == MediaType.MOVIE
}

