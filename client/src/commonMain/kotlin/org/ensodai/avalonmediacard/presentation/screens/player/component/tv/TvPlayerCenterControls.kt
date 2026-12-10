package org.ensodai.avalonmediacard.presentation.screens.player.component.tv

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.player_controls_next_10
import avalonmediacard.client.generated.resources.player_controls_next_episode
import avalonmediacard.client.generated.resources.player_controls_pause
import avalonmediacard.client.generated.resources.player_controls_play
import avalonmediacard.client.generated.resources.player_controls_prev_10
import avalonmediacard.client.generated.resources.player_controls_prev_episode
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pause
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.RotateCcw
import com.composables.icons.lucide.RotateCw
import com.composables.icons.lucide.SkipBack
import com.composables.icons.lucide.SkipForward
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.core.PlaybackController
import org.ensodai.avalonmediacard.presentation.screens.player.component.PlayerIslandIconButton
import org.jetbrains.compose.resources.stringResource

private const val SEEK_DELTA_SECONDS = 10.0

/**
 * Центральный блок кнопок управления воспроизведением (Play/Pause, Перемотка, Предыдущая/Следующая серия).
 */
@Composable
fun TvPlayerCenterControls(
    controller: PlaybackController,
    hasEpisodesContext: Boolean,
    prevEpisode: MediaStream?,
    nextEpisode: MediaStream?,
    onSelectEpisode: (MediaStream) -> Unit,
    playPauseFocusRequester: FocusRequester,
    onPlayPauseClick: (() -> Unit)? = null,
    onSeek: ((Double) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isPlaying = controller.state.isPlaying
    Row(
        modifier = modifier.focusGroup(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (hasEpisodesContext) {
            TvEpisodeStepButton(isNext = false, episode = prevEpisode, onSelectEpisode = onSelectEpisode)
            Spacer(modifier = Modifier.width(16.dp))
        }
        TvSeekDeltaButton(isForward = false, controller = controller, onSeek = onSeek)
        Spacer(modifier = Modifier.width(20.dp))
        TvCenterPlayPauseButton(isPlaying, controller, playPauseFocusRequester, onPlayPauseClick)
        Spacer(modifier = Modifier.width(20.dp))
        TvSeekDeltaButton(isForward = true, controller = controller, onSeek = onSeek)
        if (hasEpisodesContext) {
            Spacer(modifier = Modifier.width(16.dp))
            TvEpisodeStepButton(isNext = true, episode = nextEpisode, onSelectEpisode = onSelectEpisode)
        }
    }
}

@Composable
private fun TvSeekDeltaButton(
    isForward: Boolean,
    controller: PlaybackController,
    onSeek: ((Double) -> Unit)?
) {
    val delta = if (isForward) SEEK_DELTA_SECONDS else -SEEK_DELTA_SECONDS
    val description = if (isForward) {
        stringResource(Res.string.player_controls_next_10)
    } else {
        stringResource(Res.string.player_controls_prev_10)
    }
    PlayerIslandIconButton(
        icon = if (isForward) Lucide.RotateCw else Lucide.RotateCcw,
        contentDescription = description,
        size = 52.dp,
        iconSize = 24.dp,
        onClick = { seekByDelta(controller, controller.state.currentTime, controller.state.duration, delta, onSeek) }
    )
}

@Composable
private fun TvEpisodeStepButton(
    isNext: Boolean,
    episode: MediaStream?,
    onSelectEpisode: (MediaStream) -> Unit
) {
    val description = if (isNext) {
        stringResource(Res.string.player_controls_next_episode)
    } else {
        stringResource(Res.string.player_controls_prev_episode)
    }
    PlayerIslandIconButton(
        icon = if (isNext) Lucide.SkipForward else Lucide.SkipBack,
        contentDescription = description,
        size = 48.dp,
        iconSize = 22.dp,
        tint = if (episode != null) Color.White else Color.White.copy(alpha = 0.3f),
        onClick = { episode?.let(onSelectEpisode) }
    )
}

@Composable
private fun TvCenterPlayPauseButton(
    isPlaying: Boolean,
    controller: PlaybackController,
    focusRequester: FocusRequester,
    onPlayPauseClick: (() -> Unit)?
) {
    val description = if (isPlaying) {
        stringResource(Res.string.player_controls_pause)
    } else {
        stringResource(Res.string.player_controls_play)
    }
    PlayerIslandIconButton(
        icon = if (isPlaying) Lucide.Pause else Lucide.Play,
        contentDescription = description,
        size = 68.dp,
        iconSize = 34.dp,
        tint = Color.White,
        onClick = {
            if (onPlayPauseClick != null) {
                onPlayPauseClick()
            } else if (isPlaying) {
                controller.pause()
            } else {
                controller.play()
            }
        },
        modifier = Modifier.focusRequester(focusRequester)
    )
}

private fun seekByDelta(
    controller: PlaybackController,
    currentTime: Double,
    duration: Double,
    delta: Double,
    onSeek: ((Double) -> Unit)?
) {
    val target = if (delta < 0) {
        (currentTime + delta).coerceAtLeast(0.0)
    } else {
        (currentTime + delta).coerceAtMost(duration)
    }
    if (onSeek != null) onSeek(target) else controller.seek(target)
}
