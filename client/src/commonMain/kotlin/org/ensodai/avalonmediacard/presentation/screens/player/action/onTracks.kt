package org.ensodai.avalonmediacard.presentation.screens.player.action

import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack
import org.ensodai.avalonmediacard.core.player.StreamUrlResolver
import org.ensodai.avalonmediacard.presentation.screens.player.PlayerViewModel
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlaybackStatus
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerBufferingReason
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerOsdKind
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerOsdToast
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerTrackLabelFormatter

fun PlayerViewModel.onAudioTrackSelected(track: AudioTrack) {
    val trackIndex = track.id.toIntOrNull() ?: track.id.substringAfterLast(":").toIntOrNull()
    val allTracks = activeController?.audioTracks.orEmpty().ifEmpty { viewState.value.audioTracks }
    val displayLabel = PlayerTrackLabelFormatter.formatSingleAudioLabel(track, allTracks)
    val trackUrl = track.url
    val isGstStream = StreamUrlResolver.isGstStream(viewState.value.currentStreamUrl)
    if (!trackUrl.isNullOrBlank() || isGstStream) {
        val currentSec = activeController?.state?.currentTime?.takeIf { it > 0.0 }
            ?: viewState.value.currentTime
        val resolvedTrackUrl = trackUrl?.takeIf { it.isNotBlank() }?.let(::resolveAbsoluteUrl)
        activeController?.state?.isBuffering = true
        updateViewState { state ->
            state.copy(
                currentStreamUrl = resolvedTrackUrl ?: state.currentStreamUrl,
                currentTime = currentSec,
                selectedAudioTrackIndex = trackIndex,
                status = PlaybackStatus.BUFFERING,
                bufferingReason = PlayerBufferingReason.SwitchingAudio(displayLabel)
            )
        }
    } else {
        val toastId = nextOsdToastId()
        updateViewState { state ->
            state.copy(
                selectedAudioTrackIndex = trackIndex,
                osdToast = PlayerOsdToast(toastId, PlayerOsdKind.AUDIO, displayLabel)
            )
        }
    }
}

fun PlayerViewModel.onSubtitleTrackSelected(track: SubtitleTrack?) {
    val toastId = nextOsdToastId()
    val toast = if (track == null) {
        PlayerOsdToast(toastId, PlayerOsdKind.SUBTITLE_OFF, "")
    } else {
        val allTracks = activeController?.subtitleTracks.orEmpty().ifEmpty { viewState.value.subtitleTracks }
        val displayLabel = PlayerTrackLabelFormatter.formatSingleSubtitleLabel(track, allTracks)
        PlayerOsdToast(toastId, PlayerOsdKind.SUBTITLE, displayLabel)
    }
    updateViewState { state ->
        state.copy(
            selectedSubtitleTrack = track,
            osdToast = toast
        )
    }
}
