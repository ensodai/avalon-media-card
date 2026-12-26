package org.ensodai.avalonmediacard.core.player

import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack

class AndroidPlaybackController(
    val exoPlayer: ExoPlayer,
    private val onFatalError: ((Long) -> Unit)? = null
) : CommonPlaybackController(Dispatchers.Default) {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    var hasFatalError: Boolean = false
        private set

    override val currentPositionMs: Long
        get() = exoPlayer.currentPosition.coerceAtLeast(0L)

    private val playerListener = AndroidPlaybackListener(
        exoPlayer = exoPlayer,
        state = state,
        scope = scope,
        onSetBuffering = ::setBuffering,
        onUpdateTime = ::updateTime,
        onSetTracks = { parsed ->
            setTracks(parsed.audioTracks, parsed.subtitleTracks)
            updateSelectedTracks(parsed.selectedAudio, parsed.selectedSubtitle)
        },
        onMarkFatalError = { hasFatalError = true },
        onFatalError = onFatalError
    )

    init {
        exoPlayer.addListener(playerListener)
    }

    override fun play() {
        exoPlayer.play()
    }

    override fun pause() {
        exoPlayer.pause()
    }

    override fun togglePlayPause() {
        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
    }

    override fun seek(time: Double) {
        setBuffering(true)
        updateTime(time)
        exoPlayer.seekTo((time * MILLIS_PER_SECOND).toLong())
    }

    override fun setMuted(muted: Boolean) {
        state.isMuted = muted
        exoPlayer.volume = if (muted) 0f else state.volume.toFloat()
    }

    override fun setVolume(volume: Double) {
        state.volume = volume
        if (!state.isMuted) {
            exoPlayer.volume = volume.toFloat()
        }
    }

    override fun selectAudioTrack(track: AudioTrack) {
        super.selectAudioTrack(track)
        AndroidPlaybackTrackHelper.selectTrackById(exoPlayer, track.id, C.TRACK_TYPE_AUDIO)
    }

    override fun selectSubtitleTrack(track: SubtitleTrack?) {
        super.selectSubtitleTrack(track)
        if (track == null) {
            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                .buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
        } else {
            AndroidPlaybackTrackHelper.selectTrackById(exoPlayer, track.id, C.TRACK_TYPE_TEXT)
        }
    }

    override fun setPlaybackRate(rate: Float) {
        val clamped = rate.coerceIn(MIN_PLAYBACK_RATE, MAX_PLAYBACK_RATE)
        exoPlayer.playbackParameters = PlaybackParameters(clamped, NORMAL_PITCH)
    }

    override fun release() {
        playerListener.release()
        scope.cancel()
        super.release()
        exoPlayer.release()
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1000.0
        const val MIN_PLAYBACK_RATE = 0.25f
        const val MAX_PLAYBACK_RATE = 4.0f
        const val NORMAL_PITCH = 1.0f
    }
}
