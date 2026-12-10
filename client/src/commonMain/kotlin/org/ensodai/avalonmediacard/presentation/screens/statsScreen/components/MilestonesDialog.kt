package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.common_close
import avalonmediacard.client.generated.resources.stats_milestone_apollo_step_desc
import avalonmediacard.client.generated.resources.stats_milestone_apollo_title
import avalonmediacard.client.generated.resources.stats_milestone_archivist_step_desc
import avalonmediacard.client.generated.resources.stats_milestone_archivist_title
import avalonmediacard.client.generated.resources.stats_milestone_first_steps_desc
import avalonmediacard.client.generated.resources.stats_milestone_first_steps_title
import avalonmediacard.client.generated.resources.stats_milestone_lotr_step_desc
import avalonmediacard.client.generated.resources.stats_milestone_lotr_title
import avalonmediacard.client.generated.resources.stats_milestone_orbital_step_desc
import avalonmediacard.client.generated.resources.stats_milestone_orbital_title
import avalonmediacard.client.generated.resources.stats_milestones_dialog_current_badge
import avalonmediacard.client.generated.resources.stats_milestones_dialog_desc
import avalonmediacard.client.generated.resources.stats_milestones_dialog_dismiss
import avalonmediacard.client.generated.resources.stats_milestones_dialog_title
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Flame
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.contract.model.TimeMilestoneType
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonDialog
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonIconButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

private const val DIALOG_MAX_WIDTH_DP = 520
private const val HOURS_LOTR = 12
private const val HOURS_APOLLO = 72
private const val HOURS_ORBITAL = 150
private const val HOURS_ARCHIVIST = 300
private const val DESC_LINE_HEIGHT_SP = 18
private const val BADGE_FONT_SIZE_SP = 9

private data class MilestoneStep(
    val type: TimeMilestoneType,
    val title: String,
    val subtitle: String,
    val minHours: Int
)

