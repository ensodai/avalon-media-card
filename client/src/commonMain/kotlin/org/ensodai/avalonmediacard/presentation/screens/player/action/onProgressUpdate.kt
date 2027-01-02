package org.ensodai.avalonmediacard.presentation.screens.player.action

import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.presentation.screens.player.PlayerViewModel
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlaybackStatus
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerBufferingReason
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState

private const val WATCHED_PROGRESS_THRESHOLD = 0.9

fun PlayerViewModel.onProgressUpdate(current: Double, duration: Double) {
    if (viewState.value.currentStreamUrl.isNullOrBlank()) return
    updateViewState { state -> applyProgressToState(state, current, duration) }
    checkAndStartSyncLoop()
}

private fun applyProgressToState(
    state: PlayerViewState,
    current: Double,
    duration: Double
): PlayerViewState {
    if (state.currentStreamUrl.isNullOrBlank()) return state
    val updatedPlaylist = state.playlist.map { ep ->
        updateEpisodeProgress(ep, state, current, duration)
    }
    val newStatus = if (state.status == PlaybackStatus.BUFFERING && current > 0.0) {
        PlaybackStatus.PLAYING
    } else {
        state.status
    }
    val nextReason = if (newStatus == PlaybackStatus.PLAYING) {
        PlayerBufferingReason.Default
    } else {
        state.bufferingReason
    }
    return state.copy(
        currentTime = current,
        duration = if (duration > 0) duration else state.duration,
        status = newStatus,
        bufferingReason = nextReason,
        playlist = updatedPlaylist
    )
}

private fun updateEpisodeProgress(
    ep: MediaStream,
    state: PlayerViewState,
    current: Double,
    duration: Double
): MediaStream {
    val matchesUrl = ep.url == state.currentStreamUrl
    val matchesId = ep.canonicalId.isNotBlank() && ep.canonicalId == state.currentStreamId
    if (!matchesUrl && !matchesId) return ep

    val fallbackDuration = if (duration > 0) duration else 0.0
    val epDur = ep.durationSeconds ?: fallbackDuration
    val isWatchedNow = epDur > 0.0 && current >= epDur * WATCHED_PROGRESS_THRESHOLD
    return ep.copy(
        watchedProgressSeconds = current.toLong(),
        isWatched = isWatchedNow || ep.isWatched
    )
}
