package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_action_rerun_with_edits
import avalonmediacard.client.generated.resources.ai_recommendations_action_retry
import avalonmediacard.client.generated.resources.ai_recommendations_act_eta_hint
import avalonmediacard.client.generated.resources.ai_recommendations_delete_session
import avalonmediacard.client.generated.resources.ai_recommendations_draft_failed_hint
import avalonmediacard.client.generated.resources.ai_recommendations_red_thread_title
import avalonmediacard.client.generated.resources.ai_recommendations_status_running
import avalonmediacard.client.generated.resources.ai_recommendations_unfinished_label
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RotateCcw
import com.composables.icons.lucide.Trash2
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSessionDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSessionStatus
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonIconButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

private const val STAGE_TEXT_MAX_WIDTH_DP = 640

@Composable
internal fun AiUnfinishedSessionView(
    session: AiRecommendationSessionDto,
    onRetry: () -> Unit,
    onRerunWithEdits: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val isRunning = session.status == AiRecommendationSessionStatus.RUNNING
    val dateText = formatSessionShortDate(session.createdAtEpochMs)
    val hintRes = if (isRunning) {
        Res.string.ai_recommendations_act_eta_hint
    } else {
        Res.string.ai_recommendations_draft_failed_hint
    }
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        UnfinishedSessionHeader(title = session.title, dateText = dateText, isRunning = isRunning, onDelete = onDelete)
        AvalonText(
            text = stringResource(hintRes),
            style = AvalonTheme.typography.bodyLarge,
            color = colors.textSecondary,
            modifier = Modifier.widthIn(max = STAGE_TEXT_MAX_WIDTH_DP.dp)
        )
        if (!session.redThreadSummary.isNullOrBlank()) {
            SavedRedThreadNote(summary = session.redThreadSummary.orEmpty())
        }
        if (!isRunning) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                AvalonButton(
                    text = stringResource(Res.string.ai_recommendations_action_retry),
                    onClick = onRetry,
                    variant = AvalonButtonVariant.Primary
                )
                AvalonButton(
                    text = stringResource(Res.string.ai_recommendations_action_rerun_with_edits),
                    onClick = onRerunWithEdits,
                    variant = AvalonButtonVariant.Secondary,
                    leadingIcon = { AvalonIcon(Lucide.RotateCcw, null, modifier = Modifier.size(15.dp)) }
                )
            }
        }
    }
}

@Composable
private fun UnfinishedSessionHeader(title: String, dateText: String, isRunning: Boolean, onDelete: () -> Unit) {
    val colors = AvalonTheme.colors
    val statusText = stringResource(
        if (isRunning) Res.string.ai_recommendations_status_running else Res.string.ai_recommendations_unfinished_label
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (isRunning) {
                    AvalonCircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 2.dp,
                        color = colors.accentPrimary
                    )
                } else {
                    Box(modifier = Modifier.size(8.dp).clip(AvalonTheme.shapes.circle).background(colors.statusDanger))
                }
                AvalonText(
                    text = "$statusText · $dateText",
                    style = AvalonTheme.typography.metadata,
                    color = if (isRunning) colors.textSecondary else colors.statusDanger
                )
            }
            AvalonText(text = title, style = AvalonTheme.typography.pageTitle, color = colors.textPrimary)
        }
        AvalonIconButton(
            onClick = onDelete,
            contentDescription = stringResource(Res.string.ai_recommendations_delete_session),
            variant = AvalonButtonVariant.Ghost,
            size = AvalonButtonSize.Compact
        ) {
            AvalonIcon(Lucide.Trash2, null, modifier = Modifier.size(16.dp), tint = colors.statusDanger)
        }
    }
}

@Composable
private fun SavedRedThreadNote(summary: String) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier.widthIn(max = STAGE_TEXT_MAX_WIDTH_DP.dp).height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(modifier = Modifier.width(2.dp).fillMaxHeight().background(colors.borderStrong))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AvalonText(
                text = stringResource(Res.string.ai_recommendations_red_thread_title),
                style = AvalonTheme.typography.microCaption,
                color = colors.textMuted
            )
            AvalonText(text = summary, style = AvalonTheme.typography.bodyMedium, color = colors.textBody)
        }
    }
}
