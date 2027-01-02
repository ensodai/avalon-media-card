package org.ensodai.avalonmediacard.presentation.screens.player.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.player_buffering_loading_episode
import avalonmediacard.client.generated.resources.player_buffering_switching_audio
import avalonmediacard.client.generated.resources.player_buffering_switching_quality
import avalonmediacard.client.generated.resources.player_open_external
import avalonmediacard.client.generated.resources.player_seconds_short_fmt
import com.composables.icons.lucide.ChevronLeft
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.ExternalLink
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RotateCcw
import com.composables.icons.lucide.RotateCw
import org.ensodai.avalonmediacard.core.openInExternalPlayer
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonCard
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.CardDefaults
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerBufferingReason
import org.jetbrains.compose.resources.stringResource

private const val SEEK_GRADIENT_WIDTH_FRACTION = 0.42f
private const val SEEK_EXIT_ANIM_MS = 200
private const val SEEK_SCALE_TARGET = 0.82f
private const val SEEK_GLOW_ALPHA = 0.12f
private const val BUFFERING_ALPHA_EMPTY_URL = 0.85f
private const val BUFFERING_ALPHA_ACTIVE_URL = 0.45f
private const val ERROR_CARD_BG_ALPHA = 0.2f
private const val SUBTITLE_BG_ALPHA = 0.65f
private const val SUBTITLE_SHADOW_OFFSET = 2f
private const val SUBTITLE_SHADOW_BLUR = 4f
private const val SUBTITLE_BOTTOM_WITH_CONTROLS_DP = 116
private const val SUBTITLE_BOTTOM_IDLE_DP = 44

@Composable
internal fun BoxScope.SeekSideGradient(isBackward: Boolean) {
    val alignment = if (isBackward) Alignment.CenterStart else Alignment.CenterEnd
    val gradientColors = if (isBackward) {
        listOf(Color.White.copy(alpha = SEEK_GLOW_ALPHA), Color.Transparent)
    } else {
        listOf(Color.Transparent, Color.White.copy(alpha = SEEK_GLOW_ALPHA))
    }
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth(SEEK_GRADIENT_WIDTH_FRACTION)
            .align(alignment)
            .background(Brush.horizontalGradient(gradientColors))
    )
}

@Composable
internal fun BoxScope.SeekFeedbackBadge(
    isBackward: Boolean,
    visible: Boolean,
    accumulatedSeconds: Int
) {
    val alignment = if (isBackward) Alignment.CenterStart else Alignment.CenterEnd
    val paddingMod = if (isBackward) Modifier.padding(start = 48.dp) else Modifier.padding(end = 48.dp)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)) + scaleIn(initialScale = SEEK_SCALE_TARGET),
        exit = fadeOut(tween(SEEK_EXIT_ANIM_MS)) + scaleOut(targetScale = SEEK_SCALE_TARGET),
        modifier = Modifier.align(alignment).then(paddingMod)
    ) {
        SeekFeedbackBadgeCard(isBackward = isBackward, accumulatedSeconds = accumulatedSeconds)
    }
}

@Composable
private fun SeekFeedbackBadgeCard(
    isBackward: Boolean,
    accumulatedSeconds: Int
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val labelArg = if (isBackward) "-$accumulatedSeconds" else "+$accumulatedSeconds"

    Box(
        modifier = Modifier
            .clip(shapes.container)
            .background(colors.bgOverlay)
            .border(1.dp, colors.borderOverlay, shapes.container)
            .padding(horizontal = 24.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            SeekFeedbackBadgeIcons(isBackward = isBackward)
            Spacer(modifier = Modifier.height(6.dp))
            AvalonText(
                text = stringResource(Res.string.player_seconds_short_fmt, labelArg),
                color = colors.textPrimary,
                style = AvalonTheme.typography.cardTitle
            )
        }
    }
}

