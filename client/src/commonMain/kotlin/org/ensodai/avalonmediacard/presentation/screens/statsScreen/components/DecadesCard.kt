package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.stats_decade_00s
import avalonmediacard.client.generated.resources.stats_decade_10s
import avalonmediacard.client.generated.resources.stats_decade_20s
import avalonmediacard.client.generated.resources.stats_decade_70s
import avalonmediacard.client.generated.resources.stats_decade_80s
import avalonmediacard.client.generated.resources.stats_decade_90s
import avalonmediacard.client.generated.resources.stats_decade_before_70
import avalonmediacard.client.generated.resources.stats_decades_empty
import avalonmediacard.client.generated.resources.stats_decades_list_title_fmt
import avalonmediacard.client.generated.resources.stats_decades_title
import org.ensodai.avalonmediacard.contract.model.DecadeStatDto
import org.ensodai.avalonmediacard.contract.model.UserMediaFilter
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.designsystem.components.AvalonBentoCard
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.navigation.LocalNavigation
import org.jetbrains.compose.resources.stringResource

private const val MIN_CARD_HEIGHT_DP = 260
private const val CHART_ROW_HEIGHT_DP = 136
private const val MAX_BAR_HEIGHT_DP = 80
private const val HOVER_BAR_BOOST_DP = 4
private const val MIN_BAR_FRACTION = 0.04f
private const val HOVERED_BAR_WIDTH_FRACTION = 0.65f
private const val DEFAULT_BAR_WIDTH_FRACTION = 0.55f
private const val DIMMED_PEAK_ALPHA = 0.4f
private const val DIMMED_DEFAULT_ALPHA = 0.35f
private const val DECADE_1970 = 1970
private const val DECADE_1980 = 1980
private const val DECADE_1990 = 1990
private const val DECADE_2000 = 2000
private const val DECADE_2010 = 2010

private data class DecadeItemVisualState(
    val decade: DecadeStatDto,
    val fraction: Float,
    val isPeak: Boolean,
    val hasItems: Boolean,
    val isHovered: Boolean,
    val isAnyHovered: Boolean
)

private data class DecadeColors(
    val bar: Color,
    val topCount: Color,
    val bottomText: Color
)

@Composable
fun DecadesCard(
    decades: List<DecadeStatDto>,
    modifier: Modifier = Modifier
) {
    val maxCount = decades.maxOfOrNull { it.watchedCount }?.coerceAtLeast(1) ?: 1
    var hoveredDecadeYear by remember { mutableStateOf<Int?>(null) }

    AvalonBentoCard(
        title = stringResource(Res.string.stats_decades_title),
        modifier = modifier.defaultMinSize(minHeight = MIN_CARD_HEIGHT_DP.dp),
        contentPadding = 24.dp
    ) {
        if (decades.isEmpty() || decades.all { it.watchedCount == 0 }) {
            AvalonText(
                text = stringResource(Res.string.stats_decades_empty),
                style = AvalonTheme.typography.bodyMedium,
                color = AvalonTheme.colors.textSecondary
            )
        } else {
            DecadesChartRow(
                decades = decades,
                maxCount = maxCount,
                hoveredDecadeYear = hoveredDecadeYear,
                onHoverChange = { hoveredDecadeYear = it }
            )
        }
    }
}

@Composable
private fun DecadesChartRow(
    decades: List<DecadeStatDto>,
    maxCount: Int,
    hoveredDecadeYear: Int?,
    onHoverChange: (Int?) -> Unit
) {
    val navigation = LocalNavigation.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(CHART_ROW_HEIGHT_DP.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        for (decade in decades) {
            val hasItems = decade.watchedCount > 0
            val state = DecadeItemVisualState(
                decade = decade,
                fraction = (decade.watchedCount.toFloat() / maxCount).coerceIn(MIN_BAR_FRACTION, 1f),
                isPeak = decade.watchedCount == maxCount && hasItems,
                hasItems = hasItems,
                isHovered = hoveredDecadeYear == decade.startYear && hasItems,
                isAnyHovered = hoveredDecadeYear != null
            )
            val label = resolveDecadeLabel(decade.startYear)
            val screenTitle = stringResource(Res.string.stats_decades_list_title_fmt, label)
            DecadeBarItem(
                state = state,
                label = label,
                hoveredDecadeYear = hoveredDecadeYear,
                onHoverChange = onHoverChange,
                onClick = {
                    val filter = UserMediaFilter.ByDecade(decade.startYear.toString())
                    navigation.navigateTo(Screen.UserMediaList(filter = filter, title = screenTitle))
                }
            )
        }
    }
}

