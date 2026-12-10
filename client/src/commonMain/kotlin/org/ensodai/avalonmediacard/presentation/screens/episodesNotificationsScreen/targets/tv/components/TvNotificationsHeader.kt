package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.targets.tv.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.episodes_notifications_filter_all
import avalonmediacard.client.generated.resources.episodes_notifications_filter_recent
import avalonmediacard.client.generated.resources.episodes_notifications_filter_unwatched
import avalonmediacard.client.generated.resources.episodes_notifications_mark_all_read
import avalonmediacard.client.generated.resources.episodes_notifications_title
import com.composables.icons.lucide.Bell
import com.composables.icons.lucide.CheckCheck
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.initialFocus
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.viewState.EpisodeFilter
import org.jetbrains.compose.resources.stringResource

private const val READ_BUTTON_HOVER_SCALE = 1.04f
private const val READ_BUTTON_BORDER_ALPHA = 0.35f
private const val READ_BUTTON_BG_ALPHA = 0.12f
private const val TAB_HOVER_SCALE = 1.05f
private const val TAB_UNSELECTED_BG_ALPHA = 0.35f
private const val TAB_SELECTED_BADGE_ALPHA = 0.25f
private const val TAB_UNSELECTED_BADGE_ALPHA = 0.08f
private const val TAB_BORDER_ALPHA = 0.25f

/**
 * Компактная ТВ-шапка в одну строку: Заголовок + Фильтры + Действие "Прочитать все".
 * Экономит более 120dp вертикального пространства для контента.
 */
@Composable
fun TvNotificationsHeader(
    modifier: Modifier = Modifier,
    totalUnreadCount: Int,
    selectedFilter: EpisodeFilter,
    countAll: Int = 0,
    countRecent: Int = 0,
    countUnwatched: Int = 0,
    onFilterSelected: (EpisodeFilter) -> Unit,
    onMarkAllReadClicked: () -> Unit,
    firstTabFocusRequester: FocusRequester? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.focusGroup()
        ) {
            TvHeaderBrand()
            Spacer(modifier = Modifier.width(6.dp))
            TvHeaderFilterTabs(
                selectedFilter = selectedFilter,
                countAll = countAll,
                countRecent = countRecent,
                countUnwatched = countUnwatched,
                onFilterSelected = onFilterSelected,
                firstTabFocusRequester = firstTabFocusRequester
            )
        }
        if (totalUnreadCount > 0) {
            TvMarkAllReadButton(onClick = onMarkAllReadClicked)
        }
    }
}

@Composable
private fun TvHeaderFilterTabs(
    selectedFilter: EpisodeFilter,
    countAll: Int,
    countRecent: Int,
    countUnwatched: Int,
    onFilterSelected: (EpisodeFilter) -> Unit,
    firstTabFocusRequester: FocusRequester?
) {
    TvFilterTab(
        label = stringResource(Res.string.episodes_notifications_filter_all),
        count = countAll,
        isSelected = selectedFilter == EpisodeFilter.ALL,
        onClick = { onFilterSelected(EpisodeFilter.ALL) },
        modifier = Modifier.initialFocus(firstTabFocusRequester)
    )
    TvFilterTab(
        label = stringResource(Res.string.episodes_notifications_filter_recent),
        count = countRecent,
        isSelected = selectedFilter == EpisodeFilter.RECENT_7_DAYS,
        onClick = { onFilterSelected(EpisodeFilter.RECENT_7_DAYS) }
    )
    TvFilterTab(
        label = stringResource(Res.string.episodes_notifications_filter_unwatched),
        count = countUnwatched,
        isSelected = selectedFilter == EpisodeFilter.UNWATCHED,
        onClick = { onFilterSelected(EpisodeFilter.UNWATCHED) }
    )
}

