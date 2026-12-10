package org.ensodai.avalonmediacard.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack

private const val DEFAULT_STEP_FPS = 24.0
private const val MILLIS_PER_SECOND = 1000L

class PlaybackState(
    duration: Double = 0.0,
    currentTime: Double = 0.0,
    isPlaying: Boolean = false,
    isBuffering: Boolean = true,
    bufferAheadSeconds: Double = 0.0,
    isMuted: Boolean = false,
    volume: Double = 1.0,
    playbackError: String? = null,
    fps: Double? = null,
    currentSubtitleText: String? = null,
    audioUnsupported: Boolean = false
) {
    var duration by mutableStateOf(duration)
    var currentTime by mutableStateOf(currentTime)
    var isPlaying by mutableStateOf(isPlaying)
    var isBuffering by mutableStateOf(isBuffering)
    var bufferAheadSeconds by mutableStateOf(bufferAheadSeconds)
    var isMuted by mutableStateOf(isMuted)
    var volume by mutableStateOf(volume)
    var playbackError by mutableStateOf(playbackError)
    var fps by mutableStateOf(fps)
    var currentSubtitleText by mutableStateOf(currentSubtitleText)
    var audioUnsupported by mutableStateOf(audioUnsupported)
}

interface PlaybackController {
    val state: PlaybackState
    val isBufferingFlow: StateFlow<Boolean> get() = MutableStateFlow(state.isBuffering)
    val currentPositionMs: Long
        get() = (state.currentTime * MILLIS_PER_SECOND).toLong().coerceAtLeast(0L)
    val audioTracks: List<AudioTrack> get() = emptyList()
    val selectedAudioTrack: AudioTrack? get() = null
    val subtitleTracks: List<SubtitleTrack> get() = emptyList()
    val selectedSubtitleTrack: SubtitleTrack? get() = null

    val stopHandler: (() -> Unit)? get() = null
    val frameStepHandler: ((Int) -> Unit)? get() = null
    val keyPressHandler: ((String) -> Unit)? get() = null
    val bufferEvaluateHandler: (() -> Unit)? get() = null

    fun play()
    fun pause()
    fun togglePlayPause()
    fun seek(time: Double)
    fun setMuted(muted: Boolean)
    fun setVolume(volume: Double)
    fun setPlaybackRate(rate: Float) = Unit
    fun selectAudioTrack(track: AudioTrack) = Unit
    fun selectSubtitleTrack(track: SubtitleTrack?) = Unit
    fun setTracks(audioTracks: List<AudioTrack>, subtitleTracks: List<SubtitleTrack>) = Unit
    fun release() = Unit
}

fun PlaybackController.getCurrentPositionMs(): Long = currentPositionMs

fun PlaybackController.stop() {
    val handler = stopHandler
    if (handler != null) {
        handler()
    } else {
        pause()
        state.isBuffering = true
    }
}

fun PlaybackController.stepForward() {
    pause()
    val handler = frameStepHandler
    if (handler != null) {
        handler(1)
        return
    }
    val fps = state.fps ?: DEFAULT_STEP_FPS
    val maxDuration = state.duration.takeIf { it > 0.0 } ?: Double.MAX_VALUE
    val targetTime = (state.currentTime + 1.0 / fps).coerceAtMost(maxDuration)
    seek(targetTime)
}

fun PlaybackController.stepBackward() {
    pause()
    val handler = frameStepHandler
    if (handler != null) {
        handler(-1)
        return
    }
    val fps = state.fps ?: DEFAULT_STEP_FPS
    val targetTime = (state.currentTime - 1.0 / fps).coerceAtLeast(0.0)
    seek(targetTime)
}

fun PlaybackController.sendKeyPress(key: String) {
    keyPressHandler?.invoke(key)
}

fun PlaybackController.evaluateBufferState() {
    bufferEvaluateHandler?.invoke()
}
