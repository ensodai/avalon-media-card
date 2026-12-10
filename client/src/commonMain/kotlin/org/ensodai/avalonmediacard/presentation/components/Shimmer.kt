package org.ensodai.avalonmediacard.presentation.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

private const val DEFAULT_SHIMMER_RADIUS_DP = 4
private const val SHIMMER_TRANSLATE_TARGET = 1000f
private const val SHIMMER_DURATION_MS = 1200
private const val SHIMMER_BASE_ALPHA = 0.4f
private const val SHIMMER_HIGHLIGHT_ALPHA = 0.6f
private const val SHIMMER_OFFSET_DELTA = 200f

fun Modifier.shimmerPlaceholder(
    isLoading: Boolean,
    shape: Shape = RoundedCornerShape(DEFAULT_SHIMMER_RADIUS_DP.dp)
): Modifier = composed {
    if (isLoading) {
        this
            .clip(shape)
            .shimmerEffect()
    } else {
        this
    }
}

fun Modifier.shimmerEffect(): Modifier = composed {
    val transition = rememberInfiniteTransition()
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = SHIMMER_TRANSLATE_TARGET,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = SHIMMER_DURATION_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        )
    )

    val baseColor = AvalonTheme.colors.bgElevated
    val highlightColor = AvalonTheme.colors.borderSubtle
    val shimmerColors = listOf(
        baseColor.copy(alpha = SHIMMER_BASE_ALPHA),
        highlightColor.copy(alpha = SHIMMER_HIGHLIGHT_ALPHA),
        baseColor.copy(alpha = SHIMMER_BASE_ALPHA)
    )

    Modifier.drawBehind {
        val translate = translateAnim
        val brush = Brush.linearGradient(
            colors = shimmerColors,
            start = Offset(translate - SHIMMER_OFFSET_DELTA, translate - SHIMMER_OFFSET_DELTA),
            end = Offset(translate + SHIMMER_OFFSET_DELTA, translate + SHIMMER_OFFSET_DELTA)
        )
        drawRect(brush = brush)
    }
}
