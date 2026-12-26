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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import avalonmediacard.client.generated.resources.stats_critic_balanced
import avalonmediacard.client.generated.resources.stats_critic_enthusiast
import avalonmediacard.client.generated.resources.stats_critic_generous
import avalonmediacard.client.generated.resources.stats_critic_no_ratings
import avalonmediacard.client.generated.resources.stats_critic_strict
import avalonmediacard.client.generated.resources.stats_ratings_list_title_fmt
import avalonmediacard.client.generated.resources.stats_ratings_title
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Star
import org.ensodai.avalonmediacard.contract.model.CriticProfileType
import org.ensodai.avalonmediacard.contract.model.RatingDistributionDto
import org.ensodai.avalonmediacard.contract.model.UserMediaFilter
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.designsystem.components.AvalonBentoCard
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.navigation.LocalNavigation
import org.jetbrains.compose.resources.stringResource

private const val MIN_RATING = 1
private const val MAX_RATING = 10
private const val RATING_ROUND_FACTOR = 10
private const val RATING_ROUND_DIVISOR = 10.0
private const val MIN_CARD_HEIGHT_DP = 260
private const val HISTOGRAM_HEIGHT_DP = 136
private const val MAX_BAR_HEIGHT_DP = 80
private const val HOVER_BAR_BOOST_DP = 4
private const val MIN_BAR_FRACTION = 0.04f
private const val HOVERED_BAR_WIDTH_FRACTION = 0.68f
private const val DEFAULT_BAR_WIDTH_FRACTION = 0.6f
private const val DIMMED_GOLD_BAR_ALPHA = 0.55f
private const val DIMMED_DEFAULT_BAR_ALPHA = 0.35f
private const val DIMMED_GOLD_COUNT_ALPHA = 0.65f
private const val DIMMED_PEAK_TEXT_ALPHA = 0.70f

private data class RatingBarVisualState(
    val rating: Int,
    val count: Int,
    val fraction: Float,
    val isPeak: Boolean,
    val hasItems: Boolean,
    val isHovered: Boolean,
    val isAnyHovered: Boolean
)

private data class RatingBarColors(
    val bar: Color,
    val topCount: Color,
    val bottomText: Color
)

@Composable
fun RatingDistributionCard(
    ratingDistribution: RatingDistributionDto,
    modifier: Modifier = Modifier
) {
    var hoveredRating by remember { mutableStateOf<Int?>(null) }
    val avg = ratingDistribution.averageRating

    AvalonBentoCard(
        title = stringResource(Res.string.stats_ratings_title),
        trailingHeader = avg?.let { { RatingAverageBadge(avg = it) } },
        modifier = modifier.defaultMinSize(minHeight = MIN_CARD_HEIGHT_DP.dp),
        contentPadding = 24.dp
    ) {
        RatingHistogramRow(
            ratingDistribution = ratingDistribution,
            hoveredRating = hoveredRating,
            onHoverChange = { hoveredRating = it }
        )
        Spacer(modifier = Modifier.height(14.dp))
        AvalonText(
            text = criticVerdict(ratingDistribution.criticProfile),
            style = AvalonTheme.typography.bodySmall,
            color = AvalonTheme.colors.textSecondary
        )
    }
}

