package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component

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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSegmentedControl
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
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
    Column(modifier = modifier.fillMaxWidth()) {
        NotificationsHeaderTopBar(
            totalUnreadCount = totalUnreadCount,
            onMarkAllReadClicked = onMarkAllReadClicked
        )
        Spacer(modifier = Modifier.height(16.dp))
        NotificationsFilterControl(
            selectedFilter = selectedFilter,
            onFilterSelected = onFilterSelected
        )
    }
}

@Composable
private fun NotificationsHeaderTopBar(
    totalUnreadCount: Int,
    onMarkAllReadClicked: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NotificationsHeaderTitle()
        if (totalUnreadCount > 0) {
            AvalonButton(
                text = stringResource(Res.string.episodes_notifications_mark_all_read),
                onClick = onMarkAllReadClicked,
                variant = AvalonButtonVariant.Secondary,
                size = AvalonButtonSize.Compact,
                leadingIcon = {
                    AvalonIcon(
                        imageVector = Lucide.CheckCheck,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                }
            )
        }
    }
}

@Composable
private fun NotificationsHeaderTitle() {
    Row(verticalAlignment = Alignment.CenterVertically) {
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
}

@Composable
private fun NotificationsFilterControl(
    selectedFilter: EpisodeFilter,
    onFilterSelected: (EpisodeFilter) -> Unit
) {
    AvalonSegmentedControl(
        items = listOf(EpisodeFilter.ALL, EpisodeFilter.RECENT_7_DAYS, EpisodeFilter.UNWATCHED),
        selectedItem = selectedFilter,
        isCompact = true,
        onItemSelected = onFilterSelected,
        itemLabel = { filter ->
            val label = when (filter) {
                EpisodeFilter.ALL -> stringResource(Res.string.episodes_notifications_filter_all)
                EpisodeFilter.RECENT_7_DAYS -> stringResource(Res.string.episodes_notifications_filter_recent)
                EpisodeFilter.UNWATCHED -> stringResource(Res.string.episodes_notifications_filter_unwatched)
            }
            AvalonText(
                text = label,
                style = AvalonTheme.typography.uiLabel,
                fontSize = 13.sp
            )
        }
    )
}

