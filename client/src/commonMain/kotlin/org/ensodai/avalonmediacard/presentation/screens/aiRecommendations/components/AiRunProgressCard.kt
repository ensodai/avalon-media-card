package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_act_1_title
import avalonmediacard.client.generated.resources.ai_recommendations_act_2_title
import avalonmediacard.client.generated.resources.ai_recommendations_act_3_title
import avalonmediacard.client.generated.resources.ai_recommendations_act_4_title
import avalonmediacard.client.generated.resources.ai_recommendations_act_eta_hint
import avalonmediacard.client.generated.resources.ai_recommendations_act_step_fmt
import avalonmediacard.client.generated.resources.ai_recommendations_discovered_red_thread
import avalonmediacard.client.generated.resources.common_cancel
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiRunProgressUiState
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val ACT_1_NUMBER = 1
private const val ACT_2_NUMBER = 2
private const val ACT_3_NUMBER = 3
private const val ACT_COUNT = 4
private const val ACT_ANIM_MS = 280
private const val ACT_1_MAX_WAVE = 1
private const val ACT_2_WAVE = 2
private const val ACT_3_MAX_WAVE = 5
private const val RED_THREAD_MAX_WIDTH_DP = 640

@Composable
fun AiRunProgressCard(
    progress: AiRunProgressUiState,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeAct = resolveActNumber(progress.waveNumber)
    val actTitle = stringResource(resolveActTitleRes(activeAct))

    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        AiRunProgressHeader(
            activeAct = activeAct,
            actTitle = actTitle,
            detail = progress.detail,
            onCancel = onCancel
        )
        FourActSegmentBar(activeAct = activeAct)
        progress.redThreadSummary?.let { summary ->
            EarlyRedThreadReveal(summary = summary)
        }
        if (progress.candidatePool.isNotEmpty()) {
            AiLiveCastingBoard(
                candidates = progress.candidatePool,
                verdicts = progress.criticVerdicts
            )
        }
        MilestonesRow(
            groundingStats = progress.groundingStatsText,
            criticSummary = progress.criticSummaryText
        )
    }
}

private fun resolveActNumber(waveNumber: Int): Int = when {
    waveNumber <= ACT_1_MAX_WAVE -> ACT_1_NUMBER
    waveNumber == ACT_2_WAVE -> ACT_2_NUMBER
    waveNumber <= ACT_3_MAX_WAVE -> ACT_3_NUMBER
    else -> ACT_COUNT
}

private fun resolveActTitleRes(actNumber: Int): StringResource = when (actNumber) {
    ACT_1_NUMBER -> Res.string.ai_recommendations_act_1_title
    ACT_2_NUMBER -> Res.string.ai_recommendations_act_2_title
    ACT_3_NUMBER -> Res.string.ai_recommendations_act_3_title
    else -> Res.string.ai_recommendations_act_4_title
}

@Composable
private fun AiRunProgressHeader(
    activeAct: Int,
    actTitle: String,
    detail: String,
    onCancel: () -> Unit
) {
    val colors = AvalonTheme.colors
    val headerText = stringResource(Res.string.ai_recommendations_act_step_fmt, activeAct, actTitle)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvalonCircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = colors.textPrimary
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AvalonText(text = headerText, style = AvalonTheme.typography.sectionTitle, color = colors.textPrimary)
                val subtitle = detail.ifBlank { stringResource(Res.string.ai_recommendations_act_eta_hint) }
                AvalonText(text = subtitle, style = AvalonTheme.typography.bodyMedium, color = colors.textSecondary)
                if (detail.isNotBlank()) {
                    AvalonText(
                        text = stringResource(Res.string.ai_recommendations_act_eta_hint),
                        style = AvalonTheme.typography.metadata,
                        color = colors.textMuted
                    )
                }
            }
        }
        AvalonButton(
            text = stringResource(Res.string.common_cancel),
            onClick = onCancel,
            variant = AvalonButtonVariant.Ghost,
            size = AvalonButtonSize.Compact
        )
    }
}

@Composable
private fun FourActSegmentBar(activeAct: Int) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (act in 1..ACT_COUNT) {
            val targetColor = when {
                act < activeAct -> colors.textSecondary
                act == activeAct -> colors.accentPrimary
                else -> colors.chartTrack
            }
            val color by animateColorAsState(
                targetValue = targetColor,
                animationSpec = tween(durationMillis = ACT_ANIM_MS)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(3.dp)
                    .clip(AvalonTheme.shapes.circle)
                    .background(color)
            )
        }
    }
}

@Composable
private fun EarlyRedThreadReveal(summary: String) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier
            .widthIn(max = RED_THREAD_MAX_WIDTH_DP.dp)
            .height(IntrinsicSize.Min)
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(modifier = Modifier.width(2.dp).fillMaxHeight().background(colors.accentPrimary))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AvalonText(
                text = stringResource(Res.string.ai_recommendations_discovered_red_thread),
                style = AvalonTheme.typography.uiLabel,
                color = colors.textSecondary
            )
            AvalonText(
                text = summary,
                style = AvalonTheme.typography.bodyLarge,
                color = colors.textBody
            )
        }
    }
}

@Composable
private fun MilestonesRow(groundingStats: String?, criticSummary: String?) {
    val milestones = listOfNotNull(groundingStats, criticSummary)
    if (milestones.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        milestones.forEach { text ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(AvalonTheme.shapes.circle)
                        .background(AvalonTheme.colors.statusLive)
                )
                AvalonText(
                    text = text,
                    style = AvalonTheme.typography.metadata,
                    color = AvalonTheme.colors.textMuted
                )
            }
        }
    }
}
