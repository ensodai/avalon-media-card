package org.ensodai.avalonmediacard.presentation.screens.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack
import org.ensodai.avalonmediacard.core.PlaybackController
import org.ensodai.avalonmediacard.core.PlaybackState

/**
 * Мок-контроллер для изолированного тестирования и дизайна плеера в Compose Preview.
 */
class MockPlaybackController(
    initialTime: Double = 1420.0,
    initialDuration: Double = 5400.0,
    isPlaying: Boolean = true,
    isBuffering: Boolean = false,
    override val audioTracks: List<AudioTrack> = defaultMockAudioTracks(),
    override val subtitleTracks: List<SubtitleTrack> = defaultMockSubtitleTracks()
) : PlaybackController {
    override val state = PlaybackState(
        currentTime = initialTime,
        duration = initialDuration,
        isPlaying = isPlaying,
        isBuffering = isBuffering,
        bufferAheadSeconds = 120.0,
        volume = 1.0,
        fps = 60.0
    )

    private var _selectedAudioTrack by mutableStateOf<AudioTrack?>(audioTracks.firstOrNull())
    override val selectedAudioTrack: AudioTrack? get() = _selectedAudioTrack

    private var _selectedSubtitleTrack by mutableStateOf<SubtitleTrack?>(subtitleTracks.firstOrNull())
    override val selectedSubtitleTrack: SubtitleTrack? get() = _selectedSubtitleTrack

    override fun play() {
        state.isPlaying = true
    }

    override fun pause() {
        state.isPlaying = false
    }

    override fun togglePlayPause() {
        state.isPlaying = !state.isPlaying
    }

    override fun seek(time: Double) {
        state.currentTime = time.coerceIn(0.0, state.duration)
    }

    override fun setMuted(muted: Boolean) {
        state.isMuted = muted
    }

    override fun setVolume(volume: Double) {
        state.volume = volume
    }

    override fun selectAudioTrack(track: AudioTrack) {
        _selectedAudioTrack = track
    }

    override fun selectSubtitleTrack(track: SubtitleTrack?) {
        _selectedSubtitleTrack = track
    }
}

private fun defaultMockAudioTracks(): List<AudioTrack> = listOf(
    AudioTrack(id = "1", name = "Русский (Дубляж RHS 5.1)", isDefault = true),
    AudioTrack(id = "2", name = "Русский (HDRezka Studio)", isDefault = false),
    AudioTrack(id = "3", name = "English (Original Dolby Atmos)", isDefault = false)
)

private fun defaultMockSubtitleTracks(): List<SubtitleTrack> = listOf(
    SubtitleTrack(id = "1", name = "Русские (Полные)", language = "ru"),
    SubtitleTrack(id = "2", name = "Русские (Форсированные)", language = "ru"),
    SubtitleTrack(id = "3", name = "English (SDH)", language = "en")
)