@Composable
private fun RatingAverageBadge(avg: Double) {
    val colors = AvalonTheme.colors
    val roundedText = ((avg * RATING_ROUND_FACTOR).toInt() / RATING_ROUND_DIVISOR).toString()
    Row(verticalAlignment = Alignment.CenterVertically) {
        AvalonIcon(
            imageVector = Lucide.Star,
            contentDescription = null,
            tint = colors.accentGold,
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(4.dp))
        AvalonText(
            text = roundedText,
            style = AvalonTheme.typography.uiLabel.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = colors.accentGold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun RatingHistogramRow(
    ratingDistribution: RatingDistributionDto,
    hoveredRating: Int?,
    onHoverChange: (Int?) -> Unit
) {
    val navigation = LocalNavigation.current
    val maxCount = ratingDistribution.distribution.values.maxOrNull()?.coerceAtLeast(1) ?: 1

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(HISTOGRAM_HEIGHT_DP.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        for (rating in MIN_RATING..MAX_RATING) {
            val count = ratingDistribution.distribution[rating] ?: 0
            val hasItems = count > 0
            val barState = RatingBarVisualState(
                rating = rating,
                count = count,
                fraction = (count.toFloat() / maxCount).coerceIn(MIN_BAR_FRACTION, 1f),
                isPeak = count == maxCount && hasItems,
                hasItems = hasItems,
                isHovered = hoveredRating == rating && hasItems,
                isAnyHovered = hoveredRating != null
            )
            val screenTitle = stringResource(Res.string.stats_ratings_list_title_fmt, rating)
            RatingBarItem(
                state = barState,
                hoveredRating = hoveredRating,
                onHoverChange = onHoverChange,
                onClick = {
                    val filter = UserMediaFilter.ByRating(rating)
                    navigation.navigateTo(Screen.UserMediaList(filter = filter, title = screenTitle))
                }
            )
        }
    }
}

@Composable
private fun RowScope.RatingBarItem(
    state: RatingBarVisualState,
    hoveredRating: Int?,
    onHoverChange: (Int?) -> Unit,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val barColors = rememberRatingBarColors(state)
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
            .ratingHoverTracker(state.rating, state.hasItems, hoveredRating, onHoverChange)
    ) {
        RatingBarColumn(
            state = state,
            barColors = barColors,
            animatedBarHeight = animatedBarHeight
        )
    }
}

@Composable
private fun RatingBarColumn(
    state: RatingBarVisualState,
    barColors: RatingBarColors,
    animatedBarHeight: Dp
) {
    val isEmphasized = state.isHovered || state.isPeak
    val labelWeight = if (isEmphasized) FontWeight.SemiBold else FontWeight.Medium
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        val countText = state.count.takeIf { it > 0 }?.toString().orEmpty()
        AvalonText(
            text = countText,
            style = AvalonTheme.typography.microCaption,
            fontWeight = if (isEmphasized) FontWeight.SemiBold else FontWeight.Normal,
            color = barColors.topCount
        )
        Spacer(modifier = Modifier.height(4.dp))
        val widthFraction = if (state.isHovered) HOVERED_BAR_WIDTH_FRACTION else DEFAULT_BAR_WIDTH_FRACTION
        Box(
            modifier = Modifier
                .fillMaxWidth(widthFraction)
                .height(animatedBarHeight)
                .clip(AvalonTheme.shapes.micro)
                .background(barColors.bar)
        )
        Spacer(modifier = Modifier.height(6.dp))
        AvalonText(
            text = state.rating.toString(),
            style = AvalonTheme.typography.microCaption,
            fontWeight = labelWeight,
            color = barColors.bottomText
        )
    }
}

private fun Modifier.ratingHoverTracker(
    rating: Int,
    hasItems: Boolean,
    hoveredRating: Int?,
    onHoverChange: (Int?) -> Unit
): Modifier = pointerInput(rating, hasItems) {
    if (!hasItems) return@pointerInput
    awaitPointerEventScope {
        while (true) {
            handleRatingHoverEvent(awaitPointerEvent(), rating, hoveredRating, onHoverChange)
        }
    }
}

private fun handleRatingHoverEvent(
    event: PointerEvent,
    rating: Int,
    hoveredRating: Int?,
    onHoverChange: (Int?) -> Unit
) {
    when (event.type) {
        PointerEventType.Enter, PointerEventType.Move -> onHoverChange(rating)
        PointerEventType.Exit -> if (hoveredRating == rating) onHoverChange(null)
    }
}

@Composable
private fun rememberRatingBarColors(state: RatingBarVisualState): RatingBarColors {
    val barColor by animateColorAsState(resolveRatingBarColor(state))
    val topCount by animateColorAsState(resolveRatingTopCountColor(state))
    val bottomText by animateColorAsState(resolveRatingBottomTextColor(state))
    return RatingBarColors(barColor, topCount, bottomText)
}

@Composable
private fun resolveRatingBarColor(state: RatingBarVisualState): Color {
    val colors = AvalonTheme.colors
    val baseColor = if (state.isPeak) colors.accentGold else colors.chartBarDefault
    val dimmedAlpha = if (state.isPeak) DIMMED_GOLD_BAR_ALPHA else DIMMED_DEFAULT_BAR_ALPHA
    return when {
        state.isHovered -> if (state.isPeak) colors.accentGold else colors.chartBarPeak
        state.isAnyHovered -> baseColor.copy(alpha = dimmedAlpha)
        else -> baseColor
    }
}

@Composable
private fun resolveRatingTopCountColor(state: RatingBarVisualState): Color {
    val colors = AvalonTheme.colors
    return when {
        state.isHovered -> if (state.isPeak) colors.accentGold else colors.textPrimary
        state.isAnyHovered -> {
            if (state.isPeak) colors.accentGold.copy(alpha = DIMMED_GOLD_COUNT_ALPHA) else colors.textMuted
        }
        state.isPeak -> colors.accentGold
        else -> colors.textSecondary
    }
}

@Composable
private fun resolveRatingBottomTextColor(state: RatingBarVisualState): Color {
    val colors = AvalonTheme.colors
    return when {
        state.isHovered -> colors.textPrimary
        state.isAnyHovered -> {
            if (state.isPeak) colors.textPrimary.copy(alpha = DIMMED_PEAK_TEXT_ALPHA) else colors.textMuted
        }
        state.isPeak -> colors.textPrimary
        else -> colors.textSecondary
    }
}

@Composable
private fun criticVerdict(profile: CriticProfileType): String = when (profile) {
    CriticProfileType.NO_RATINGS -> stringResource(Res.string.stats_critic_no_ratings)
    CriticProfileType.ENTHUSIAST -> stringResource(Res.string.stats_critic_enthusiast)
    CriticProfileType.GENEROUS -> stringResource(Res.string.stats_critic_generous)
    CriticProfileType.BALANCED -> stringResource(Res.string.stats_critic_balanced)
    CriticProfileType.STRICT -> stringResource(Res.string.stats_critic_strict)
}
