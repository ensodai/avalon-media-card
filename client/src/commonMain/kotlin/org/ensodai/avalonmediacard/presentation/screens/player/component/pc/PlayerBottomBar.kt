package org.ensodai.avalonmediacard.presentation.screens.player.component.pc

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.player_controls_next_episode
import avalonmediacard.client.generated.resources.player_controls_prev_episode
import avalonmediacard.client.generated.resources.player_fullscreen
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Maximize
import com.composables.icons.lucide.Minimize
import com.composables.icons.lucide.Pause
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.SkipBack
import com.composables.icons.lucide.SkipForward
import org.ensodai.avalonmediacard.core.PlaybackController
import org.ensodai.avalonmediacard.core.PlaybackState
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions
import org.ensodai.avalonmediacard.presentation.screens.player.component.PremiumSeekBar
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState
import org.jetbrains.compose.resources.stringResource

private const val SECONDS_PER_MINUTE = 60
private const val EXPECTED_DURATION_RATIO = 1.5
private const val MIN_ACTIVE_TIME_SEC = 5.0
private const val DEFAULT_UNMUTE_VOLUME = 0.5

fun formatTime(seconds: Double): String {
    if (seconds.isNaN() || seconds.isInfinite()) return "00:00"
    val mins = (seconds / SECONDS_PER_MINUTE).toInt()
    val secs = (seconds % SECONDS_PER_MINUTE).toInt()
    return "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
}

@Composable
fun PlayerBottomBar(
    state: PlayerViewState,
    actions: PlayerActions,
    controller: PlaybackController,
    modifier: Modifier = Modifier,
    onMenuOpenChanged: (Boolean) -> Unit = {}
) {
    val ctrlState = controller.state
    val currentTime = ctrlState.currentTime
    val duration = resolveEffectiveDuration(state.duration, ctrlState, currentTime)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 24.dp)
    ) {
        BottomBarSeekSection(
            currentTime = currentTime,
            duration = duration,
            bufferAheadSeconds = ctrlState.bufferAheadSeconds,
            onSeek = { actions.onSeek(it) }
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomBarLeftControls(
                state = state,
                actions = actions,
                controller = controller,
                duration = duration
            )
            Spacer(modifier = Modifier.weight(1f))
            BottomBarRightControls(
                state = state,
                actions = actions,
                controller = controller,
                onMenuOpenChanged = onMenuOpenChanged
            )
        }
    }
}

internal fun resolveEffectiveDuration(
    expectedDur: Double,
    ctrlState: PlaybackState,
    currentTime: Double = ctrlState.currentTime
): Double {
    val validCtrlDur = ctrlState.duration.takeIf { it > 0.0 && it.isFinite() }
    val isFinishedBuffering = !ctrlState.isBuffering && currentTime > MIN_ACTIVE_TIME_SEC
    return when {
        validCtrlDur != null && validCtrlDur > currentTime + 1.0 -> pickPreferredDuration(validCtrlDur, expectedDur)
        expectedDur > 0.0 -> expectedDur
        validCtrlDur != null && isFinishedBuffering -> validCtrlDur
        else -> 0.0
    }
}

private fun pickPreferredDuration(ctrlDur: Double, expectedDur: Double): Double =
    if (expectedDur > 0.0 && expectedDur > ctrlDur * EXPECTED_DURATION_RATIO) expectedDur else ctrlDur

@Composable
private fun BottomBarSeekSection(
    currentTime: Double,
    duration: Double,
    bufferAheadSeconds: Double,
    onSeek: (Double) -> Unit
) {
    if (duration > 0.0) {
        val safeDuration = if (duration > currentTime) duration.toFloat() else (currentTime.toFloat() + 1f)
        val safeCurrentTime = currentTime.toFloat().coerceIn(0f, safeDuration)
        PremiumSeekBar(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 8.dp),
            currentTime = safeCurrentTime.toDouble(),
            duration = safeDuration.toDouble(),
            bufferTime = currentTime + bufferAheadSeconds,
            onSeek = onSeek
        )
    } else {
        AvalonText(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .padding(top = 16.dp, bottom = 8.dp),
            text = "Live / TS",
            color = AvalonTheme.colors.textSecondary,
            style = AvalonTheme.typography.metadata
        )
    }
}

