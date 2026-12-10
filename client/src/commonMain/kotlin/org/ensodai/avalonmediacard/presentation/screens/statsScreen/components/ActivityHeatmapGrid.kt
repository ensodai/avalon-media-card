package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.stats_month_1
import avalonmediacard.client.generated.resources.stats_month_10
import avalonmediacard.client.generated.resources.stats_month_11
import avalonmediacard.client.generated.resources.stats_month_12
import avalonmediacard.client.generated.resources.stats_month_2
import avalonmediacard.client.generated.resources.stats_month_3
import avalonmediacard.client.generated.resources.stats_month_4
import avalonmediacard.client.generated.resources.stats_month_5
import avalonmediacard.client.generated.resources.stats_month_6
import avalonmediacard.client.generated.resources.stats_month_7
import avalonmediacard.client.generated.resources.stats_month_8
import avalonmediacard.client.generated.resources.stats_month_9
import avalonmediacard.client.generated.resources.stats_weekday_fri
import avalonmediacard.client.generated.resources.stats_weekday_mon
import avalonmediacard.client.generated.resources.stats_weekday_wed
import org.ensodai.avalonmediacard.contract.model.HeatmapDayDto
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonColors
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val DAYS_PER_WEEK = 7
private const val MIN_WEEKS_BETWEEN_LABELS = 3
private const val INITIAL_WEEK_OFFSET = -10
private const val DATE_MONTH_START_INDEX = 5
private const val DATE_MONTH_END_INDEX = 7
private const val ACTIVE_CELL_SCALE = 1.28f
private const val ACTIVE_Z_INDEX = 2f
private const val VOLUME_TIER_1_MAX_MINUTES = 45
private const val VOLUME_TIER_2_MAX_MINUTES = 120
private const val VOLUME_TIER_3_MAX_MINUTES = 210
private const val RATING_TIER_1_MIN = 6.0
private const val RATING_TIER_2_MIN = 7.5
private const val RATING_TIER_3_MIN = 8.5

internal data class HeatmapWeekColumnModel(
    val weekIndex: Int,
    val headerMonthNumber: Int?,
    val days: List<HeatmapDayDto>
)

internal fun buildHeatmapWeekModels(days: List<HeatmapDayDto>): List<HeatmapWeekColumnModel> {
    var lastMonthShown = -1
    var lastMonthWeekIndex = INITIAL_WEEK_OFFSET
    return days.chunked(DAYS_PER_WEEK).mapIndexed { weekIndex, weekDays ->
        val firstDay = weekDays.firstOrNull()
        val monthNum = firstDay?.date?.substring(DATE_MONTH_START_INDEX, DATE_MONTH_END_INDEX)?.toIntOrNull() ?: 1
        val showHeader = monthNum != lastMonthShown && (weekIndex - lastMonthWeekIndex >= MIN_WEEKS_BETWEEN_LABELS)
        if (showHeader) {
            lastMonthShown = monthNum
            lastMonthWeekIndex = weekIndex
        }
        HeatmapWeekColumnModel(
            weekIndex = weekIndex,
            headerMonthNumber = if (showHeader) monthNum else null,
            days = weekDays
        )
    }
}

