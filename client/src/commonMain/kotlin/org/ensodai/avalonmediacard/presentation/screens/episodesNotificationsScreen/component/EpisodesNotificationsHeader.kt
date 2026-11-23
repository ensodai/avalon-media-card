package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component

import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.episodes_notifications_filter_all
import avalonmediacard.client.generated.resources.episodes_notifications_filter_recent
import avalonmediacard.client.generated.resources.episodes_notifications_filter_unwatched
import avalonmediacard.client.generated.resources.episodes_notifications_mark_all_read
import avalonmediacard.client.generated.resources.episodes_notifications_subtitle
import avalonmediacard.client.generated.resources.episodes_notifications_title
import com.composables.icons.lucide.Bell
import com.composables.icons.lucide.CheckCheck
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.viewState.EpisodeFilter
import org.jetbrains.compose.resources.stringResource


@Composable
fun EpisodesNotificationsHeader(
    totalUnreadCount: Int,
    selectedFilter: EpisodeFilter,
    countAll: Int = 0,
    countRecent: Int = 0,
    countUnwatched: Int = 0,
    onFilterSelected: (EpisodeFilter) -> Unit,
    onMarkAllReadClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(AvalonTheme.colors.bgElevated)
                        .border(1.dp, AvalonTheme.colors.borderSubtle, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    AvalonIcon(
                        imageVector = Lucide.Bell,
                        contentDescription = null,
                        tint = AvalonTheme.colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    AvalonText(
                        text = stringResource(Res.string.episodes_notifications_title),
                        style = AvalonTheme.typography.pageTitle,
                        color = AvalonTheme.colors.textPrimary
                    )
                    AvalonText(
                        text = stringResource(Res.string.episodes_notifications_subtitle),
                        style = AvalonTheme.typography.metadata,
                        color = AvalonTheme.colors.textSecondary
                    )
                }
            }

            if (totalUnreadCount > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .height(36.dp)
                        .tvAndWebHoverEffect(
                            scaleTarget = 1.0f,
                            shape = AvalonTheme.shapes.control,
                            defaultBorderWidth = 1.dp,
                            defaultBorderColor = AvalonTheme.colors.borderSubtle,
                            webHoverBorderWidth = 1.dp,
                            webHoverBorderColor = AvalonTheme.colors.borderStrong,
                            activeBorderWidth = 2.dp,
                            activeBorderColor = AvalonTheme.colors.accentPrimary,
                            onClick = onMarkAllReadClicked
                        )
                        .clip(AvalonTheme.shapes.control)
                        .background(AvalonTheme.colors.bgElevated)
                        .padding(horizontal = 14.dp)
                ) {
                    AvalonIcon(
                        imageVector = Lucide.CheckCheck,
                        contentDescription = null,
                        tint = AvalonTheme.colors.textSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    AvalonText(
                        text = stringResource(Res.string.episodes_notifications_mark_all_read),
                        style = AvalonTheme.typography.uiLabel,
                        color = AvalonTheme.colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Filter tabs with count badges
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NotificationFilterTab(
                label = stringResource(Res.string.episodes_notifications_filter_all),
                count = countAll,
                isSelected = selectedFilter == EpisodeFilter.ALL,
                onClick = { onFilterSelected(EpisodeFilter.ALL) }
            )
            NotificationFilterTab(
                label = stringResource(Res.string.episodes_notifications_filter_recent),
                count = countRecent,
                isSelected = selectedFilter == EpisodeFilter.RECENT_7_DAYS,
                onClick = { onFilterSelected(EpisodeFilter.RECENT_7_DAYS) }
            )
            NotificationFilterTab(
                label = stringResource(Res.string.episodes_notifications_filter_unwatched),
                count = countUnwatched,
                isSelected = selectedFilter == EpisodeFilter.UNWATCHED,
                onClick = { onFilterSelected(EpisodeFilter.UNWATCHED) }
            )
        }
    }
}

@Composable
private fun NotificationFilterTab(
    label: String,
    count: Int,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors

    val animatedBgColor by animateColorAsState(
        if (isSelected) colors.bgOverlay else colors.bgElevated.copy(alpha = 0.6f),
        label = "TabBg"
    )
    val animatedBorderColor by animateColorAsState(
        if (isSelected) colors.borderStrong else colors.borderSubtle,
        label = "TabBorder"
    )
    val animatedTextColor by animateColorAsState(
        if (isSelected) colors.textPrimary else colors.textSecondary,
        label = "TabText"
    )

    Row(
        modifier = Modifier
            .tvAndWebHoverEffect(
                scaleTarget = 1.0f,
                activeBorderWidth = 1.dp,
                activeBorderColor = colors.borderStrong,
                defaultBorderWidth = 1.dp,
                defaultBorderColor = animatedBorderColor,
                shape = RoundedCornerShape(10.dp),
                onClick = onClick
            )
            .clip(RoundedCornerShape(10.dp))
            .background(animatedBgColor)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        AvalonText(
            text = label,
            style = AvalonTheme.typography.uiLabel,
            fontSize = 13.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            color = animatedTextColor
        )
        if (count > 0) {
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isSelected) colors.accentPrimary.copy(alpha = 0.15f) else colors.bgSurface)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                AvalonText(
                    text = count.toString(),
                    style = AvalonTheme.typography.monoTech,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) colors.textPrimary else colors.textMuted
                )
            }
        }
    }
}
