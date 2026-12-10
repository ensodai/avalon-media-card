package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.stats_day_activity_completed
import avalonmediacard.client.generated.resources.stats_day_activity_hours_mins_fmt
import avalonmediacard.client.generated.resources.stats_day_activity_hours_only_fmt
import avalonmediacard.client.generated.resources.stats_day_activity_mins_only_fmt
import avalonmediacard.client.generated.resources.stats_day_activity_progress_fmt
import avalonmediacard.client.generated.resources.stats_day_activity_titles_1
import avalonmediacard.client.generated.resources.stats_day_activity_titles_2_4
import avalonmediacard.client.generated.resources.stats_day_activity_titles_5_more
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Clock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Star
import org.ensodai.avalonmediacard.contract.model.DayActivityDto
import org.ensodai.avalonmediacard.contract.model.DayActivityItemDto
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.jetbrains.compose.resources.stringResource

private const val MINUTES_IN_HOUR = 60
private const val PLURAL_BASE = 10
private const val PLURAL_HUNDRED = 100
private const val TEEN_START = 11
private const val TEEN_END = 19
private const val FEW_END = 4

@Composable
internal fun DaySummaryCard(activity: DayActivityDto) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val timeFormatted = formatDayDuration(activity.totalMinutes.toInt())

    AvalonSurface(
        shape = shapes.control,
        color = colors.bgElevated,
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                AvalonText(
                    text = timeFormatted,
                    style = AvalonTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                AvalonText(
                    text = pluralizeTitles(activity.items.size),
                    style = AvalonTheme.typography.metadata,
                    color = colors.textSecondary
                )
            }
            activity.averageRating?.let { rating -> DaySummaryRatingBadge(rating) }
        }
    }
}

@Composable
private fun formatDayDuration(totalMinutes: Int): String {
    val hours = totalMinutes / MINUTES_IN_HOUR
    val minutes = totalMinutes % MINUTES_IN_HOUR
    return when {
        hours > 0 && minutes > 0 -> stringResource(Res.string.stats_day_activity_hours_mins_fmt, hours, minutes)
        hours > 0 -> stringResource(Res.string.stats_day_activity_hours_only_fmt, hours)
        else -> stringResource(Res.string.stats_day_activity_mins_only_fmt, minutes)
    }
}

@Composable
private fun DaySummaryRatingBadge(rating: Double) {
    val colors = AvalonTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AvalonIcon(
            imageVector = Lucide.Star,
            contentDescription = null,
            tint = colors.accentGold,
            modifier = Modifier.size(15.dp)
        )
        AvalonText(
            text = rating.toString(),
            style = AvalonTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = colors.accentGold
        )
    }
}

@Composable
internal fun DayActivityItemCard(
    item: DayActivityItemDto,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    AvalonSurface(
        onClick = onClick,
        role = AvalonInteractiveRole.Row,
        shape = shapes.control,
        color = colors.bgElevated,
        hoverColor = colors.bgElevatedHover,
        pressedColor = colors.bgElevatedPressed,
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DayItemPoster(posterUrl = item.posterUrl, title = item.title)
            Spacer(modifier = Modifier.width(14.dp))
            DayItemDetails(item = item)
        }
    }
}

@Composable
private fun DayItemPoster(posterUrl: String?, title: String) {
    val posterShape = remember { RoundedCornerShape(8.dp) }
    Box(
        modifier = Modifier
            .size(width = 52.dp, height = 78.dp)
            .clip(posterShape)
            .border(1.dp, AvalonTheme.colors.mediaHairline, posterShape)
    ) {
        ShimmerImage(
            model = posterUrl,
            contentDescription = title,
            shape = posterShape,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun RowScope.DayItemDetails(item: DayActivityItemDto) {
    val colors = AvalonTheme.colors
    Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        AvalonText(
            text = item.title,
            style = AvalonTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        DayItemEpisodeSubtitle(item = item)
        DayItemStatusRow(item = item)
    }
}

@Composable
private fun DayItemEpisodeSubtitle(item: DayActivityItemDto) {
    if (!item.isEpisode || item.seasonNumber == null || item.episodeNumber == null) return
    val epText = buildString {
        append("S${item.seasonNumber} · E${item.episodeNumber}")
        if (!item.episodeTitle.isNullOrBlank()) {
            append(" «${item.episodeTitle}»")
        }
    }
    AvalonText(
        text = epText,
        style = AvalonTheme.typography.metadata,
        color = AvalonTheme.colors.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun DayItemStatusRow(item: DayActivityItemDto) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (item.isCompleted) {
            DayItemCompletedBadge()
        } else {
            DayItemProgressBadge(item = item)
        }
        item.userRating?.let { rating ->
            Spacer(modifier = Modifier.weight(1f))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                AvalonIcon(
                    imageVector = Lucide.Star,
                    contentDescription = null,
                    tint = colors.accentGold,
                    modifier = Modifier.size(13.dp)
                )
                AvalonText(
                    text = rating.toString(),
                    style = AvalonTheme.typography.metadata.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = colors.accentGold
                )
            }
        }
    }
}

@Composable
private fun DayItemCompletedBadge() {
    val colors = AvalonTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AvalonIcon(
            imageVector = Lucide.Check,
            contentDescription = null,
            tint = colors.statusLive,
            modifier = Modifier.size(13.dp)
        )
        AvalonText(
            text = stringResource(Res.string.stats_day_activity_completed),
            style = AvalonTheme.typography.metadata,
            color = colors.textSecondary
        )
    }
}

@Composable
private fun DayItemProgressBadge(item: DayActivityItemDto) {
    val colors = AvalonTheme.colors
    val watchedStr = if (item.durationMinutes > 0) {
        stringResource(Res.string.stats_day_activity_progress_fmt, item.watchedMinutes, item.durationMinutes)
    } else {
        stringResource(Res.string.stats_day_activity_mins_only_fmt, item.watchedMinutes)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AvalonIcon(
            imageVector = Lucide.Clock,
            contentDescription = null,
            tint = colors.statusWarn,
            modifier = Modifier.size(13.dp)
        )
        AvalonText(
            text = watchedStr,
            style = AvalonTheme.typography.metadata.copy(fontFeatureSettings = "tnum"),
            color = colors.textSecondary
        )
    }
}

@Composable
private fun pluralizeTitles(count: Int): String {
    val rem10 = count % PLURAL_BASE
    val rem100 = count % PLURAL_HUNDRED
    val word = when {
        rem100 in TEEN_START..TEEN_END -> stringResource(Res.string.stats_day_activity_titles_5_more)
        rem10 == 1 -> stringResource(Res.string.stats_day_activity_titles_1)
        rem10 in 2..FEW_END -> stringResource(Res.string.stats_day_activity_titles_2_4)
        else -> stringResource(Res.string.stats_day_activity_titles_5_more)
    }
    return "$count $word"
}
