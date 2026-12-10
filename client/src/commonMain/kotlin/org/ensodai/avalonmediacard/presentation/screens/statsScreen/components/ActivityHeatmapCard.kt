package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.stats_day_activity_subtitle
import avalonmediacard.client.generated.resources.stats_heatmap_active_days
import avalonmediacard.client.generated.resources.stats_heatmap_current_streak
import avalonmediacard.client.generated.resources.stats_heatmap_days_suffix
import avalonmediacard.client.generated.resources.stats_heatmap_hours_suffix
import avalonmediacard.client.generated.resources.stats_heatmap_mode_ratings
import avalonmediacard.client.generated.resources.stats_heatmap_mode_volume
import avalonmediacard.client.generated.resources.stats_heatmap_peak_day
import avalonmediacard.client.generated.resources.stats_heatmap_title
import org.ensodai.avalonmediacard.contract.model.ActivityHeatmapDto
import org.ensodai.avalonmediacard.contract.model.HeatmapDayDto
import org.ensodai.avalonmediacard.designsystem.components.AvalonBentoCard
import org.ensodai.avalonmediacard.designsystem.components.AvalonSegmentedControl
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.navigation.LocalNavigation
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.formatHumanDateWithMonths
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.rememberLocalizedGenitiveMonthNames
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.LocalTvDrawerState
import org.jetbrains.compose.resources.stringResource

private const val MINUTES_PER_HOUR = 60.0
private const val DECIMAL_ROUND_SCALE = 10.0

internal enum class HeatmapLensMode {
    VOLUME,
    RATINGS
}

@Composable
fun ActivityHeatmapCard(
    heatmap: ActivityHeatmapDto,
    modifier: Modifier = Modifier
) {
    var lensMode by remember { mutableStateOf(HeatmapLensMode.VOLUME) }
    var hoveredDay by remember { mutableStateOf<HeatmapDayDto?>(null) }
    val dayFocusRequester = remember { FocusRequester() }
    var selectedDayDate by remember { mutableStateOf<String?>(null) }
    val tvDrawerState = LocalTvDrawerState.current
    val navigation = LocalNavigation.current

    val weeks = remember(heatmap.days) { buildHeatmapWeekModels(heatmap.days) }
    val monthNames = rememberLocalizedGenitiveMonthNames()
    val drawerSubtitle = stringResource(Res.string.stats_day_activity_subtitle)

    AvalonBentoCard(modifier = modifier.fillMaxWidth(), contentPadding = 24.dp) {
        HeatmapCardHeader(
            heatmap = heatmap,
            lensMode = lensMode,
            onLensChange = { lensMode = it }
        )
        Spacer(modifier = Modifier.height(18.dp))
        ActivityHeatmapMatrix(
            weeks = weeks,
            lensMode = lensMode,
            hoveredDay = hoveredDay,
            selectedDayDate = selectedDayDate,
            isDrawerOpen = tvDrawerState.isOpen,
            dayFocusRequester = dayFocusRequester,
            onHoverDay = { hoveredDay = it },
            onSelectDay = { date ->
                selectedDayDate = date
                val title = formatHumanDateWithMonths(date, monthNames)
                val screen = DayActivityDrawerScreen(date, navigation, title, drawerSubtitle, dayFocusRequester)
                tvDrawerState.open(screen, caller = dayFocusRequester)
            }
        )
        Spacer(modifier = Modifier.height(16.dp))
        ActivityHeatmapFooter(hoveredDay = hoveredDay, lensMode = lensMode)
    }
}

@Composable
private fun HeatmapCardHeader(
    heatmap: ActivityHeatmapDto,
    lensMode: HeatmapLensMode,
    onLensChange: (HeatmapLensMode) -> Unit
) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            AvalonText(
                text = stringResource(Res.string.stats_heatmap_title),
                style = AvalonTheme.typography.bentoTitle,
                color = colors.textSecondary
            )
            HeatmapSummaryKpis(heatmap = heatmap)
        }
        HeatmapLensSegmentedControl(lensMode = lensMode, onLensChange = onLensChange)
    }
}

@Composable
private fun HeatmapSummaryKpis(heatmap: ActivityHeatmapDto) {
    val colors = AvalonTheme.colors
    val peakHours = heatmap.peakDayMinutes / MINUTES_PER_HOUR
    val peakFormatted = ((peakHours * DECIMAL_ROUND_SCALE).toInt() / DECIMAL_ROUND_SCALE).toString()
    val daysSuffix = stringResource(Res.string.stats_heatmap_days_suffix)
    val hoursSuffix = stringResource(Res.string.stats_heatmap_hours_suffix)

    val activeDaysText =
        "${heatmap.totalActiveDays}\u202F$daysSuffix " +
            stringResource(Res.string.stats_heatmap_active_days).lowercase()
    val streakText =
        "${heatmap.currentStreakDays}\u202F$daysSuffix " +
            stringResource(Res.string.stats_heatmap_current_streak).lowercase()

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        AvalonText(
            text = activeDaysText,
            style = AvalonTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary
        )
        AvalonText(text = "·", style = AvalonTheme.typography.labelSmall, color = colors.textMuted)
        AvalonText(
            text = streakText,
            style = AvalonTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = if (heatmap.currentStreakDays > 0) colors.accentGold else colors.textPrimary
        )
        AvalonText(text = "·", style = AvalonTheme.typography.labelSmall, color = colors.textMuted)
        AvalonText(
            text = "$peakFormatted\u202F$hoursSuffix ${stringResource(Res.string.stats_heatmap_peak_day).lowercase()}",
            style = AvalonTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary
        )
    }
}

@Composable
private fun HeatmapLensSegmentedControl(
    lensMode: HeatmapLensMode,
    onLensChange: (HeatmapLensMode) -> Unit
) {
    val colors = AvalonTheme.colors
    AvalonSegmentedControl(
        items = listOf(HeatmapLensMode.VOLUME, HeatmapLensMode.RATINGS),
        selectedItem = lensMode,
        isCompact = true,
        onItemSelected = onLensChange,
        itemLabel = { mode ->
            val labelRes = when (mode) {
                HeatmapLensMode.VOLUME -> Res.string.stats_heatmap_mode_volume
                HeatmapLensMode.RATINGS -> Res.string.stats_heatmap_mode_ratings
            }
            BasicText(
                text = stringResource(labelRes),
                style = AvalonTheme.typography.labelSmall.copy(
                    color = if (mode == lensMode) colors.textPrimary else colors.textSecondary,
                    fontWeight = if (mode == lensMode) FontWeight.SemiBold else FontWeight.Medium
                )
            )
        }
    )
}