@Composable
private fun BottomBarLeftControls(
    state: PlayerViewState,
    actions: PlayerActions,
    controller: PlaybackController,
    duration: Double
) {
    val colors = AvalonTheme.colors
    val ctrlState = controller.state
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .background(colors.bgOverlay, CircleShape)
            .border(1.dp, colors.borderOverlay, CircleShape)
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        BottomBarTransportButtons(state, actions, ctrlState.isPlaying)
        BottomBarTimeDisplay(
            currentTime = ctrlState.currentTime,
            duration = duration,
            isBuffering = ctrlState.isBuffering
        )
        BottomBarVolumeControl(controller = controller)
    }
}

@Composable
private fun BottomBarTransportButtons(
    state: PlayerViewState,
    actions: PlayerActions,
    isPlaying: Boolean
) {
    val colors = AvalonTheme.colors
    if (state.hasEpisodesContext) {
        EpisodeTransportButton(
            isNext = false,
            isEnabled = state.prevEpisode != null,
            onClick = actions.onPrevEpisodeClicked
        )
    }
    BottomBarCircleIcon(
        icon = if (isPlaying) Lucide.Pause else Lucide.Play,
        contentDescription = "Play/Pause",
        tint = colors.textPrimary,
        iconSize = 24.dp,
        onClick = { actions.onPlayPauseClicked() }
    )
    if (state.hasEpisodesContext) {
        EpisodeTransportButton(
            isNext = true,
            isEnabled = state.nextEpisode != null,
            onClick = actions.onNextEpisodeClicked
        )
    }
}

@Composable
private fun EpisodeTransportButton(isNext: Boolean, isEnabled: Boolean, onClick: () -> Unit) {
    val colors = AvalonTheme.colors
    val icon = if (isNext) Lucide.SkipForward else Lucide.SkipBack
    val descRes = if (isNext) Res.string.player_controls_next_episode else Res.string.player_controls_prev_episode
    BottomBarCircleIcon(
        icon = icon,
        contentDescription = stringResource(descRes),
        tint = if (isEnabled) colors.textPrimary else colors.textMuted,
        iconSize = 20.dp,
        onClick = onClick
    )
}

@Composable
private fun BottomBarTimeDisplay(
    currentTime: Double,
    duration: Double,
    isBuffering: Boolean
) {
    val colors = AvalonTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        AvalonText(
            text = formatTime(currentTime),
            color = colors.textPrimary,
            style = AvalonTheme.typography.monoTech
        )
        if (duration > 0.0 && (duration > currentTime || !isBuffering)) {
            AvalonText(
                text = " / ${formatTime(duration)}",
                color = colors.textSecondary,
                style = AvalonTheme.typography.monoTech
            )
        }
    }
}

@Composable
private fun BottomBarVolumeControl(controller: PlaybackController) {
    val ctrlState = controller.state
    VolumeControl(
        volume = ctrlState.volume,
        isMuted = ctrlState.isMuted,
        onVolumeChange = { newVol ->
            if (newVol > 0.0 && ctrlState.isMuted) controller.setMuted(false)
            controller.setVolume(newVol)
        },
        onToggleMute = {
            if (ctrlState.isMuted || ctrlState.volume == 0.0) {
                if (ctrlState.volume == 0.0) controller.setVolume(DEFAULT_UNMUTE_VOLUME)
                controller.setMuted(false)
            } else {
                controller.setMuted(true)
            }
        }
    )
}

@Composable
private fun BottomBarRightControls(
    state: PlayerViewState,
    actions: PlayerActions,
    controller: PlaybackController,
    onMenuOpenChanged: (Boolean) -> Unit
) {
    val colors = AvalonTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .background(colors.bgOverlay, CircleShape)
            .border(1.dp, colors.borderOverlay, CircleShape)
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        AudioTrackSelectorButton(state, actions, controller, onMenuOpenChanged)
        SubtitleTrackSelectorButton(state, actions, controller, onMenuOpenChanged)
        QualitySelectorButton(state, actions, onMenuOpenChanged)
        SettingsMenuButton(state, actions, onMenuOpenChanged)
        BottomBarCircleIcon(
            icon = if (state.isFullscreen) Lucide.Minimize else Lucide.Maximize,
            contentDescription = stringResource(Res.string.player_fullscreen),
            tint = colors.textPrimary,
            onClick = { actions.onToggleFullscreen() }
        )
    }
}
