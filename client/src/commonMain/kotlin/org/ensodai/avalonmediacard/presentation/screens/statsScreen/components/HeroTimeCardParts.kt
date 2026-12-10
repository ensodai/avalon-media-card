package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.stats_hero_time_movies_fmt
import avalonmediacard.client.generated.resources.stats_hero_time_shows_fmt
import avalonmediacard.client.generated.resources.stats_hero_time_title
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Flame
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource

private const val MILESTONE_HOVER_SCALE = 1.05f
private const val CHEVRON_HOVER_ALPHA = 0.9f
private const val CHEVRON_DEFAULT_ALPHA = 0.5f
private const val BAR_HOVER_HEIGHT_DP = 8.5f
private const val BAR_DEFAULT_HEIGHT_DP = 6f
private const val BAR_DIMMED_ALPHA = 0.35f
private const val DOT_HOVER_SIZE_DP = 8
private const val DOT_DEFAULT_SIZE_DP = 6
private const val MIN_SEGMENT_WEIGHT = 5f
private const val MAX_SEGMENT_WEIGHT = 95f
private const val FULL_PERCENT_WEIGHT = 100f
private const val LEGEND_HOVER_FONT_SP = 13.5f
private const val LEGEND_DEFAULT_FONT_SP = 13f

@Composable
internal fun HeroTimeHeader(
    milestoneTitle: String,
    milestoneFocusRequester: FocusRequester,
    onOpenMilestones: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        AvalonText(
            text = stringResource(Res.string.stats_hero_time_title),
            style = AvalonTheme.typography.bentoTitle,
            color = AvalonTheme.colors.textSecondary
        )
        HeroMilestoneChip(
            milestoneTitle = milestoneTitle,
            milestoneFocusRequester = milestoneFocusRequester,
            onOpenMilestones = onOpenMilestones
        )
    }
}

@Composable
private fun HeroMilestoneChip(
    milestoneTitle: String,
    milestoneFocusRequester: FocusRequester,
    onOpenMilestones: () -> Unit
) {
    val colors = AvalonTheme.colors
    var isHovered by remember { mutableStateOf(false) }
    val textColor by animateColorAsState(if (isHovered) colors.textPrimary else colors.textSecondary)
    val iconColor by animateColorAsState(if (isHovered) colors.accentGold else colors.textSecondary)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .focusRequester(milestoneFocusRequester)
            .tvAndWebHoverEffect(
                scaleTarget = MILESTONE_HOVER_SCALE,
                shape = AvalonTheme.shapes.control,
                activeBorderWidth = 0.dp,
                activeBorderColor = Color.Transparent,
                defaultBorderWidth = 0.dp,
                defaultBorderColor = Color.Transparent,
                onClick = onOpenMilestones,
                onStateChange = { isHovered = it }
            )
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        val chevronAlpha = if (isHovered) CHEVRON_HOVER_ALPHA else CHEVRON_DEFAULT_ALPHA
        AvalonIcon(Lucide.Flame, contentDescription = null, tint = iconColor, modifier = Modifier.size(13.dp))
        Spacer(modifier = Modifier.width(6.dp))
        AvalonText(
            text = milestoneTitle,
            style = AvalonTheme.typography.labelSmall,
            fontWeight = if (isHovered) FontWeight.Bold else FontWeight.SemiBold,
            color = textColor
        )
        Spacer(modifier = Modifier.width(4.dp))
        AvalonIcon(
            imageVector = Lucide.ChevronRight,
            contentDescription = null,
            tint = textColor.copy(alpha = chevronAlpha),
            modifier = Modifier.size(13.dp)
        )
    }
}

@Composable
internal fun HeroTimeKpi(formattedTotalTime: String, milestoneDesc: String) {
    val colors = AvalonTheme.colors
    AvalonText(
        text = formattedTotalTime,
        style = AvalonTheme.typography.kpiHero.copy(fontFeatureSettings = "tnum"),
        color = colors.textPrimary
    )
    AvalonText(
        text = milestoneDesc,
        style = AvalonTheme.typography.bodyMedium,
        color = colors.textSecondary,
        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
    )
}

@Composable
internal fun HeroTimeSplitBar(
    moviesShare: Int,
    isMoviesDominant: Boolean,
    hoveredSection: SplitSection?,
    onHoverChange: (SplitSection?) -> Unit
) {
    val colors = AvalonTheme.colors
    val movieWeight = moviesShare.toFloat().coerceIn(MIN_SEGMENT_WEIGHT, MAX_SEGMENT_WEIGHT)
    val showsWeight = (FULL_PERCENT_WEIGHT - movieWeight).coerceIn(MIN_SEGMENT_WEIGHT, MAX_SEGMENT_WEIGHT)

    Box(
        modifier = Modifier.fillMaxWidth().height(26.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(BAR_DEFAULT_HEIGHT_DP.dp)
                .clip(AvalonTheme.shapes.micro)
                .background(colors.chartTrack)
        )
        HeroSplitSegmentsRow(
            movieWeight = movieWeight,
            showsWeight = showsWeight,
            moviesBarColor = if (isMoviesDominant) colors.chartBarPeak else colors.chartBarDefault,
            showsBarColor = if (!isMoviesDominant) colors.chartBarPeak else colors.chartBarDefault,
            hoveredSection = hoveredSection,
            onHoverChange = onHoverChange
        )
    }
}

