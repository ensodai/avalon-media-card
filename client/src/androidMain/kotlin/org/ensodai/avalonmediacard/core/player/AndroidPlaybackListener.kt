package org.ensodai.avalonmediacard.core.player

import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.core.PlaybackState

internal class AndroidPlaybackListener(
    private val exoPlayer: ExoPlayer,
    private val state: PlaybackState,
    private val scope: CoroutineScope,
    private val onSetBuffering: (Boolean) -> Unit,
    private val onUpdateTime: (Double) -> Unit,
    private val onSetTracks: (ParsedExoTracks) -> Unit,
    private val onMarkFatalError: () -> Unit,
    private val onFatalError: ((Long) -> Unit)?
) : Player.Listener {

    private val logger = AppLogging.logger("AndroidPlaybackController")
    private var progressJob: Job? = null
    private var networkRetryCount = 0

    override fun onPlaybackStateChanged(playbackState: Int) {
        when (playbackState) {
            Player.STATE_BUFFERING -> onSetBuffering(true)
            Player.STATE_READY -> {
                networkRetryCount = 0
                onSetBuffering(false)
                state.duration = exoPlayer.duration.coerceAtLeast(0L) / MILLIS_PER_SECOND
            }
            Player.STATE_ENDED -> state.isPlaying = false
            Player.STATE_IDLE -> Unit
        }
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        state.isPlaying = isPlaying
        progressJob?.cancel()
        if (!isPlaying) {
            progressJob = null
            return
        }
        progressJob = scope.launch {
            while (isActive) {
                if (exoPlayer.isPlaying) {
                    syncCurrentProgress()
                }
                delay(PROGRESS_POLL_INTERVAL_MS)
            }
        }
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int
    ) {
        syncCurrentProgress()
    }

    override fun onPlayerError(error: PlaybackException) {
        onSetBuffering(false)
        state.isPlaying = false
        if (isGstEndOfStreamError(error)) {
            logger.d { "Reached GST end-of-stream ($HTTP_GONE_STATUS), finishing playback cleanly." }
            state.playbackError = null
            return
        }
        val isNetworkError = error.errorCode in NETWORK_ERROR_CODE_MIN..NETWORK_ERROR_CODE_MAX
        logger.e {
            "onPlayerError caught: errorCode=${error.errorCode}, " +
                "name=${error.errorCodeName}, isNetworkError=$isNetworkError, msg=${error.message}"
        }
        val lastValidPosMs =
            (state.currentTime * MILLIS_PER_SECOND).toLong().coerceAtLeast(exoPlayer.currentPosition)
        if (!isNetworkError) {
            onMarkFatalError()
            logger.w { "Triggering MPV Fallback! lastValidPosMs=$lastValidPosMs" }
            state.playbackError = "Media3 fallback (${error.errorCodeName}). Switching to MPV..."
            onFatalError?.invoke(lastValidPosMs)
            return
        }
        retryOrFailNetworkError(error, lastValidPosMs)
    }

    override fun onTracksChanged(tracks: Tracks) {
        onSetTracks(AndroidPlaybackTrackHelper.parseTracks(tracks))
    }

    fun release() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun syncCurrentProgress() {
        val currentPos = exoPlayer.currentPosition.coerceAtLeast(0L) / MILLIS_PER_SECOND
        onUpdateTime(currentPos)
        val bufferedPos = exoPlayer.bufferedPosition.coerceAtLeast(0L) / MILLIS_PER_SECOND
        state.bufferAheadSeconds = (bufferedPos - currentPos).coerceAtLeast(0.0)
    }

    private fun retryOrFailNetworkError(error: PlaybackException, lastValidPosMs: Long) {
        if (networkRetryCount < MAX_NETWORK_RETRIES) {
            networkRetryCount++
            logger.d { "Network reconnect attempt $networkRetryCount/$MAX_NETWORK_RETRIES" }
            onSetBuffering(true)
            state.playbackError = null
            exoPlayer.prepare()
            if (lastValidPosMs > 0L) exoPlayer.seekTo(lastValidPosMs)
            exoPlayer.play()
        } else {
            logger.w { "Blocked MPV Fallback because it is NetworkError (${error.errorCode})!" }
            state.playbackError = "Connection error: ${error.message}"
        }
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    private fun isGstEndOfStreamError(error: PlaybackException): Boolean {
        var current: Throwable? = error.cause
        while (current != null) {
            if (current is HttpDataSource.InvalidResponseCodeException && current.responseCode == HTTP_GONE_STATUS) {
                return true
            }
            current = current.cause
        }
        return false
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1000.0
        const val NETWORK_ERROR_CODE_MIN = 2000
        const val NETWORK_ERROR_CODE_MAX = 2008
        const val HTTP_GONE_STATUS = 410
        const val MAX_NETWORK_RETRIES = 3
        const val PROGRESS_POLL_INTERVAL_MS = 500L
    }
}
