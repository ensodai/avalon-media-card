package org.ensodai.avalonmediacard.presentation.screens.watchParty.action

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.model.LobbyEvent
import org.ensodai.avalonmediacard.contract.model.SetLobbyStatusRequest
import org.ensodai.avalonmediacard.contract.model.WatchParticipantIntent
import org.ensodai.avalonmediacard.presentation.screens.watchParty.WatchPartyViewModel
import kotlin.uuid.Uuid

private val logger = AppLogging.logger("WatchParty")

fun WatchPartyViewModel.onSetMyIntent(intent: WatchParticipantIntent) {
    val room = viewState.value.activeRoom ?: return
    if (viewState.value.isActionPending) return

    val nextReady = !(viewState.value.myIsReady && viewState.value.myIntent == intent)
    val nextIntent = if (nextReady) intent else null

    updateViewState { it.copy(myIntent = nextIntent, myIsReady = nextReady, isActionPending = true) }
    viewModelScope.launch {
        try {
            setLobbyStatusUseCase(room.id.value, SetLobbyStatusRequest(isReady = nextReady, intent = intent)).let { }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            updateViewState { it.copy(isActionPending = false) }
        }
    }
}

fun WatchPartyViewModel.onToggleReady() {
    val room = viewState.value.activeRoom ?: return
    if (viewState.value.isActionPending) return

    val nextReady = !viewState.value.myIsReady
    val currentIntent = viewState.value.myIntent ?: WatchParticipantIntent.WATCHING_ATTENTIVELY
    updateViewState { it.copy(myIsReady = nextReady, isActionPending = true) }
    viewModelScope.launch {
        try {
            setLobbyStatusUseCase(
                room.id.value,
                SetLobbyStatusRequest(isReady = nextReady, intent = currentIntent)
            ).let { }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            updateViewState { it.copy(myIsReady = !nextReady, isActionPending = false) }
        }
    }
}

fun WatchPartyViewModel.onStartPlayback() {
    val room = viewState.value.activeRoom ?: return
    viewModelScope.launch {
        updateViewState { it.copy(isStartingPlayback = true) }
        try {
            val success = triggerStartPlaybackUseCase(room.id.value)
            if (!success) updateViewState { it.copy(isStartingPlayback = false) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            updateViewState { it.copy(isStartingPlayback = false) }
        }
    }
}

fun WatchPartyViewModel.subscribeToLobbyState(roomId: Uuid) {
    eventStreamJob?.cancel()
    eventStreamJob = viewModelScope.launch {
        try {
            streamLobbyStateUseCase(roomId).collect { event -> handleLobbyEvent(roomId, event) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.e(e) { "Lobby state stream failed for room $roomId" }
        }
    }
}

private fun WatchPartyViewModel.handleLobbyEvent(roomId: Uuid, event: LobbyEvent) {
    when (event) {
        is LobbyEvent.InitialSnapshot -> applyInitialSnapshot(event)
        is LobbyEvent.ParticipantUpdated -> applyParticipantUpdated(event)
        is LobbyEvent.ParticipantRemoved -> updateViewState {
            it.copy(participantsMap = it.participantsMap - event.userId.value)
        }
        is LobbyEvent.SourceUpdated -> applySourceUpdated(event)
        is LobbyEvent.TransitionToPlayer -> {
            eventStreamJob?.cancel()
            eventStreamJob = null
            updateViewState { it.copy(isStartingPlayback = false) }
            onLaunchPlayerRequested?.invoke(roomId, event.season, event.episode, event.startPositionSeconds)
        }
        is LobbyEvent.SystemNotice -> updateViewState { it.copy(systemNotice = event.message) }
    }
}

private fun WatchPartyViewModel.applyInitialSnapshot(event: LobbyEvent.InitialSnapshot) {
    val map = event.participants.associateBy { it.userId.value }
    val me = viewState.value.myUserId?.let { map[it] }
    val isMovie = isCurrentMediaMovie()
    updateViewState {
        it.copy(
            participantsMap = map,
            selectedSourceType = event.sourceType,
            selectedSourceId = event.sourceId,
            selectedSourceName = event.sourceName,
            selectedSeason = if (isMovie) null else event.season,
            selectedEpisode = if (isMovie) null else event.episode,
            activeRoom = it.activeRoom?.copy(
                sourceType = event.sourceType,
                sourceId = event.sourceId,
                currentSeason = if (isMovie) null else event.season,
                currentEpisode = if (isMovie) null else event.episode
            ),
            myIsReady = me?.isReady ?: it.myIsReady,
            myIntent = if (me?.isReady == true) me.intent else null,
            isActionPending = false,
            isStartingPlayback = false
        )
    }
}

private fun WatchPartyViewModel.applyParticipantUpdated(event: LobbyEvent.ParticipantUpdated) {
    val isMe = event.participant.userId.value == viewState.value.myUserId
    updateViewState {
        val nextIntent = if (isMe) {
            if (event.participant.isReady) event.participant.intent else null
        } else {
            it.myIntent
        }
        it.copy(
            participantsMap = it.participantsMap + (event.participant.userId.value to event.participant),
            myIsReady = if (isMe) event.participant.isReady else it.myIsReady,
            myIntent = nextIntent,
            isActionPending = if (isMe) false else it.isActionPending
        )
    }
}

private fun WatchPartyViewModel.applySourceUpdated(event: LobbyEvent.SourceUpdated) {
    val isMovie = isCurrentMediaMovie()
    updateViewState {
        it.copy(
            selectedSourceType = event.sourceType,
            selectedSourceId = event.sourceId,
            selectedSourceName = event.sourceName,
            selectedSeason = if (isMovie) null else event.season,
            selectedEpisode = if (isMovie) null else event.episode,
            activeRoom = it.activeRoom?.copy(
                sourceType = event.sourceType,
                sourceId = event.sourceId,
                currentSeason = if (isMovie) null else event.season,
                currentEpisode = if (isMovie) null else event.episode
            )
        )
    }
}