@Composable
private fun RowScope.DecadeBarItem(
    state: DecadeItemVisualState,
    label: String,
    hoveredDecadeYear: Int?,
    onHoverChange: (Int?) -> Unit,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val decadeColors = rememberDecadeColors(state)
    val animatedBarHeight by animateDpAsState(
        (MAX_BAR_HEIGHT_DP * state.fraction).dp + if (state.isHovered) HOVER_BAR_BOOST_DP.dp else 0.dp
    )

    AvalonSurface(
        onClick = { if (state.hasItems) onClick() },
        enabled = state.hasItems,
        shape = AvalonTheme.shapes.control,
        color = Color.Transparent,
        hoverColor = colors.bgElevated,
        pressedColor = colors.bgElevatedHover,
        border = null,
        modifier = Modifier
            .weight(1f)
            .pointerHoverIcon(if (state.hasItems) PointerIcon.Hand else PointerIcon.Default)
            .decadeHoverTracker(state.decade.startYear, state.hasItems, hoveredDecadeYear, onHoverChange)
    ) {
        DecadeBarColumn(
            state = state,
            label = label,
            decadeColors = decadeColors,
            animatedBarHeight = animatedBarHeight
        )
    }
}

@Composable
private fun DecadeBarColumn(
    state: DecadeItemVisualState,
    label: String,
    decadeColors: DecadeColors,
    animatedBarHeight: Dp
) {
    val isEmphasized = state.isHovered || state.isPeak
    val textWeight = if (isEmphasized) FontWeight.SemiBold else FontWeight.Medium
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        val countText = state.decade.watchedCount.takeIf { it > 0 }?.toString().orEmpty()
        AvalonText(
            text = countText,
            style = AvalonTheme.typography.microCaption,
            fontWeight = if (isEmphasized) FontWeight.SemiBold else FontWeight.Normal,
            color = decadeColors.topCount
        )
        Spacer(modifier = Modifier.height(4.dp))
        DecadeBarRect(state.isHovered, animatedBarHeight, decadeColors.bar)
        Spacer(modifier = Modifier.height(8.dp))
        AvalonText(
            text = label,
            style = AvalonTheme.typography.microCaption,
            fontWeight = textWeight,
            color = decadeColors.bottomText
        )
    }
}

@Composable
private fun DecadeBarRect(isHovered: Boolean, height: Dp, color: Color) {
    val widthFraction = if (isHovered) HOVERED_BAR_WIDTH_FRACTION else DEFAULT_BAR_WIDTH_FRACTION
    Box(
        modifier = Modifier
            .fillMaxWidth(widthFraction)
            .height(height)
            .clip(AvalonTheme.shapes.micro)
            .background(color)
    )
}

private fun Modifier.decadeHoverTracker(
    startYear: Int,
    hasItems: Boolean,
    hoveredDecadeYear: Int?,
    onHoverChange: (Int?) -> Unit
): Modifier = pointerInput(startYear, hasItems) {
    if (!hasItems) return@pointerInput
    awaitPointerEventScope {
        while (true) {
            handleDecadeHoverEvent(awaitPointerEvent(), startYear, hoveredDecadeYear, onHoverChange)
        }
    }
}

private fun handleDecadeHoverEvent(
    event: PointerEvent,
    startYear: Int,
    hoveredDecadeYear: Int?,
    onHoverChange: (Int?) -> Unit
) {
    when (event.type) {
        PointerEventType.Enter, PointerEventType.Move -> onHoverChange(startYear)
        PointerEventType.Exit -> if (hoveredDecadeYear == startYear) onHoverChange(null)
    }
}

@Composable
private fun rememberDecadeColors(state: DecadeItemVisualState): DecadeColors {
    val colors = AvalonTheme.colors
    val barColor by animateColorAsState(resolveDecadeBarColor(state))
    val topCount by animateColorAsState(
        when {
            state.isHovered -> colors.textPrimary
            state.isAnyHovered -> colors.textMuted
            state.isPeak -> colors.chartBarPeak
            else -> colors.textSecondary
        }
    )
    val bottomText by animateColorAsState(
        when {
            state.isHovered -> colors.textPrimary
            state.isAnyHovered -> colors.textMuted
            state.isPeak -> colors.textPrimary
            else -> colors.textSecondary
        }
    )
    return DecadeColors(barColor, topCount, bottomText)
}

@Composable
private fun resolveDecadeBarColor(state: DecadeItemVisualState): Color {
    val colors = AvalonTheme.colors
    return when {
        state.isHovered -> colors.chartBarPeak
        state.isAnyHovered && state.isPeak -> colors.chartBarPeak.copy(alpha = DIMMED_PEAK_ALPHA)
        state.isAnyHovered -> colors.chartBarDefault.copy(alpha = DIMMED_DEFAULT_ALPHA)
        state.isPeak -> colors.chartBarPeak
        else -> colors.chartBarDefault
    }
}

@Composable
private fun resolveDecadeLabel(startYear: Int): String = when (startYear) {
    0 -> stringResource(Res.string.stats_decade_before_70)
    DECADE_1970 -> stringResource(Res.string.stats_decade_70s)
    DECADE_1980 -> stringResource(Res.string.stats_decade_80s)
    DECADE_1990 -> stringResource(Res.string.stats_decade_90s)
    DECADE_2000 -> stringResource(Res.string.stats_decade_00s)
    DECADE_2010 -> stringResource(Res.string.stats_decade_10s)
    else -> stringResource(Res.string.stats_decade_20s)
}