@Suppress("UnusedParameter")
@Composable
fun MilestonesDialog(
    currentMilestone: TimeMilestoneType,
    totalHours: Long,
    callerFocusRequester: FocusRequester? = null,
    onDismiss: () -> Unit
) {
    val dismissButtonRequester = remember { FocusRequester() }
    val steps = rememberMilestoneSteps()
    val currentIdx = steps.indexOfFirst { it.type == currentMilestone }.coerceAtLeast(0)

    AvalonDialog(
        isOpen = true,
        onDismissRequest = onDismiss,
        callerFocusRequester = callerFocusRequester,
        initialFocusRequester = dismissButtonRequester,
        modifier = Modifier.widthIn(max = DIALOG_MAX_WIDTH_DP.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            MilestonesDialogHeader(onDismiss = onDismiss)
            Spacer(modifier = Modifier.height(14.dp))
            AvalonText(
                text = stringResource(Res.string.stats_milestones_dialog_desc),
                style = AvalonTheme.typography.bodySmall,
                color = AvalonTheme.colors.textSecondary,
                lineHeight = DESC_LINE_HEIGHT_SP.sp
            )
            Spacer(modifier = Modifier.height(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                steps.forEachIndexed { index, step ->
                    MilestoneStepRow(step = step, isCompleted = index < currentIdx, isCurrent = index == currentIdx)
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            AvalonButton(
                text = stringResource(Res.string.stats_milestones_dialog_dismiss),
                onClick = onDismiss,
                variant = AvalonButtonVariant.Secondary,
                size = AvalonButtonSize.Standard,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(dismissButtonRequester)
            )
        }
    }
}

@Composable
private fun rememberMilestoneSteps(): List<MilestoneStep> = listOf(
    MilestoneStep(
        TimeMilestoneType.FIRST_STEPS,
        stringResource(Res.string.stats_milestone_first_steps_title),
        stringResource(Res.string.stats_milestone_first_steps_desc),
        0
    ),
    MilestoneStep(
        TimeMilestoneType.LOTR_MARATHON,
        stringResource(Res.string.stats_milestone_lotr_title),
        stringResource(Res.string.stats_milestone_lotr_step_desc),
        HOURS_LOTR
    ),
    MilestoneStep(
        TimeMilestoneType.APOLLO_11,
        stringResource(Res.string.stats_milestone_apollo_title),
        stringResource(Res.string.stats_milestone_apollo_step_desc),
        HOURS_APOLLO
    ),
    MilestoneStep(
        TimeMilestoneType.ORBITAL_MISSION,
        stringResource(Res.string.stats_milestone_orbital_title),
        stringResource(Res.string.stats_milestone_orbital_step_desc),
        HOURS_ORBITAL
    ),
    MilestoneStep(
        TimeMilestoneType.ARCHIVIST,
        stringResource(Res.string.stats_milestone_archivist_title),
        stringResource(Res.string.stats_milestone_archivist_step_desc),
        HOURS_ARCHIVIST
    )
)

@Composable
private fun MilestonesDialogHeader(onDismiss: () -> Unit) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = stringResource(Res.string.stats_milestones_dialog_title),
            style = AvalonTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary
        )
        AvalonIconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
            AvalonIcon(
                imageVector = Lucide.X,
                contentDescription = stringResource(Res.string.common_close),
                tint = colors.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun MilestoneStepRow(
    step: MilestoneStep,
    isCompleted: Boolean,
    isCurrent: Boolean
) {
    val colors = AvalonTheme.colors
    AvalonSurface(
        shape = AvalonTheme.shapes.control,
        color = if (isCurrent) colors.bgElevated else Color.Transparent,
        border = if (isCurrent) BorderStroke(1.dp, colors.borderSubtle) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MilestoneStepBadge(isCompleted = isCompleted, isCurrent = isCurrent)
            Spacer(modifier = Modifier.width(12.dp))
            MilestoneStepTexts(
                step = step,
                isCompleted = isCompleted,
                isCurrent = isCurrent,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MilestoneStepBadge(isCompleted: Boolean, isCurrent: Boolean) {
    val colors = AvalonTheme.colors
    val badgeColor = when {
        isCurrent -> colors.accentPrimary
        isCompleted -> colors.chartBarDefault
        else -> colors.chartTrack
    }
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(badgeColor),
        contentAlignment = Alignment.Center
    ) {
        if (isCompleted) {
            AvalonIcon(
                Lucide.Check,
                contentDescription = null,
                tint = colors.bgOverlay,
                modifier = Modifier.size(14.dp)
            )
        } else if (isCurrent) {
            AvalonIcon(
                Lucide.Flame,
                contentDescription = null,
                tint = colors.onAccentPrimary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

private data class MilestoneTextStyle(
    val titleWeight: FontWeight,
    val titleColor: Color,
    val subtitleColor: Color
)

@Composable
private fun resolveMilestoneTextStyle(isCompleted: Boolean, isCurrent: Boolean): MilestoneTextStyle {
    val colors = AvalonTheme.colors
    return when {
        isCurrent -> MilestoneTextStyle(FontWeight.Bold, colors.textPrimary, colors.textSecondary)
        isCompleted -> MilestoneTextStyle(FontWeight.Medium, colors.textSecondary, colors.textMuted)
        else -> MilestoneTextStyle(FontWeight.Normal, colors.textMuted, colors.textMutedOnOverlay)
    }
}

@Composable
private fun MilestoneStepTexts(
    step: MilestoneStep,
    isCompleted: Boolean,
    isCurrent: Boolean,
    modifier: Modifier = Modifier
) {
    val style = resolveMilestoneTextStyle(isCompleted = isCompleted, isCurrent = isCurrent)
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvalonText(
                text = step.title,
                style = AvalonTheme.typography.bodyMedium,
                fontWeight = style.titleWeight,
                color = style.titleColor
            )
            if (isCurrent) {
                MilestoneCurrentBadge()
            }
        }
        AvalonText(
            text = step.subtitle,
            style = AvalonTheme.typography.metadata,
            color = style.subtitleColor,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

@Composable
private fun MilestoneCurrentBadge() {
    val colors = AvalonTheme.colors
    AvalonSurface(shape = AvalonTheme.shapes.micro, color = colors.accentPrimary) {
        AvalonText(
            text = stringResource(Res.string.stats_milestones_dialog_current_badge),
            style = AvalonTheme.typography.labelSmall.copy(fontSize = BADGE_FONT_SIZE_SP.sp),
            fontWeight = FontWeight.Bold,
            color = colors.onAccentPrimary,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