@Composable
private fun TvHeaderBrand() {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(AvalonTheme.colors.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = Lucide.Bell,
            contentDescription = null,
            tint = AvalonTheme.colors.onPrimaryContainer,
            modifier = Modifier.size(20.dp)
        )
    }
    AvalonText(
        text = stringResource(Res.string.episodes_notifications_title),
        style = AvalonTheme.typography.cardTitle,
        fontWeight = FontWeight.Bold,
        color = AvalonTheme.colors.onSurface
    )
}

@Composable
private fun TvMarkAllReadButton(onClick: () -> Unit) {
    val shape = AvalonTheme.shapes.control
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .tvAndWebHoverEffect(
                scaleTarget = READ_BUTTON_HOVER_SCALE,
                activeBorderWidth = 1.5.dp,
                activeBorderColor = AvalonTheme.colors.primary,
                defaultBorderWidth = 1.dp,
                defaultBorderColor = AvalonTheme.colors.primary.copy(alpha = READ_BUTTON_BORDER_ALPHA),
                shape = shape,
                tiltEnabled = false,
                onClick = onClick
            )
            .clip(shape)
            .background(AvalonTheme.colors.primary.copy(alpha = READ_BUTTON_BG_ALPHA))
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        AvalonIcon(
            imageVector = Lucide.CheckCheck,
            contentDescription = null,
            tint = AvalonTheme.colors.primary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        AvalonText(
            text = stringResource(Res.string.episodes_notifications_mark_all_read),
            color = AvalonTheme.colors.primary,
            style = AvalonTheme.typography.microCaption,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun TvFilterTab(
    label: String,
    count: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val animatedTextColor by animateColorAsState(if (isSelected) colors.onPrimary else colors.onSurface)

    Row(
        modifier = modifier.tvFilterTabStyle(isSelected = isSelected, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        AvalonText(
            text = label,
            style = AvalonTheme.typography.metadata,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = animatedTextColor
        )
        if (count > 0) {
            Spacer(modifier = Modifier.width(6.dp))
            TvFilterTabCountBadge(count = count, isSelected = isSelected)
        }
    }
}

@Composable
private fun Modifier.tvFilterTabStyle(
    isSelected: Boolean,
    onClick: () -> Unit
): Modifier {
    val colors = AvalonTheme.colors
    val animatedBgColor by animateColorAsState(
        if (isSelected) colors.primary else colors.surfaceVariant.copy(alpha = TAB_UNSELECTED_BG_ALPHA)
    )
    val defaultBorderColor = if (isSelected) Color.Transparent else colors.outlineVariant.copy(alpha = TAB_BORDER_ALPHA)
    val shape = AvalonTheme.shapes.circle
    return this
        .tvAndWebHoverEffect(
            scaleTarget = TAB_HOVER_SCALE,
            activeBorderWidth = 2.dp,
            activeBorderColor = if (isSelected) colors.onPrimary else colors.primary,
            defaultBorderWidth = 1.dp,
            defaultBorderColor = defaultBorderColor,
            shape = shape,
            tiltEnabled = false,
            onClick = onClick
        )
        .clip(shape)
        .background(animatedBgColor)
        .padding(horizontal = 13.dp, vertical = 6.dp)
}

@Composable
private fun TvFilterTabCountBadge(
    count: Int,
    isSelected: Boolean
) {
    val colors = AvalonTheme.colors
    val badgeBgColor = if (isSelected) {
        colors.onPrimary.copy(alpha = TAB_SELECTED_BADGE_ALPHA)
    } else {
        colors.onSurface.copy(alpha = TAB_UNSELECTED_BADGE_ALPHA)
    }
    val badgeTextColor = if (isSelected) colors.onPrimary else colors.onSurfaceVariant

    Box(
        modifier = Modifier
            .clip(AvalonTheme.shapes.control)
            .background(badgeBgColor)
            .padding(horizontal = 7.dp, vertical = 1.5.dp),
        contentAlignment = Alignment.Center
    ) {
        AvalonText(
            text = count.toString(),
            style = AvalonTheme.typography.monoTech,
            fontWeight = FontWeight.Bold,
            color = badgeTextColor
        )
    }
}