@Composable
internal fun ActivityHeatmapMatrix(
    weeks: List<HeatmapWeekColumnModel>,
    lensMode: HeatmapLensMode,
    hoveredDay: HeatmapDayDto?,
    selectedDayDate: String?,
    isDrawerOpen: Boolean,
    dayFocusRequester: FocusRequester,
    onHoverDay: (HeatmapDayDto?) -> Unit,
    onSelectDay: (String) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val weekdayColWidth = 24.dp
        val spacingAfterWeekdays = 8.dp
        val cellSpacing = 3.dp
        val availableForGrid = maxWidth - weekdayColWidth - spacingAfterWeekdays
        val weeksCount = weeks.size.coerceAtLeast(1)
        val cellSize = ((availableForGrid - cellSpacing * (weeksCount - 1)) / weeksCount).coerceAtLeast(11.dp)

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.Top
        ) {
            WeekdayLabelsColumn(weekdayColWidth = weekdayColWidth, cellSize = cellSize, cellSpacing = cellSpacing)
            Spacer(modifier = Modifier.width(spacingAfterWeekdays))
            Row(horizontalArrangement = Arrangement.spacedBy(cellSpacing), verticalAlignment = Alignment.Top) {
                weeks.forEach { week ->
                    HeatmapWeekColumn(
                        week = week,
                        cellSize = cellSize,
                        cellSpacing = cellSpacing,
                        lensMode = lensMode,
                        hoveredDay = hoveredDay,
                        selectedDayDate = selectedDayDate,
                        isDrawerOpen = isDrawerOpen,
                        dayFocusRequester = dayFocusRequester,
                        onHoverDay = onHoverDay,
                        onSelectDay = onSelectDay
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekdayLabelsColumn(
    weekdayColWidth: Dp,
    cellSize: Dp,
    cellSpacing: Dp
) {
    val colors = AvalonTheme.colors
    val dayLabels = listOf(
        stringResource(Res.string.stats_weekday_mon),
        "",
        stringResource(Res.string.stats_weekday_wed),
        "",
        stringResource(Res.string.stats_weekday_fri),
        "",
        ""
    )
    Column(
        modifier = Modifier.width(weekdayColWidth).padding(top = 18.dp),
        verticalArrangement = Arrangement.spacedBy(cellSpacing)
    ) {
        dayLabels.forEach { label ->
            Box(
                modifier = Modifier.size(width = weekdayColWidth, height = cellSize),
                contentAlignment = Alignment.CenterEnd
            ) {
                if (label.isNotEmpty()) {
                    AvalonText(
                        text = label,
                        style = AvalonTheme.typography.microCaption,
                        color = colors.textSecondary,
                        textAlign = TextAlign.End
                    )
                }
            }
        }
    }
}

@Composable
private fun HeatmapWeekColumn(
    week: HeatmapWeekColumnModel,
    cellSize: Dp,
    cellSpacing: Dp,
    lensMode: HeatmapLensMode,
    hoveredDay: HeatmapDayDto?,
    selectedDayDate: String?,
    isDrawerOpen: Boolean,
    dayFocusRequester: FocusRequester,
    onHoverDay: (HeatmapDayDto?) -> Unit,
    onSelectDay: (String) -> Unit
) {
    val colors = AvalonTheme.colors
    Column(horizontalAlignment = Alignment.Start) {
        Box(modifier = Modifier.height(18.dp).width(cellSize), contentAlignment = Alignment.BottomStart) {
            week.headerMonthNumber?.let { month ->
                AvalonText(
                    text = stringResource(resolveMonthLabelRes(month)),
                    style = AvalonTheme.typography.microCaption,
                    fontWeight = FontWeight.Medium,
                    color = colors.textSecondary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Column(verticalArrangement = Arrangement.spacedBy(cellSpacing)) {
            week.days.forEach { day ->
                HeatmapDayCell(
                    day = day,
                    cellSize = cellSize,
                    lensMode = lensMode,
                    isHovered = hoveredDay?.date == day.date,
                    isDrawerOpenForDay = isDrawerOpen && selectedDayDate == day.date,
                    isSelectedFocusTarget = selectedDayDate == day.date,
                    dayFocusRequester = dayFocusRequester,
                    onHoverEnter = { onHoverDay(day) },
                    onHoverExit = { if (hoveredDay?.date == day.date) onHoverDay(null) },
                    onSelect = { onSelectDay(day.date) }
                )
            }
        }
    }
}

@Composable
private fun HeatmapDayCell(
    day: HeatmapDayDto,
    cellSize: Dp,
    lensMode: HeatmapLensMode,
    isHovered: Boolean,
    isDrawerOpenForDay: Boolean,
    isSelectedFocusTarget: Boolean,
    dayFocusRequester: FocusRequester,
    onHoverEnter: () -> Unit,
    onHoverExit: () -> Unit,
    onSelect: () -> Unit
) {
    val colors = AvalonTheme.colors
    val hasActivity = day.minutes > 0 || day.count > 0
    val isHighlighted = hasActivity && (isHovered || isDrawerOpenForDay)
    val targetColor = resolveHighlightedCellColor(day, lensMode, isHighlighted, colors)
    val animatedCellBg by animateColorAsState(targetColor)
    val animatedScale by animateFloatAsState(if (isHighlighted) ACTIVE_CELL_SCALE else 1f)

    val cellShape = AvalonTheme.shapes.micro

    Box(
        modifier = Modifier
            .size(cellSize)
            .zIndex(if (isHighlighted) ACTIVE_Z_INDEX else 0f)
            .graphicsLayer { scaleX = animatedScale; scaleY = animatedScale }
            .clip(cellShape)
            .background(animatedCellBg)
            .heatmapCellInteraction(
                date = day.date,
                hasActivity = hasActivity,
                cellShape = cellShape,
                isSelectedFocusTarget = isSelectedFocusTarget,
                dayFocusRequester = dayFocusRequester,
                onHoverEnter = onHoverEnter,
                onHoverExit = onHoverExit,
                onSelect = onSelect
            )
    )
}

private fun Modifier.heatmapCellInteraction(
    date: String,
    hasActivity: Boolean,
    cellShape: Shape,
    isSelectedFocusTarget: Boolean,
    dayFocusRequester: FocusRequester,
    onHoverEnter: () -> Unit,
    onHoverExit: () -> Unit,
    onSelect: () -> Unit
): Modifier {
    val hoverModifier = this
        .pointerHoverIcon(if (hasActivity) PointerIcon.Hand else PointerIcon.Default)
        .pointerInput(date, hasActivity) {
            awaitPointerEventScope {
                while (true) {
                    when (awaitPointerEvent().type) {
                        PointerEventType.Enter, PointerEventType.Move -> onHoverEnter()
                        PointerEventType.Exit -> onHoverExit()
                    }
                }
            }
        }
    if (!hasActivity) return hoverModifier
    val focusMod = if (isSelectedFocusTarget) Modifier.focusRequester(dayFocusRequester) else Modifier
    return hoverModifier.then(focusMod).avalonInteractive(shape = cellShape, onClick = onSelect)
}

private fun resolveHighlightedCellColor(
    day: HeatmapDayDto,
    lensMode: HeatmapLensMode,
    isHighlighted: Boolean,
    colors: AvalonColors
): Color {
    if (!isHighlighted) return getHeatmapCellColor(day, lensMode, colors)
    return if (lensMode == HeatmapLensMode.VOLUME) colors.accentGold else colors.chartBarPeak
}

internal fun getHeatmapCellColor(
    day: HeatmapDayDto,
    mode: HeatmapLensMode,
    colors: AvalonColors
): Color {
    if (day.minutes <= 0 && day.count <= 0) return colors.chartTrack
    return when (mode) {
        HeatmapLensMode.VOLUME -> resolveVolumeCellColor(day.minutes, colors)
        HeatmapLensMode.RATINGS -> resolveRatingsCellColor(day.avgRating, colors)
    }
}

private fun resolveVolumeCellColor(minutes: Long, colors: AvalonColors): Color = when {
    minutes <= VOLUME_TIER_1_MAX_MINUTES -> heatmapTier1Color(colors)
    minutes <= VOLUME_TIER_2_MAX_MINUTES -> colors.chartBarDefault
    minutes <= VOLUME_TIER_3_MAX_MINUTES -> heatmapTier3Color(colors)
    else -> colors.chartBarPeak
}

private fun resolveRatingsCellColor(rating: Double?, colors: AvalonColors): Color = when {
    rating == null || rating < RATING_TIER_1_MIN -> heatmapTier1Color(colors)
    rating < RATING_TIER_2_MIN -> colors.chartBarDefault
    rating < RATING_TIER_3_MIN -> heatmapTier3Color(colors)
    else -> colors.accentGold
}

private fun resolveMonthLabelRes(month: Int): StringResource =
    MONTH_RESOURCES.getOrElse(month - 1) { MONTH_RESOURCES.last() }

private val MONTH_RESOURCES: List<StringResource> = listOf(
    Res.string.stats_month_1,
    Res.string.stats_month_2,
    Res.string.stats_month_3,
    Res.string.stats_month_4,
    Res.string.stats_month_5,
    Res.string.stats_month_6,
    Res.string.stats_month_7,
    Res.string.stats_month_8,
    Res.string.stats_month_9,
    Res.string.stats_month_10,
    Res.string.stats_month_11,
    Res.string.stats_month_12
)
