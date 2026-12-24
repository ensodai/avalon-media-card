package org.ensodai.avalonmediacard.presentation.screens.watchParty.action

import androidx.lifecycle.viewModelScope
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.watch_party_default_room_title
import avalonmediacard.client.generated.resources.watch_party_error_create_failed
import avalonmediacard.client.generated.resources.watch_party_error_invalid_pin
import avalonmediacard.client.generated.resources.watch_party_error_no_source
import avalonmediacard.client.generated.resources.watch_party_title_format
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.model.CreateRoomRequest
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.JoinRoomResult
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.UpdateRoomSourceRequest
import org.ensodai.avalonmediacard.contract.model.WatchRoomDto
import org.ensodai.avalonmediacard.domain.model.WatchRoomPin
import org.ensodai.avalonmediacard.presentation.screens.watchParty.WatchPartyViewModel
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyStep
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyViewState
import org.jetbrains.compose.resources.getString
import kotlin.uuid.Uuid

private const val REQUIRED_PIN_LENGTH = 6

fun WatchPartyViewModel.onJoinByPin() {
    val pin = viewState.value.pinInput.trim()
    viewModelScope.launch {
        if (pin.length != REQUIRED_PIN_LENGTH) {
            val errorMsg = getString(Res.string.watch_party_error_invalid_pin)
            updateViewState { it.copy(joinError = errorMsg) }
            return@launch
        }
        updateViewState { it.copy(isJoining = true, joinError = null) }
        handleJoinRoomResult(joinWatchRoomByPinUseCase(WatchRoomPin(pin)))
    }
}

fun WatchPartyViewModel.onJoinById(roomId: Uuid) {
    viewModelScope.launch {
        updateViewState { it.copy(isJoining = true, joinError = null) }
        handleJoinRoomResult(joinWatchRoomByIdUseCase(roomId))
    }
}

private fun WatchPartyViewModel.handleJoinRoomResult(result: JoinRoomResult) {
    if (result is JoinRoomResult.Error) {
        updateViewState { it.copy(joinError = result.message, isJoining = false) }
        return
    }
    val room = (result as JoinRoomResult.Success).room
    val currentState = viewState.value
    val mediaType = if (room.mediaType == MediaType.TV) EntityType.TV else EntityType.MOVIE
    val isRoomMovie = room.mediaType == MediaType.MOVIE || mediaType == EntityType.MOVIE
    val existingKey = currentState.mediaKey
    val resolvedKey = existingKey?.takeIf { it.id == room.mediaId && it.type == mediaType }
        ?: MediaKey(provider = MediaProvider.Tmdb, type = mediaType, id = room.mediaId)

    updateViewState { state ->
        state.copy(
            activeRoom = room,
            mediaKey = resolvedKey,
            mediaTitle = resolveMediaTitle(state, room),
            selectedSeason = if (isRoomMovie) null else room.currentSeason,
            selectedEpisode = if (isRoomMovie) null else room.currentEpisode,
            selectedSourceType = room.sourceType,
            selectedSourceId = room.sourceId,
            selectedSourceName = null,
            participantsMap = room.participants.associateBy { p -> p.userId.value },
            isHost = room.hostUserId.value == currentState.myUserId,
            step = WatchPartyStep.LOBBY,
            isJoining = false,
            isStartingPlayback = false,
            isActionPending = false
        )
    }
    subscribeToLobbyState(room.id.value)
    searchSources(resolvedKey)
    subscribeToMediaSources(resolvedKey)
}

private fun resolveMediaTitle(state: WatchPartyViewState, room: WatchRoomDto): String {
    return room.mediaTitle?.takeIf { it.isNotBlank() }
        ?: state.mediaTitle.takeIf { state.mediaKey?.id == room.mediaId && it.isNotBlank() && it != room.title }
        ?: room.title
}

fun WatchPartyViewModel.onSelectSource(
    sourceType: String,
    sourceId: String,
    sourceName: String,
    seasonNumber: Int? = null,
    episodeNumber: Int? = null
) {
    val currentState = viewState.value
    val currentRoom = currentState.activeRoom
    val isMovie = isCurrentMediaMovie()
    val targetSeason = if (isMovie) null else (seasonNumber ?: currentState.selectedSeason)
    val targetEpisode = if (isMovie) null else (episodeNumber ?: currentState.selectedEpisode)

    updateViewState {
        applySelectedSourceToState(
            it, sourceType, sourceId, sourceName, isMovie, seasonNumber, episodeNumber, targetSeason, targetEpisode
        )
    }

    if (currentState.step == WatchPartyStep.LOBBY && currentRoom != null && currentState.isHost) {
        viewModelScope.launch {
            runCatchingNetwork {
                val request = UpdateRoomSourceRequest(
                    currentRoom.id, sourceType, sourceId, sourceName, targetSeason, targetEpisode
                )
                updateWatchRoomSourceUseCase(request).let { }
            }
        }
    }
}

