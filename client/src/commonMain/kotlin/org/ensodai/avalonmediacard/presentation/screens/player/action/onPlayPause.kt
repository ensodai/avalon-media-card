package org.ensodai.avalonmediacard.presentation.screens.player.action

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.core.togglePlatformFullscreen
import org.ensodai.avalonmediacard.presentation.screens.player.PlayerViewModel
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlaybackStatus
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerBufferingReason

private const val SEEK_DEBOUNCE_MS = 250L

fun PlayerViewModel.onPlayPauseClicked() {
    val sync = syncController
    if (sync != null) {
        viewModelScope.launch {
            if (viewState.value.isPlaying || activeController?.state?.isPlaying == true) {
                sync.sendPause()
            } else {
                sync.sendPlay()
            }
        }
    } else {
        activeController?.togglePlayPause()
        updateViewState { state ->
            val newStatus = if (state.isPlaying) PlaybackStatus.PAUSED else PlaybackStatus.PLAYING
            state.copy(status = newStatus)
        }
    }
    checkAndStartSyncLoop()
}

fun PlayerViewModel.onSeek(targetSeconds: Double) {
    updateViewState { state ->
        state.copy(currentTime = targetSeconds)
    }
    val sync = syncController
    if (sync != null) {
        seekDebounceJob?.cancel()
        seekDebounceJob = viewModelScope.launch {
            delay(SEEK_DEBOUNCE_MS)
            sync.sendSeek(targetSeconds)
        }
    } else {
        activeController?.seek(targetSeconds)
    }
}

fun PlayerViewModel.onPlaybackStateChanged(status: PlaybackStatus) {
    updateViewState { state ->
        val nextReason = if (status == PlaybackStatus.BUFFERING || status == PlaybackStatus.RECOVERING) {
            state.bufferingReason
        } else {
            PlayerBufferingReason.Default
        }
        state.copy(status = status, bufferingReason = nextReason)
    }
    checkAndStartSyncLoop()
}

fun PlayerViewModel.onError(message: String) {
    updateViewState { state ->
        state.copy(
            status = PlaybackStatus.ERROR,
            errorMessage = message
        )
    }
    checkAndStartSyncLoop()
}

fun PlayerViewModel.onStreamRecovery() {
    updateViewState { state ->
        state.copy(
            status = PlaybackStatus.RECOVERING,
            errorMessage = null
        )
    }
    checkAndStartSyncLoop()
}

fun PlayerViewModel.onToggleFullscreen() {
    togglePlatformFullscreen()
    updateViewState { state ->
        state.copy(isFullscreen = !state.isFullscreen)
    }
}

fun PlayerViewModel.onFullscreenChanged(isFullscreen: Boolean) {
    updateViewState { state ->
        state.copy(isFullscreen = isFullscreen)
    }
}

fun PlayerViewModel.onControlsVisibilityChanged(visible: Boolean) {
    updateViewState { state ->
        state.copy(areControlsVisible = visible)
    }
}
