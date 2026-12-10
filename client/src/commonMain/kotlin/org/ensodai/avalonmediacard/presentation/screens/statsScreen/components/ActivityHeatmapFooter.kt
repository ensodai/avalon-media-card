package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.stats_day_activity_hours_mins_fmt
import avalonmediacard.client.generated.resources.stats_day_activity_hours_only_fmt
import avalonmediacard.client.generated.resources.stats_day_activity_mins_only_fmt
import avalonmediacard.client.generated.resources.stats_day_activity_titles_1
import avalonmediacard.client.generated.resources.stats_day_activity_titles_2_4
import avalonmediacard.client.generated.resources.stats_day_activity_titles_5_more
import avalonmediacard.client.generated.resources.stats_heatmap_hint
import avalonmediacard.client.generated.resources.stats_heatmap_legend_less
import avalonmediacard.client.generated.resources.stats_heatmap_legend_more
import avalonmediacard.client.generated.resources.stats_heatmap_no_activity
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Star
import org.ensodai.avalonmediacard.contract.model.HeatmapDayDto
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.formatHumanDate
import org.jetbrains.compose.resources.stringResource

private const val MINUTES_PER_HOUR_INT = 60
private const val PLURAL_BASE_TEN = 10
private const val PLURAL_BASE_HUNDRED = 100
private const val PLURAL_TEEN_START = 11
private const val PLURAL_TEEN_END = 19
private const val PLURAL_FEW_START = 2
private const val PLURAL_FEW_END = 4

@Composable
internal fun ActivityHeatmapFooter(
    hoveredDay: HeatmapDayDto?,
    lensMode: HeatmapLensMode
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(24.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.weight(1f, fill = false).padding(end = 16.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            HeatmapHoveredDaySummary(hoveredDay = hoveredDay)
        }
        HeatmapLegend(lensMode = lensMode)
    }
}

@Composable
private fun HeatmapHoveredDaySummary(hoveredDay: HeatmapDayDto?) {
    val colors = AvalonTheme.colors
    when {
        hoveredDay != null && (hoveredDay.minutes > 0 || hoveredDay.count > 0) -> {
            HeatmapActiveDaySummary(day = hoveredDay)
        }
        hoveredDay != null -> {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AvalonText(
                    text = formatHumanDate(hoveredDay.date),
                    style = AvalonTheme.typography.metadata.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1
                )
                AvalonText(text = "·", style = AvalonTheme.typography.metadata, color = colors.textMuted)
                AvalonText(
                    text = stringResource(Res.string.stats_heatmap_no_activity),
                    style = AvalonTheme.typography.metadata,
                    color = colors.textSecondary,
                    maxLines = 1
                )
            }
        }
        else -> AvalonText(
            text = stringResource(Res.string.stats_heatmap_hint),
            style = AvalonTheme.typography.metadata,
            color = colors.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun HeatmapActiveDaySummary(day: HeatmapDayDto) {
    val colors = AvalonTheme.colors
    val timeStr = formatHeatmapDayDuration(day.minutes.toInt())
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        AvalonText(
            text = formatHumanDate(day.date),
            style = AvalonTheme.typography.metadata.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            maxLines = 1
        )
        AvalonText(text = "·", style = AvalonTheme.typography.metadata, color = colors.textMuted)
        AvalonText(
            text = timeStr,
            style = AvalonTheme.typography.metadata.copy(fontFeatureSettings = "tnum"),
            color = colors.textPrimary,
            maxLines = 1
        )
        if (day.count > 0) {
            AvalonText(
                text = "(${pluralizeTitles(day.count)})",
                style = AvalonTheme.typography.metadata,
                color = colors.textSecondary,
                maxLines = 1
            )
        }
        day.avgRating?.let { rating ->
            HeatmapDayRatingChip(rating = rating)
        }
    }
}

@Composable
private fun HeatmapDayRatingChip(rating: Double) {
    val colors = AvalonTheme.colors
    AvalonText(text = "·", style = AvalonTheme.typography.metadata, color = colors.textMuted)
    Row(verticalAlignment = Alignment.CenterVertically) {
        AvalonIcon(Lucide.Star, contentDescription = null, tint = colors.accentGold, modifier = Modifier.size(11.dp))
        Spacer(Modifier.width(3.dp))
        AvalonText(
            text = "$rating",
            style = AvalonTheme.typography.metadata.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = colors.accentGold,
            maxLines = 1
        )
    }
}

@Composable
private fun formatHeatmapDayDuration(minutes: Int): String {
    val hours = minutes / MINUTES_PER_HOUR_INT
    val mins = minutes % MINUTES_PER_HOUR_INT
    return when {
        hours > 0 && mins > 0 -> stringResource(Res.string.stats_day_activity_hours_mins_fmt, hours, mins)
        hours > 0 -> stringResource(Res.string.stats_day_activity_hours_only_fmt, hours)
        else -> stringResource(Res.string.stats_day_activity_mins_only_fmt, mins)
    }
}

@Composable
private fun HeatmapLegend(lensMode: HeatmapLensMode) {
    val colors = AvalonTheme.colors
    val peakColor = if (lensMode == HeatmapLensMode.VOLUME) colors.chartBarPeak else colors.accentGold
    val legendColors = listOf(
        colors.chartTrack,
        HEATMAP_TIER_1_COLOR,
        colors.chartBarDefault,
        HEATMAP_TIER_3_COLOR,
        peakColor
    )

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        AvalonText(
            text = stringResource(Res.string.stats_heatmap_legend_less),
            style = AvalonTheme.typography.labelSmall,
            color = colors.textSecondary,
            fontSize = 10.sp
        )
        Spacer(modifier = Modifier.width(2.dp))
        legendColors.forEach { swatchColor ->
            Box(modifier = Modifier.size(9.dp).clip(RoundedCornerShape(2.dp)).background(swatchColor))
        }
        Spacer(modifier = Modifier.width(2.dp))
        AvalonText(
            text = stringResource(Res.string.stats_heatmap_legend_more),
            style = AvalonTheme.typography.labelSmall,
            color = colors.textSecondary,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun pluralizeTitles(count: Int): String {
    val rem10 = count % PLURAL_BASE_TEN
    val rem100 = count % PLURAL_BASE_HUNDRED
    val wordRes = when {
        rem100 in PLURAL_TEEN_START..PLURAL_TEEN_END -> Res.string.stats_day_activity_titles_5_more
        rem10 == 1 -> Res.string.stats_day_activity_titles_1
        rem10 in PLURAL_FEW_START..PLURAL_FEW_END -> Res.string.stats_day_activity_titles_2_4
        else -> Res.string.stats_day_activity_titles_5_more
    }
    return "$count ${stringResource(wordRes)}"
}
