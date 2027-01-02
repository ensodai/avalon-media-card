package org.ensodai.avalonmediacard.presentation.screens.player.component.pc

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import org.ensodai.avalonmediacard.core.PlaybackController
import org.ensodai.avalonmediacard.core.sendKeyPress
import org.ensodai.avalonmediacard.core.stepBackward
import org.ensodai.avalonmediacard.core.stepForward
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState

private const val SEEK_STEP_SECONDS = 5.0
private const val VOLUME_STEP = 0.05
private const val DEFAULT_UNMUTE_VOLUME = 0.5

private val DIGIT_KEY_MAP = mapOf(
    Key.One to "1", Key.NumPad1 to "1",
    Key.Two to "2", Key.NumPad2 to "2",
    Key.Three to "3", Key.NumPad3 to "3",
    Key.Four to "4", Key.NumPad4 to "4",
    Key.Five to "5", Key.NumPad5 to "5",
    Key.Six to "6", Key.NumPad6 to "6",
    Key.Seven to "7", Key.NumPad7 to "7",
    Key.Eight to "8", Key.NumPad8 to "8",
    Key.Nine to "9", Key.NumPad9 to "9",
    Key.Zero to "0", Key.NumPad0 to "0"
)

private val SEEK_ZERO_KEYS = setOf(Key.Zero, Key.NumPad0, Key.MoveHome)
private val CHAT_CHARS = setOf('c', 'C', 'с', 'С')
private val NEXT_EPISODE_CHARS = setOf('n', 'N', 'т', 'Т')
private val PREV_EPISODE_CHARS = setOf('p', 'P', 'з', 'З')
private val STEP_BACK_CHARS = setOf('<', ',', 'б', 'Б')
private val STEP_FORWARD_CHARS = setOf('>', '.', 'ю', 'Ю')
private val MUTE_CHARS = setOf('m', 'M', 'ь', 'Ь')
private val FULLSCREEN_CHARS = setOf('f', 'F', 'а', 'А')
private val AUDIO_CYCLE_CHARS = setOf('a', 'A', 'ф', 'Ф')
private val SUBTITLE_CYCLE_CHARS = setOf('v', 'V', 'м', 'М')

internal fun handlePlayerInputKeyEvent(
    event: KeyEvent,
    state: PlayerViewState,
    controller: PlaybackController,
    actions: PlayerActions,
    onFullscreenToggle: () -> Unit
): Boolean {
    if (state.chatState.isInputFocused || event.type != KeyEventType.KeyDown) return false
    return handleModifierDigitShortcut(event, controller) ||
        handleSeekShortcut(event, controller, actions) ||
        handlePlaybackAndEpisodeShortcut(event, actions) ||
        handleTrackCycleShortcut(event, state, controller, actions) ||
        handleAudioAndWindowShortcut(event, controller, state.isFullscreen, onFullscreenToggle) ||
        handleFrameStepShortcut(event, controller)
}

private fun handleModifierDigitShortcut(event: KeyEvent, controller: PlaybackController): Boolean {
    val hasModifier = event.isAltPressed || event.isCtrlPressed
    val digit = if (hasModifier) DIGIT_KEY_MAP[event.key] else null
    if (digit != null) {
        val prefix = if (event.isAltPressed) "Alt+" else "Ctrl+"
        controller.sendKeyPress("$prefix$digit")
    }
    return digit != null
}

private fun handleSeekShortcut(
    event: KeyEvent,
    controller: PlaybackController,
    actions: PlayerActions
): Boolean {
    val duration = if (controller.state.duration > 0.0) controller.state.duration else Double.MAX_VALUE
    return when {
        event.key in SEEK_ZERO_KEYS || event.utf16CodePoint == '0'.code -> {
            actions.onSeek(0.0)
            true
        }
        event.key == Key.DirectionLeft -> {
            actions.onSeek((controller.state.currentTime - SEEK_STEP_SECONDS).coerceAtLeast(0.0))
            true
        }
        event.key == Key.DirectionRight -> {
            actions.onSeek((controller.state.currentTime + SEEK_STEP_SECONDS).coerceAtMost(duration))
            true
        }
        else -> false
    }
}

