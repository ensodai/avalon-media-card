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
import avalonmediacard.client.generated.resources.*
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

@Composable
fun MilestonesDialog(
    currentMilestone: TimeMilestoneType,
    totalHours: Long,
    callerFocusRequester: FocusRequester? = null,
    onDismiss: () -> Unit
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val dismissButtonRequester = remember { FocusRequester() }

    data class MilestoneStep(
        val type: TimeMilestoneType,
        val title: String,
        val subtitle: String,
        val minHours: Int
    )

    val steps = listOf(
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
            12
        ),
        MilestoneStep(
            TimeMilestoneType.APOLLO_11,
            stringResource(Res.string.stats_milestone_apollo_title),
            stringResource(Res.string.stats_milestone_apollo_step_desc),
            72
        ),
        MilestoneStep(
            TimeMilestoneType.ORBITAL_MISSION,
            stringResource(Res.string.stats_milestone_orbital_title),
            stringResource(Res.string.stats_milestone_orbital_step_desc),
            150
        ),
        MilestoneStep(
            TimeMilestoneType.ARCHIVIST,
            stringResource(Res.string.stats_milestone_archivist_title),
            stringResource(Res.string.stats_milestone_archivist_step_desc),
            300
        )
    )

    AvalonDialog(
        isOpen = true,
        onDismissRequest = onDismiss,
        callerFocusRequester = callerFocusRequester,
        initialFocusRequester = dismissButtonRequester,
        modifier = Modifier.widthIn(max = 520.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header with flame icon, title and close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AvalonIcon(
                        imageVector = Lucide.Flame,
                        contentDescription = null,
                        tint = colors.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    AvalonText(
                        text = stringResource(Res.string.stats_milestones_dialog_title),
                        style = AvalonTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                }

                AvalonIconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(36.dp)
                ) {
                    AvalonIcon(
                        imageVector = Lucide.X,
                        contentDescription = stringResource(Res.string.common_close),
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Subtitle description
            AvalonText(
                text = stringResource(Res.string.stats_milestones_dialog_desc),
                style = AvalonTheme.typography.bodySmall,
                color = colors.textSecondary,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Milestone progression list
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val currentIdx = steps.indexOfFirst { it.type == currentMilestone }.coerceAtLeast(0)

                steps.forEachIndexed { index, step ->
                    val isCompleted = index < currentIdx
                    val isCurrent = index == currentIdx

                    AvalonSurface(
                        shape = shapes.control,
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
                            // Step status circle
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isCurrent -> colors.accentPrimary
                                            isCompleted -> colors.chartBarDefault
                                            else -> colors.chartTrack
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isCompleted) {
                                    AvalonIcon(
                                        imageVector = Lucide.Check,
                                        contentDescription = null,
                                        tint = colors.bgOverlay,
                                        modifier = Modifier.size(14.dp)
                                    )
                                } else if (isCurrent) {
                                    AvalonIcon(
                                        imageVector = Lucide.Flame,
                                        contentDescription = null,
                                        tint = colors.onAccentPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AvalonText(
                                        text = step.title,
                                        style = AvalonTheme.typography.bodyMedium,
                                        fontWeight = if (isCurrent) FontWeight.Bold else if (isCompleted) FontWeight.Medium else FontWeight.Normal,
                                        color = if (isCurrent) colors.textPrimary else if (isCompleted) colors.textSecondary else colors.textMuted
                                    )
                                    if (isCurrent) {
                                        AvalonSurface(
                                            shape = shapes.micro,
                                            color = colors.accentPrimary
                                        ) {
                                            AvalonText(
                                                text = stringResource(Res.string.stats_milestones_dialog_current_badge),
                                                style = AvalonTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                fontWeight = FontWeight.Bold,
                                                color = colors.onAccentPrimary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                AvalonText(
                                    text = step.subtitle,
                                    style = AvalonTheme.typography.metadata,
                                    color = if (isCurrent) colors.textSecondary else if (isCompleted) colors.textMuted else colors.textMutedOnOverlay,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Action button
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