@Composable
private fun SeekFeedbackBadgeIcons(isBackward: Boolean) {
    val colors = AvalonTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (isBackward) {
            AvalonIcon(
                imageVector = Lucide.RotateCcw,
                contentDescription = null,
                tint = colors.textPrimary,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            AvalonIcon(
                imageVector = Lucide.ChevronLeft,
                contentDescription = null,
                tint = colors.accentPrimary,
                modifier = Modifier.size(24.dp)
            )
        } else {
            AvalonIcon(
                imageVector = Lucide.ChevronRight,
                contentDescription = null,
                tint = colors.accentPrimary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            AvalonIcon(
                imageVector = Lucide.RotateCw,
                contentDescription = null,
                tint = colors.textPrimary,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
internal fun BoxScope.PlaybackErrorOverlay(
    playbackError: String,
    url: String?,
    title: String
) {
    val colors = AvalonTheme.colors
    AvalonCard(
        colors = CardDefaults.cardColors(containerColor = colors.statusDanger.copy(alpha = ERROR_CARD_BG_ALPHA)),
        modifier = Modifier.align(Alignment.Center).padding(24.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AvalonText(
                text = playbackError,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))
            AvalonButton(onClick = { if (url != null) openInExternalPlayer(url, title) }) {
                AvalonIcon(imageVector = Lucide.ExternalLink, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                AvalonText(stringResource(Res.string.player_open_external))
            }
        }
    }
}

@Composable
internal fun PlaybackBufferingOverlay(
    isUrlBlank: Boolean,
    bufferingReason: PlayerBufferingReason = PlayerBufferingReason.Default
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val bgAlpha = if (isUrlBlank) BUFFERING_ALPHA_EMPTY_URL else BUFFERING_ALPHA_ACTIVE_URL
    val statusText = resolveBufferingReasonText(bufferingReason)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgPureCinema.copy(alpha = bgAlpha)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AvalonCircularProgressIndicator(
                color = colors.accentPrimary,
                modifier = Modifier.size(64.dp)
            )
            if (statusText != null) {
                AvalonText(
                    text = statusText,
                    color = colors.textPrimary,
                    style = AvalonTheme.typography.bodyMedium,
                    modifier = Modifier
                        .background(colors.bgOverlay, shapes.control)
                        .border(1.dp, colors.borderStrong, shapes.control)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun resolveBufferingReasonText(reason: PlayerBufferingReason): String? = when (reason) {
    PlayerBufferingReason.Default -> null
    is PlayerBufferingReason.SwitchingAudio ->
        stringResource(Res.string.player_buffering_switching_audio, reason.trackName)
    is PlayerBufferingReason.SwitchingQuality ->
        stringResource(Res.string.player_buffering_switching_quality, reason.qualityLabel)
    is PlayerBufferingReason.LoadingEpisode ->
        stringResource(Res.string.player_buffering_loading_episode, reason.episodeTitle)
}

@Composable
internal fun BoxScope.PlayerSubtitleOverlay(
    subtitleText: String,
    areControlsVisible: Boolean = true
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val bottomPadding by animateDpAsState(
        targetValue = if (areControlsVisible) SUBTITLE_BOTTOM_WITH_CONTROLS_DP.dp else SUBTITLE_BOTTOM_IDLE_DP.dp,
        label = "subtitleBottomPadding"
    )
    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(horizontal = 32.dp)
            .padding(bottom = bottomPadding)
            .background(colors.bgPureCinema.copy(alpha = SUBTITLE_BG_ALPHA), shapes.control)
            .padding(horizontal = 24.dp, vertical = 12.dp)
    ) {
        AvalonText(
            text = subtitleText,
            color = colors.textPrimary,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            style = TextStyle(
                shadow = Shadow(
                    color = colors.bgPureCinema,
                    offset = Offset(SUBTITLE_SHADOW_OFFSET, SUBTITLE_SHADOW_OFFSET),
                    blurRadius = SUBTITLE_SHADOW_BLUR
                )
            )
        )
    }
}
