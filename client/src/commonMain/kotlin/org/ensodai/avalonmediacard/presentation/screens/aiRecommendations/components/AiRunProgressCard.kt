package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_discovered_red_thread
import avalonmediacard.client.generated.resources.ai_recommendations_wave_header_fmt
import avalonmediacard.client.generated.resources.common_cancel
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiRunProgressUiState
import org.jetbrains.compose.resources.stringResource

private const val PROGRESS_ANIM_MS = 260
private const val MIN_PROGRESS_FRACTION = 0.08f
private const val FALLBACK_PROGRESS_FRACTION = 0.1f

@Composable
fun AiRunProgressCard(
    progress: AiRunProgressUiState,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    AvalonSurface(
        modifier = modifier.fillMaxWidth(),
        shape = AvalonTheme.shapes.container,
        color = colors.bgSurface,
        border = BorderStroke(1.dp, colors.borderStrong)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AiRunProgressHeader(progress = progress, onCancel = onCancel)
            AiRunProgressBar(waveNumber = progress.waveNumber, totalWaves = progress.totalWaves)
            progress.redThreadSummary?.let { AiRunRedThreadBox(summary = it) }
            progress.groundingStatsText?.let { MilestoneLine(text = it) }
            progress.criticSummaryText?.let { MilestoneLine(text = it) }
        }
    }
}

@Composable
private fun AiRunProgressHeader(
    progress: AiRunProgressUiState,
    onCancel: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AiRunProgressTitleBlock(progress = progress, modifier = Modifier.weight(1f))
        AvalonButton(
            text = stringResource(Res.string.common_cancel),
            onClick = onCancel,
            variant = AvalonButtonVariant.Secondary,
            size = AvalonButtonSize.Compact
        )
    }
}

@Composable
private fun AiRunProgressTitleBlock(
    progress: AiRunProgressUiState,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val headerText = stringResource(
        Res.string.ai_recommendations_wave_header_fmt,
        progress.waveNumber + 1,
        progress.totalWaves,
        progress.title
    )
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonCircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            strokeWidth = 2.dp,
            color = colors.textPrimary
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            AvalonText(text = headerText, style = AvalonTheme.typography.sectionTitle, color = colors.textPrimary)
            AvalonText(text = progress.detail, style = AvalonTheme.typography.bodyMedium, color = colors.textSecondary)
        }
    }
}

@Composable
private fun AiRunProgressBar(waveNumber: Int, totalWaves: Int) {
    val colors = AvalonTheme.colors
    val targetFraction = if (totalWaves > 0) {
        ((waveNumber + 1).toFloat() / totalWaves.toFloat()).coerceIn(MIN_PROGRESS_FRACTION, 1f)
    } else {
        FALLBACK_PROGRESS_FRACTION
    }
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = PROGRESS_ANIM_MS, easing = FastOutSlowInEasing)
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(AvalonTheme.shapes.micro)
            .background(colors.chartTrack)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animatedFraction)
                .fillMaxHeight()
                .background(colors.chartBarPeak)
        )
    }
}

@Composable
private fun AiRunRedThreadBox(summary: String) {
    val colors = AvalonTheme.colors
    AvalonSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = AvalonTheme.shapes.media,
        color = colors.bgElevated
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AvalonText(
                text = stringResource(Res.string.ai_recommendations_discovered_red_thread),
                style = AvalonTheme.typography.uiLabel,
                color = colors.textPrimary
            )
            AvalonText(
                text = summary,
                style = AvalonTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
private fun MilestoneLine(text: String) {
    val colors = AvalonTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(AvalonTheme.shapes.circle)
                .background(colors.statusLive)
        )
        AvalonText(
            text = text,
            style = AvalonTheme.typography.metadata,
            color = colors.textSecondary
        )
    }
}
