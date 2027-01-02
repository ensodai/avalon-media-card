package org.ensodai.avalonmediacard.presentation.screens.player

import org.ensodai.avalonmediacard.contract.rpc.PlaybackMetadataResult
import org.ensodai.avalonmediacard.contract.rpc.StreamPlaybackResult
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlaybackStatus
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerBufferingReason
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerInitParams
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerMode

internal fun PlayerViewModel.resetPlaybackStateForLoad() {
    updateViewState {
        it.copy(
            status = PlaybackStatus.BUFFERING,
            bufferingReason = PlayerBufferingReason.Default,
            osdToast = null,
            currentStreamUrl = null,
            errorMessage = null,
            audioTracks = emptyList(),
            subtitleTracks = emptyList(),
            qualityVariants = emptyList(),
            selectedQuality = null,
            selectedAudioTrackIndex = null,
            selectedSubtitleTrack = null
        )
    }
}

internal fun PlayerViewModel.handleMetadataResult(
    params: PlayerInitParams,
    targetSeason: Int?,
    targetEpisode: Int?,
    metaResult: PlaybackMetadataResult
) {
    when (metaResult) {
        is PlaybackMetadataResult.Ready -> updateViewState {
            PlayerSessionStateMapper.applyMetadataResult(
                current = it,
                metaResult = metaResult,
                params = params,
                targetSeason = targetSeason,
                targetEpisode = targetEpisode,
                resolveUrl = ::resolveAbsoluteUrl
            )
        }
        is PlaybackMetadataResult.NoSourceBound -> {
            updateViewState { it.copy(status = PlaybackStatus.IDLE, currentStreamUrl = null) }
            onRequestOtherSourceCallback?.invoke()
        }
        is PlaybackMetadataResult.Error -> Unit
    }
}

internal fun PlayerViewModel.handlePlaybackStreamResult(
    params: PlayerInitParams,
    result: StreamPlaybackResult
) {
    when (result) {
        is StreamPlaybackResult.Ready -> {
            val sid = result.sessionId
            if (viewState.value.mode == PlayerMode.STANDARD && sid != null) {
                startSoloPresence(sid)
            }
            updateViewState {
                PlayerSessionStateMapper.applyPlaybackStreamResult(
                    current = it,
                    result = result,
                    params = params,
                    resolveUrl = ::resolveAbsoluteUrl
                )
            }
        }
        is StreamPlaybackResult.NoSourceBound -> {
            updateViewState { it.copy(status = PlaybackStatus.IDLE, currentStreamUrl = null) }
            onRequestOtherSourceCallback?.invoke()
        }
        is StreamPlaybackResult.Error -> updateViewState {
            it.copy(
                status = PlaybackStatus.ERROR,
                currentStreamUrl = null,
                errorMessage = result.message
            )
        }
    }
}