private fun applySelectedSourceToState(
    state: WatchPartyViewState,
    sourceType: String,
    sourceId: String,
    sourceName: String,
    isMovie: Boolean,
    seasonNumber: Int?,
    episodeNumber: Int?,
    targetSeason: Int?,
    targetEpisode: Int?
): WatchPartyViewState = state.copy(
    selectedSourceType = sourceType,
    selectedSourceId = sourceId,
    selectedSourceName = sourceName,
    selectedSeason = targetSeason,
    selectedEpisode = targetEpisode,
    activeRoom = state.activeRoom?.copy(
        sourceType = sourceType,
        sourceId = sourceId,
        currentSeason = if (isMovie) null else (seasonNumber ?: state.activeRoom.currentSeason),
        currentEpisode = if (isMovie) null else (episodeNumber ?: state.activeRoom.currentEpisode)
    ),
    isSelectingSource = false,
    isSourceVerified = false
)

fun WatchPartyViewModel.onCreateRoom() {
    val state = viewState.value
    val key = state.mediaKey ?: return

    viewModelScope.launch {
        if (state.selectedSourceType == null || state.selectedSourceId == null) {
            val errorMsg = getString(Res.string.watch_party_error_no_source)
            updateViewState { it.copy(createError = errorMsg) }
            return@launch
        }
        updateViewState { it.copy(isCreatingRoom = true, createError = null) }
        try {
            val request = buildCreateRoomRequest(state, key, state.selectedSourceType, state.selectedSourceId)
            val room = createWatchRoomUseCase(request)
            val fallbackTitle = state.mediaTitle.takeIf { t -> t.isNotBlank() && t != room.title }.orEmpty()
            updateViewState {
                it.copy(
                    activeRoom = room,
                    mediaTitle = room.mediaTitle?.takeIf { title -> title.isNotBlank() } ?: fallbackTitle,
                    participantsMap = room.participants.associateBy { p -> p.userId.value },
                    isHost = true,
                    step = WatchPartyStep.LOBBY,
                    isCreatingRoom = false,
                    isStartingPlayback = false,
                    isActionPending = false
                )
            }
            subscribeToLobbyState(room.id.value)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val errorFallback = getString(Res.string.watch_party_error_create_failed)
            updateViewState { it.copy(createError = e.message ?: errorFallback, isCreatingRoom = false) }
        }
    }
}

private suspend fun buildCreateRoomRequest(
    state: WatchPartyViewState,
    key: MediaKey,
    sourceType: String,
    sourceId: String
): CreateRoomRequest {
    val mediaType = if (key.type == EntityType.TV) MediaType.TV else MediaType.MOVIE
    val isMovie = key.type == EntityType.MOVIE
    val defaultTitle = if (state.mediaTitle.isNotBlank()) {
        getString(Res.string.watch_party_title_format, state.mediaTitle)
    } else {
        getString(Res.string.watch_party_default_room_title)
    }
    return CreateRoomRequest(
        mediaId = key.id,
        mediaType = mediaType,
        title = state.roomTitleInput.ifBlank { defaultTitle },
        mediaTitle = state.mediaTitle.takeIf { it.isNotBlank() },
        season = if (isMovie) null else state.selectedSeason,
        episode = if (isMovie) null else state.selectedEpisode,
        startPositionSeconds = 0L,
        sourceType = sourceType,
        sourceId = sourceId,
        controlMode = state.controlMode,
        isPrivate = state.isPrivate
    )
}

fun WatchPartyViewModel.onLeaveRoom() {
    val room = viewState.value.activeRoom ?: return
    viewModelScope.launch {
        runCatchingNetwork { leaveWatchRoomUseCase(room.id.value).let { } }
        eventStreamJob?.cancel()
        eventStreamJob = null
        savedRoomsStreamJob?.cancel()
        savedRoomsStreamJob = null
        sourcesStreamJob?.cancel()
        sourcesStreamJob = null
        updateViewState { resetStateAfterLeave(it) }
        onCloseRequested?.invoke()
    }
}

private fun resetStateAfterLeave(state: WatchPartyViewState): WatchPartyViewState = state.copy(
    activeRoom = null,
    participantsMap = emptyMap(),
    isHost = false,
    step = WatchPartyStep.ENTRY,
    mediaKey = null,
    mediaTitle = "",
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
    savedRooms = emptyList()
)

private suspend inline fun runCatchingNetwork(block: () -> Unit) {
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
    }
}