@Composable
private fun HeroSplitSegmentsRow(
    movieWeight: Float,
    showsWeight: Float,
    moviesBarColor: Color,
    showsBarColor: Color,
    hoveredSection: SplitSection?,
    onHoverChange: (SplitSection?) -> Unit
) {
    Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        HeroSplitSegment(
            section = SplitSection.MOVIES,
            oppositeSection = SplitSection.SHOWS,
            weight = movieWeight,
            barColor = moviesBarColor,
            segmentShape = RoundedCornerShape(4.dp, 1.5.dp, 1.5.dp, 4.dp),
            isStartSegment = true,
            hoveredSection = hoveredSection,
            onHoverChange = onHoverChange
        )
        HeroSplitSegment(
            section = SplitSection.SHOWS,
            oppositeSection = SplitSection.MOVIES,
            weight = showsWeight,
            barColor = showsBarColor,
            segmentShape = RoundedCornerShape(1.5.dp, 4.dp, 4.dp, 1.5.dp),
            isStartSegment = false,
            hoveredSection = hoveredSection,
            onHoverChange = onHoverChange
        )
    }
}

@Composable
private fun RowScope.HeroSplitSegment(
    section: SplitSection,
    oppositeSection: SplitSection,
    weight: Float,
    barColor: Color,
    segmentShape: Shape,
    isStartSegment: Boolean,
    hoveredSection: SplitSection?,
    onHoverChange: (SplitSection?) -> Unit
) {
    val height by animateDpAsState(
        targetValue = if (hoveredSection == section) BAR_HOVER_HEIGHT_DP.dp else BAR_DEFAULT_HEIGHT_DP.dp
    )
    val alpha by animateFloatAsState(
        targetValue = if (hoveredSection == oppositeSection) BAR_DIMMED_ALPHA else 1f
    )

    Box(
        modifier = Modifier
            .weight(weight)
            .fillMaxHeight()
            .splitSectionHover(section, { hoveredSection }, onHoverChange),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = if (isStartSegment) 0.dp else 1.dp, end = if (isStartSegment) 1.dp else 0.dp)
                .height(height)
                .clip(segmentShape)
                .background(barColor.copy(alpha = alpha))
        )
    }
}

@Composable
internal fun HeroTimeLegend(
    displayData: HeroTimeDisplayData,
    hoveredSection: SplitSection?,
    onHoverChange: (SplitSection?) -> Unit
) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val moviesLabel = stringResource(
            Res.string.stats_hero_time_movies_fmt,
            displayData.moviesHours,
            displayData.moviesShare
        )
        val showsLabel = stringResource(
            Res.string.stats_hero_time_shows_fmt,
            displayData.showsHours,
            displayData.showsShare
        )
        HeroLegendItem(
            section = SplitSection.MOVIES,
            label = moviesLabel,
            isDominant = displayData.isMoviesDominant,
            barColor = if (displayData.isMoviesDominant) colors.chartBarPeak else colors.chartBarDefault,
            hoveredSection = hoveredSection,
            onHoverChange = onHoverChange
        )
        HeroLegendItem(
            section = SplitSection.SHOWS,
            label = showsLabel,
            isDominant = !displayData.isMoviesDominant,
            barColor = if (!displayData.isMoviesDominant) colors.chartBarPeak else colors.chartBarDefault,
            hoveredSection = hoveredSection,
            onHoverChange = onHoverChange
        )
    }
}

@Composable
private fun HeroLegendItem(
    section: SplitSection,
    label: String,
    isDominant: Boolean,
    barColor: Color,
    hoveredSection: SplitSection?,
    onHoverChange: (SplitSection?) -> Unit
) {
    val colors = AvalonTheme.colors
    val isHovered = hoveredSection == section
    val restingColor = if (isDominant) colors.textPrimary else colors.textSecondary
    val textColor by animateColorAsState(if (isHovered) colors.textPrimary else restingColor)
    val dotSize by animateDpAsState(if (isHovered) DOT_HOVER_SIZE_DP.dp else DOT_DEFAULT_SIZE_DP.dp)
    val fontWeight = when {
        isHovered -> FontWeight.SemiBold
        isDominant -> FontWeight.Medium
        else -> FontWeight.Normal
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .splitSectionHover(section, { hoveredSection }, onHoverChange)
            .padding(vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(dotSize)
                .clip(CircleShape)
                .background(barColor)
        )
        Spacer(modifier = Modifier.width(7.dp))
        AvalonText(
            text = label,
            style = AvalonTheme.typography.bodySmall.copy(
                fontSize = if (isHovered) LEGEND_HOVER_FONT_SP.sp else LEGEND_DEFAULT_FONT_SP.sp,
                fontFeatureSettings = "tnum"
            ),
            fontWeight = fontWeight,
            color = textColor
        )
    }
}

private fun Modifier.splitSectionHover(
    section: SplitSection,
    currentHovered: () -> SplitSection?,
    onHoverChange: (SplitSection?) -> Unit
): Modifier = this
    .pointerHoverIcon(PointerIcon.Default)
    .pointerInput(section) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                when (event.type) {
                    PointerEventType.Enter, PointerEventType.Move -> onHoverChange(section)
                    PointerEventType.Exit -> if (currentHovered() == section) onHoverChange(null)
                }
            }
        }
    }
