package org.ensodai.avalonmediacard.core.player.watchparty

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack
import org.ensodai.avalonmediacard.core.PlaybackController
import org.ensodai.avalonmediacard.core.PlaybackState
import org.ensodai.avalonmediacard.core.evaluateBufferState
import org.ensodai.avalonmediacard.core.getCurrentPositionMs
import org.ensodai.avalonmediacard.core.sendKeyPress
import org.ensodai.avalonmediacard.core.stop

internal class InterceptingPlaybackController(
    private val controllerProvider: () -> PlaybackController,
    private val coroutineScope: CoroutineScope,
    private val onSendPlay: suspend () -> Unit,
    private val onSendPause: suspend () -> Unit,
    private val onSendSeek: suspend (Double) -> Unit
) : PlaybackController {

    override val state: PlaybackState
        get() = controllerProvider().state

    override val isBufferingFlow: StateFlow<Boolean>
        get() = controllerProvider().isBufferingFlow

    override val currentPositionMs: Long
        get() = controllerProvider().getCurrentPositionMs()

    override val audioTracks: List<AudioTrack>
        get() = controllerProvider().audioTracks

    override val selectedAudioTrack: AudioTrack?
        get() = controllerProvider().selectedAudioTrack

    override val subtitleTracks: List<SubtitleTrack>
        get() = controllerProvider().subtitleTracks

    override val selectedSubtitleTrack: SubtitleTrack?
        get() = controllerProvider().selectedSubtitleTrack

    override val stopHandler: () -> Unit
        get() = { controllerProvider().stop() }

    override val keyPressHandler: (String) -> Unit
        get() = { key -> controllerProvider().sendKeyPress(key) }

    override val bufferEvaluateHandler: () -> Unit
        get() = { controllerProvider().evaluateBufferState() }

    override fun play() {
        coroutineScope.launch { onSendPlay() }
    }

    override fun pause() {
        coroutineScope.launch { onSendPause() }
    }

    override fun togglePlayPause() {
        if (state.isPlaying) pause() else play()
    }

    override fun seek(time: Double) {
        coroutineScope.launch { onSendSeek(time) }
    }

    override fun setMuted(muted: Boolean) {
        controllerProvider().setMuted(muted)
    }

    override fun setVolume(volume: Double) {
        controllerProvider().setVolume(volume)
    }

    override fun setPlaybackRate(rate: Float) {
        controllerProvider().setPlaybackRate(rate)
    }

    override fun selectAudioTrack(track: AudioTrack) {
        controllerProvider().selectAudioTrack(track)
    }

    override fun selectSubtitleTrack(track: SubtitleTrack?) {
        controllerProvider().selectSubtitleTrack(track)
    }

    override fun setTracks(audioTracks: List<AudioTrack>, subtitleTracks: List<SubtitleTrack>) {
        controllerProvider().setTracks(audioTracks, subtitleTracks)
    }
}
