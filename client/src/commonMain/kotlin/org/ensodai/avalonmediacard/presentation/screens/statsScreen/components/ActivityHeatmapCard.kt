package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import org.ensodai.avalonmediacard.designsystem.components.AvalonBentoCard
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSegmentedControl
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import avalonmediacard.client.generated.resources.*
import com.composables.icons.lucide.Calendar
import com.composables.icons.lucide.Flame
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Star
import org.ensodai.avalonmediacard.contract.model.ActivityHeatmapDto
import org.ensodai.avalonmediacard.contract.model.HeatmapDayDto
import org.ensodai.avalonmediacard.presentation.navigation.LocalNavigation
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.LocalTvDrawerState
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

private enum class HeatmapLensMode {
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

    val weeks = remember(heatmap.days) {
        heatmap.days.chunked(7)
    }

    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    AvalonBentoCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = 24.dp
    ) {
            // 1. Верхняя панель: Заголовок + компактные KPI слева, переключатель режимов справа
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Иконка + Название
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AvalonIcon(
                            imageVector = Lucide.Calendar,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        AvalonText(
                            text = stringResource(Res.string.stats_heatmap_title),
                            style = AvalonTheme.typography.sectionTitle,
                            color = colors.textPrimary
                        )
                    }

                    // Тонкий вертикальный разделитель
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(14.dp)
                            .background(colors.borderSubtle)
                    )

                    // Компактные KPI показатели года
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Активных дней
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AvalonText(
                                text = "${heatmap.totalActiveDays}",
                                style = AvalonTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                            AvalonText(
                                text = "${stringResource(Res.string.stats_heatmap_days_suffix)} ${stringResource(Res.string.stats_heatmap_active_days).lowercase()}",
                                style = AvalonTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }

                        // Текущая серия
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AvalonText(
                                text = "${heatmap.currentStreakDays}",
                                style = AvalonTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = if (heatmap.currentStreakDays > 0) colors.accentGold else colors.textPrimary
                            )
                            AvalonText(
                                text = "${stringResource(Res.string.stats_heatmap_days_suffix)} ${stringResource(Res.string.stats_heatmap_current_streak).lowercase()}",
                                style = AvalonTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                            if (heatmap.currentStreakDays > 0) {
                                AvalonIcon(
                                    imageVector = Lucide.Flame,
                                    contentDescription = null,
                                    tint = colors.accentGold,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }

                        // Пиковый день
                        val peakHours = heatmap.peakDayMinutes / 60.0
                        val peakFormatted = ((peakHours * 10).toInt() / 10.0).toString()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AvalonText(
                                text = "$peakFormatted ${stringResource(Res.string.stats_heatmap_hours_suffix)}",
                                style = AvalonTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                            AvalonText(
                                text = stringResource(Res.string.stats_heatmap_peak_day).lowercase(),
                                style = AvalonTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }

                // Переключатель линз: канонический концентрический AvalonSegmentedControl
                AvalonSegmentedControl(
                    items = listOf(HeatmapLensMode.VOLUME, HeatmapLensMode.RATINGS),
                    selectedItem = lensMode,
                    isCompact = true,
                    onItemSelected = { lensMode = it },
                    itemLabel = { mode ->
                        BasicText(
                            text = when (mode) {
                                HeatmapLensMode.VOLUME -> stringResource(Res.string.stats_heatmap_mode_volume)
                                HeatmapLensMode.RATINGS -> stringResource(Res.string.stats_heatmap_mode_ratings)
                            },
                            style = AvalonTheme.typography.labelSmall.copy(
                                color = if (mode == lensMode) AvalonTheme.colors.textPrimary else AvalonTheme.colors.textSecondary,
                                fontWeight = if (mode == lensMode) FontWeight.SemiBold else FontWeight.Medium
                            )
                        )
                    }
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 2. Адаптивная матрица 52 недели x 7 дней с временной осью месяцев (растянута на всю ширину)
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val weekdayColWidth = 24.dp
                val spacingAfterWeekdays = 8.dp
                val cellSpacing = 3.dp
                val availableForGrid = maxWidth - weekdayColWidth - spacingAfterWeekdays
                val weeksCount = weeks.size.coerceAtLeast(1)
                val cellSize = ((availableForGrid - cellSpacing * (weeksCount - 1)) / weeksCount).coerceAtLeast(11.dp)

                val scrollState = rememberScrollState()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(scrollState),
                    verticalAlignment = Alignment.Top
                ) {
                    // Подписи дней недели слева: выровнены ровно по строкам матрицы
                    Column(
                        modifier = Modifier
                            .width(weekdayColWidth)
                            .padding(top = 18.dp), // Отступ под строку месяцев
                        verticalArrangement = Arrangement.spacedBy(cellSpacing)
                    ) {
                        val dayLabels = listOf(
                            stringResource(Res.string.stats_weekday_mon),
                            "",
                            stringResource(Res.string.stats_weekday_wed),
                            "",
                            stringResource(Res.string.stats_weekday_fri),
                            "",
                            ""
                        )
                        dayLabels.forEach { label ->
                            Box(
                                modifier = Modifier
                                    .size(width = weekdayColWidth, height = cellSize),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                if (label.isNotEmpty()) {
                                    AvalonText(
                                        text = label,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.textSecondary,
                                        textAlign = TextAlign.End
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(spacingAfterWeekdays))

                    // Колонки недель с названиями месяцев сверху
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(cellSpacing),
                        verticalAlignment = Alignment.Top
                    ) {
                        var lastMonthShown = -1
                        weeks.forEachIndexed { weekIndex, week ->
                            val firstDay = week.firstOrNull()
                            val monthNum = firstDay?.date?.substring(5, 7)?.toIntOrNull() ?: 1
                            val isNewMonth = monthNum != lastMonthShown && (weekIndex == 0 || weekIndex - (lastMonthShown * 4) != 0)
                            val showMonthHeader = if (isNewMonth) {
                                lastMonthShown = monthNum
                                true
                            } else {
                                false
                            }

                            Column(horizontalAlignment = Alignment.Start) {
                                // Метка месяца над колонкой
                                Box(
                                    modifier = Modifier
                                        .height(18.dp)
                                        .width(cellSize),
                                    contentAlignment = Alignment.BottomStart
                                ) {
                                    if (showMonthHeader) {
                                        AvalonText(
                                            text = getMonthLabel(monthNum),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(2.dp))

                                // 7 ячеек дней в колонке (Пн..Вс)
                                Column(verticalArrangement = Arrangement.spacedBy(cellSpacing)) {
                                    week.forEach { day ->
                                        val hasActivity = day.minutes > 0 || day.count > 0
                                        val isHovered = hoveredDay?.date == day.date
                                        val isDrawerOpenForDay = tvDrawerState.isOpen && selectedDayDate == day.date
                                        val isHighlighted = (isHovered || isDrawerOpenForDay) && hasActivity

                                        // В режиме VOLUME активный день подсвечивается теплым золотом (accentGold) для мгновенного контраста.
                                        // В режиме RATINGS базовые дни уже золотые, поэтому активный день загорается чистым фарфоровым белым (chartBarPeak).
                                        val targetColor = when {
                                            isHighlighted -> {
                                                if (lensMode == HeatmapLensMode.VOLUME) colors.accentGold else colors.chartBarPeak
                                            }
                                            else -> getHeatmapCellColor(day, lensMode, colors)
                                        }

                                        val animatedCellBg by animateColorAsState(targetColor)
                                        val animatedScale by animateFloatAsState(if (isHighlighted) 1.28f else 1.0f)

                                        Box(
                                            modifier = Modifier
                                                .size(cellSize)
                                                .zIndex(if (isHighlighted) 2f else 0f)
                                                .graphicsLayer {
                                                    scaleX = animatedScale
                                                    scaleY = animatedScale
                                                }
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(animatedCellBg)
                                                .pointerHoverIcon(if (hasActivity) PointerIcon.Hand else PointerIcon.Default)
                                                .pointerInput(day.date, hasActivity) {
                                                    awaitPointerEventScope {
                                                        while (true) {
                                                            val event = awaitPointerEvent()
                                                            when (event.type) {
                                                                PointerEventType.Enter, PointerEventType.Move -> {
                                                                    hoveredDay = day
                                                                }
                                                                PointerEventType.Exit -> {
                                                                    if (hoveredDay?.date == day.date) hoveredDay = null
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                .then(
                                                    if (hasActivity) {
                                                        val isTarget = selectedDayDate == day.date
                                                        Modifier
                                                            .then(if (isTarget) Modifier.focusRequester(dayFocusRequester) else Modifier)
                                                            .clickable {
                                                                selectedDayDate = day.date
                                                                tvDrawerState.open(
                                                                    DayActivityDrawerScreen(
                                                                        date = day.date,
                                                                        navigation = navigation,
                                                                        callerFocusRequester = dayFocusRequester
                                                                    ),
                                                                    caller = dayFocusRequester
                                                                )
                                                            }
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 4. Стабильный нижний футер: динамическая инфо-строка слева + фиксированная легенда справа
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Динамическая инфо-строка дня при наведении (без рывков интерфейса)
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(end = 16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    val curHovered = hoveredDay
                    if (curHovered != null && (curHovered.minutes > 0 || curHovered.count > 0)) {
                        val hours = curHovered.minutes / 60
                        val mins = curHovered.minutes % 60
                        val timeStr = if (hours > 0) {
                            if (mins > 0) stringResource(Res.string.stats_day_activity_hours_mins_fmt, hours, mins)
                            else stringResource(Res.string.stats_day_activity_hours_only_fmt, hours)
                        } else {
                            stringResource(Res.string.stats_day_activity_mins_only_fmt, mins)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AvalonText(
                                text = formatHumanDate(curHovered.date),
                                style = AvalonTheme.typography.metadata.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                                maxLines = 1
                            )
                            AvalonText(
                                text = "·",
                                style = AvalonTheme.typography.metadata,
                                color = colors.textMuted
                            )
                            AvalonText(
                                text = timeStr,
                                style = AvalonTheme.typography.metadata.copy(fontFeatureSettings = "tnum"),
                                color = colors.textPrimary,
                                maxLines = 1
                            )
                            if (curHovered.count > 0) {
                                AvalonText(
                                    text = "(${pluralizeTitles(curHovered.count)})",
                                    style = AvalonTheme.typography.metadata,
                                    color = colors.textSecondary,
                                    maxLines = 1
                                )
                            }
                            if (curHovered.avgRating != null) {
                                AvalonText(
                                    text = "·",
                                    style = AvalonTheme.typography.metadata,
                                    color = colors.textMuted
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    AvalonIcon(
                                        imageVector = Lucide.Star,
                                        contentDescription = null,
                                        tint = colors.accentGold,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    AvalonText(
                                        text = curHovered.avgRating.toString(),
                                        style = AvalonTheme.typography.metadata.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        color = colors.accentGold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    } else if (curHovered != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AvalonText(
                                text = formatHumanDate(curHovered.date),
                                style = AvalonTheme.typography.metadata.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                                maxLines = 1
                            )
                            AvalonText(
                                text = "·",
                                style = AvalonTheme.typography.metadata,
                                color = colors.textMuted
                            )
                            AvalonText(
                                text = stringResource(Res.string.stats_heatmap_no_activity),
                                style = AvalonTheme.typography.metadata,
                                color = colors.textSecondary,
                                maxLines = 1
                            )
                        }
                    } else {
                        AvalonText(
                            text = stringResource(Res.string.stats_heatmap_hint),
                            style = AvalonTheme.typography.metadata,
                            color = colors.textSecondary,
                            maxLines = 1
                        )
                    }
                }

                // Фиксированная легенда Тафти (Меньше ... Больше)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AvalonText(
                        text = stringResource(Res.string.stats_heatmap_legend_less),
                        style = AvalonTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        fontSize = 10.sp
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    val legendColors = if (lensMode == HeatmapLensMode.VOLUME) {
                        listOf(
                            colors.chartTrack,
                            Color(0xFF383840),
                            colors.chartBarDefault,
                            Color(0xFFA1A1AA),
                            colors.chartBarPeak
                        )
                    } else {
                        listOf(
                            colors.chartTrack,
                            Color(0xFF383840),
                            colors.chartBarDefault,
                            Color(0xFFA1A1AA),
                            colors.accentGold
                        )
                    }
                    legendColors.forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(c)
                        )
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
        }
    }

@Composable
private fun getMonthLabel(month: Int): String = when (month) {
    1 -> stringResource(Res.string.stats_month_1)
    2 -> stringResource(Res.string.stats_month_2)
    3 -> stringResource(Res.string.stats_month_3)
    4 -> stringResource(Res.string.stats_month_4)
    5 -> stringResource(Res.string.stats_month_5)
    6 -> stringResource(Res.string.stats_month_6)
    7 -> stringResource(Res.string.stats_month_7)
    8 -> stringResource(Res.string.stats_month_8)
    9 -> stringResource(Res.string.stats_month_9)
    10 -> stringResource(Res.string.stats_month_10)
    11 -> stringResource(Res.string.stats_month_11)
    else -> stringResource(Res.string.stats_month_12)
}

private fun getHeatmapCellColor(
    day: HeatmapDayDto,
    mode: HeatmapLensMode,
    colors: org.ensodai.avalonmediacard.designsystem.theme.AvalonColors
): Color {
    if (day.minutes <= 0 && day.count <= 0) {
        return colors.chartTrack
    }

    return if (mode == HeatmapLensMode.VOLUME) {
        when {
            day.minutes <= 45 -> Color(0xFF383840)
            day.minutes <= 120 -> colors.chartBarDefault
            day.minutes <= 210 -> Color(0xFFA1A1AA)
            else -> colors.chartBarPeak
        }
    } else {
        val rating = day.avgRating
        when {
            rating == null -> Color(0xFF383840)
            rating < 6.0 -> Color(0xFF383840)
            rating < 7.5 -> colors.chartBarDefault
            rating < 8.5 -> Color(0xFFA1A1AA)
            else -> colors.accentGold
        }
    }
}

@Composable
private fun pluralizeTitles(count: Int): String {
    val rem10 = count % 10
    val rem100 = count % 100
    val word = when {
        rem100 in 11..19 -> stringResource(Res.string.stats_day_activity_titles_5_more)
        rem10 == 1 -> stringResource(Res.string.stats_day_activity_titles_1)
        rem10 in 2..4 -> stringResource(Res.string.stats_day_activity_titles_2_4)
        else -> stringResource(Res.string.stats_day_activity_titles_5_more)
    }
    return "$count $word"
}