private fun handlePlaybackAndEpisodeShortcut(event: KeyEvent, actions: PlayerActions): Boolean = when {
    matchesKeyOrChars(event, Key.C, CHAT_CHARS) -> {
        actions.chat.onToggleChatVisibility()
        true
    }
    event.key == Key.Spacebar || event.utf16CodePoint == ' '.code -> {
        actions.onPlayPauseClicked()
        true
    }
    matchesKeyOrChars(event, Key.N, NEXT_EPISODE_CHARS) -> {
        actions.onNextEpisodeClicked()
        true
    }
    matchesKeyOrChars(event, Key.P, PREV_EPISODE_CHARS) -> {
        actions.onPrevEpisodeClicked()
        true
    }
    else -> false
}

private fun handleTrackCycleShortcut(
    event: KeyEvent,
    state: PlayerViewState,
    controller: PlaybackController,
    actions: PlayerActions
): Boolean = when {
    matchesKeyOrChars(event, Key.A, AUDIO_CYCLE_CHARS) -> {
        cycleAudioTrack(state, controller, actions)
        true
    }
    matchesKeyOrChars(event, Key.V, SUBTITLE_CYCLE_CHARS) -> {
        cycleSubtitleTrack(state, controller, actions)
        true
    }
    else -> false
}

private fun cycleAudioTrack(
    state: PlayerViewState,
    controller: PlaybackController,
    actions: PlayerActions
) {
    val tracks = controller.audioTracks.ifEmpty { state.audioTracks }
    if (tracks.size < 2) return
    val currentId = controller.selectedAudioTrack?.id ?: state.selectedAudioTrackIndex?.toString()
    val currentIndex = tracks.indexOfFirst { it.id == currentId }
    val nextTrack = tracks[(currentIndex + 1) % tracks.size]
    controller.selectAudioTrack(nextTrack)
    actions.onAudioTrackSelected(nextTrack)
}

private fun cycleSubtitleTrack(
    state: PlayerViewState,
    controller: PlaybackController,
    actions: PlayerActions
) {
    val tracks = controller.subtitleTracks.ifEmpty { state.subtitleTracks }
    if (tracks.isEmpty()) return
    val currentSub = controller.selectedSubtitleTrack ?: state.selectedSubtitleTrack
    val currentIndex = if (currentSub == null) -1 else tracks.indexOfFirst { it.id == currentSub.id }
    val nextSub = if (currentIndex + 1 < tracks.size) tracks[currentIndex + 1] else null
    controller.selectSubtitleTrack(nextSub)
    actions.onSubtitleTrackSelected(nextSub)
}

private fun matchesKeyOrChars(event: KeyEvent, targetKey: Key, chars: Set<Char>): Boolean =
    event.key == targetKey || chars.any { it.code == event.utf16CodePoint }

private fun handleAudioAndWindowShortcut(
    event: KeyEvent,
    controller: PlaybackController,
    isFullscreen: Boolean,
    onFullscreenToggle: () -> Unit
): Boolean = when {
    event.key == Key.DirectionUp -> {
        val newVol = (controller.state.volume + VOLUME_STEP).coerceIn(0.0, 1.0)
        if (controller.state.isMuted) controller.setMuted(false)
        controller.setVolume(newVol)
        true
    }
    event.key == Key.DirectionDown -> {
        controller.setVolume((controller.state.volume - VOLUME_STEP).coerceIn(0.0, 1.0))
        true
    }
    matchesKeyOrChars(event, Key.M, MUTE_CHARS) -> {
        toggleControllerMute(controller)
        true
    }
    event.key == Key.F11 || matchesKeyOrChars(event, Key.F, FULLSCREEN_CHARS) -> {
        onFullscreenToggle()
        true
    }
    event.key == Key.Escape -> if (isFullscreen) {
        onFullscreenToggle()
        true
    } else {
        false
    }
    else -> false
}

private fun toggleControllerMute(controller: PlaybackController) {
    if (controller.state.isMuted || controller.state.volume == 0.0) {
        if (controller.state.volume == 0.0) {
            controller.setVolume(DEFAULT_UNMUTE_VOLUME)
        }
        controller.setMuted(false)
    } else {
        controller.setMuted(true)
    }
}

private fun handleFrameStepShortcut(event: KeyEvent, controller: PlaybackController): Boolean = when {
    matchesKeyOrChars(event, Key.Comma, STEP_BACK_CHARS) -> {
        controller.stepBackward()
        true
    }
    matchesKeyOrChars(event, Key.Period, STEP_FORWARD_CHARS) -> {
        controller.stepForward()
        true
    }
    else -> false
}
