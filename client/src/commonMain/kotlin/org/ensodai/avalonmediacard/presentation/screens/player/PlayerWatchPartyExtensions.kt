package org.ensodai.avalonmediacard.presentation.screens.player

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds
import org.ensodai.avalonmediacard.contract.common.WatchRoomId
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.model.RoomPlaybackCommand
import org.ensodai.avalonmediacard.contract.model.WatchRoomEvent
import org.ensodai.avalonmediacard.contract.plugins.VideoQuality
import org.ensodai.avalonmediacard.core.PlaybackController
import org.ensodai.avalonmediacard.core.player.watchparty.ClientSyncController
import org.ensodai.avalonmediacard.presentation.screens.player.action.onEpisodeSelected
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlaybackStatus
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerBufferingReason
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerMode
import org.ensodai.avalonmediacard.presentation.screens.player.model.WatchPartyReaction
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching

private val logger = AppLogging.logger("PlayerWatchParty")
private const val SOLO_PRESENCE_RECONNECT_DELAY_MS = 5_000L

fun PlayerViewModel.attachController(controller: PlaybackController) {
    activeController = controller
    controllerBufferingJob?.cancel()
    controllerBufferingJob = viewModelScope.launch {
        controller.isBufferingFlow.collect { isBuffering ->
            val newStatus = when {
                isBuffering -> PlaybackStatus.BUFFERING
                controller.state.isPlaying -> PlaybackStatus.PLAYING
                else -> PlaybackStatus.PAUSED
            }
            updateViewState { it.copy(status = newStatus) }
        }
    }
    attachWatchPartySyncIfNeeded(controller)
}

fun PlayerViewModel.detachController() {
    controllerBufferingJob?.cancel()
    controllerBufferingJob = null
    syncEventsJob?.cancel()
    syncEventsJob = null
    syncController?.stop()
    syncController = null
    activeController = null
}

fun PlayerViewModel.handleRemoteEpisodeChange(season: Int?, episode: Int?) {
    val targetStream = viewState.value.playlist.find {
        it.seasonNumber == season && it.episodeNumber == episode
    }
    if (targetStream != null) {
        onEpisodeSelected(targetStream, isRemoteSync = true)
    } else {
        loadPlaybackSession(season, episode)
    }
}

fun PlayerViewModel.onToggleParticipantsPanel() {
    updateViewState { it.copy(isParticipantsPanelVisible = !it.isParticipantsPanelVisible) }
}

fun PlayerViewModel.onQualitySelected(variant: VideoQuality) {
    val currentSec = activeController?.state?.currentTime?.takeIf { it > 0.0 }
        ?: viewState.value.currentTime
    val fullUrl = resolveAbsoluteUrl(variant.url)
    activeController?.state?.isBuffering = true
    updateViewState {
        it.copy(
            currentStreamUrl = fullUrl,
            currentTime = currentSec,
            selectedQuality = variant.label,
            status = PlaybackStatus.BUFFERING,
            bufferingReason = PlayerBufferingReason.SwitchingQuality(variant.label)
        )
    }
}

fun PlayerViewModel.onSendReaction(emoji: String) {
    val roomId = viewState.value.watchRoomId ?: return
    val currentUid = viewState.value.currentUserId
    val username = viewState.value.watchRoomParticipants
        .find { it.userId.toString() == currentUid }?.username ?: "Me"
    val nextId = nextReactionId()
    updateViewState { state ->
        state.copy(
            lastReaction = WatchPartyReaction(nextId, emoji, username, isFromMe = true)
        )
    }
    viewModelScope.launch {
        suspendRunCatching {
            val controller = syncController
            if (controller != null) {
                controller.sendReaction(emoji).let { }
            } else {
                rpcService.sendReaction(WatchRoomId(roomId), emoji).let { }
            }
        }.onFailure { e ->
            logger.w(e) { "Failed to send watch party reaction" }
        }
    }
}

fun PlayerViewModel.onReturnToLobby() {
    val roomId = viewState.value.watchRoomId ?: return
    viewModelScope.launch {
        suspendRunCatching {
            rpcService.sendPlaybackCommand(
                WatchRoomId(roomId),
                RoomPlaybackCommand.ReturnToLobby
            ).let { }
        }.onFailure { e ->
            logger.w(e) { "Failed to return watch party to lobby" }
        }
    }
}

internal fun PlayerViewModel.startSoloPresence(sessionId: Uuid) {
    if (currentSoloSessionId == sessionId && soloSessionJob?.isActive == true) return
    currentSoloSessionId = sessionId
    soloSessionJob?.cancel()
    soloSessionJob = viewModelScope.launch {
        while (isActive) {
            runSoloPresenceIteration(sessionId)
            if (isActive) delay(SOLO_PRESENCE_RECONNECT_DELAY_MS.milliseconds)
        }
    }
}

private suspend fun PlayerViewModel.runSoloPresenceIteration(sessionId: Uuid) {
    suspendRunCatching {
        rpcService.streamRoomEvents(WatchRoomId(sessionId)).collect {}
        logger.w { "Solo presence stream completed unexpectedly, reconnecting..." }
    }.onFailure { e ->
        logger.w(e) { "Solo presence stream ended, reconnecting..." }
    }
}

private fun PlayerViewModel.attachWatchPartySyncIfNeeded(controller: PlaybackController) {
    val roomId = viewState.value.watchRoomId
    if (viewState.value.mode != PlayerMode.WATCH_PARTY || roomId == null) return
    val existing = syncController
    if (existing != null && existing.roomId == roomId) {
        existing.updateUnderlyingController(controller)
        return
    }
    syncEventsJob?.cancel()
    syncController?.stop()
    val sc = ClientSyncController(
        roomId = roomId,
        underlyingController = controller,
        clockSync = clockSync,
        rpcService = rpcService,
        coroutineScope = viewModelScope
    ).also { instance ->
        instance.onEpisodeChangeRequested = ::handleRemoteEpisodeChange
        instance.start()
    }
    syncController = sc
    syncEventsJob = viewModelScope.launch {
        sc.roomEvents.collect { event ->
            val returned = event is WatchRoomEvent.ReturnedToLobby
            updateViewState {
                PlayerRoomEventReducer.reduce(
                    state = it,
                    event = event,
                    nextReactionId = ::nextReactionId,
                    onReturnedToLobby = { id -> onReturnToLobbyCallback?.invoke(id) }
                )
            }
            if (returned) actions.onCloseClicked()
        }
    }
}
