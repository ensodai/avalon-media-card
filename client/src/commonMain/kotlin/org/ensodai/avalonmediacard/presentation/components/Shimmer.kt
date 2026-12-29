package org.ensodai.avalonmediacard.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.motion.AvalonMotion
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

private const val PULSE_DURATION_MS = 2000
private const val PULSE_BORDER_FACTOR = 0.65f
private const val PLACEHOLDER_GRACE_DELAY_MS = 300L
private const val PLACEHOLDER_FADE_IN_MS = 180
private const val CONTENT_DISSOLVE_MS = 180
private const val HEADER_TRANSITION_MS = 180
private const val SECTION_HEADER_HEIGHT_DP = 24
private const val TV_SECTION_HEADER_HEIGHT_DP = 28

/**
 * Applies a calm breathing matte surface placeholder when [isLoading] is true.
 * Replaces diagonal shimmer sweeps with a quiet low-contrast luminance pulse.
 */
fun Modifier.shimmerPlaceholder(
    isLoading: Boolean,
    shape: Shape? = null
): Modifier = composed {
    if (isLoading) {
        val resolvedShape = shape ?: AvalonTheme.shapes.micro
        val borderColor = AvalonTheme.colors.borderSubtle
        this
            .clip(resolvedShape)
            .border(1.dp, borderColor.copy(alpha = borderColor.alpha * PULSE_BORDER_FACTOR), resolvedShape)
            .shimmerEffect()
    } else {
        this
    }
}

/**
 * Quiet breathing surface fill (Obsidian Cinema): interpolates between [bgSurface] and [bgElevated],
 * preserving ambient tint transparency so placeholders stay dark under any ambient palette.
 */
fun Modifier.shimmerEffect(): Modifier = composed {
    val transition = rememberInfiniteTransition(label = "BreathingSurface")
    val pulseProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = PULSE_DURATION_MS, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "BreathingSurfaceProgress"
    )
    val baseColor = AvalonTheme.colors.bgSurface
    val peakColor = AvalonTheme.colors.bgElevated

    Modifier.drawBehind {
        drawRect(color = lerp(baseColor, peakColor, pulseProgress))
    }
}

/**
 * Section header without text shimmer bars:
 * - Known titles stay visible in muted [textSecondary] while loading and brighten into [textPrimary].
 * - Dynamic titles (blank while loading) reserve exact line height and fade in with the section content.
 */
@Composable
fun AvalonSectionHeader(
    title: String,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    val headerHeight = if (AvalonTheme.isTv) TV_SECTION_HEADER_HEIGHT_DP.dp else SECTION_HEADER_HEIGHT_DP.dp
    val showTitle = title.isNotBlank()
    val textColor by animateColorAsState(
        targetValue = if (isLoading) AvalonTheme.colors.textSecondary else AvalonTheme.colors.textPrimary,
        animationSpec = tween(durationMillis = HEADER_TRANSITION_MS, easing = AvalonMotion.EaseOut),
        label = "SectionHeaderColor"
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (showTitle) 1f else 0f,
        animationSpec = tween(durationMillis = HEADER_TRANSITION_MS, easing = AvalonMotion.EaseOut),
        label = "SectionHeaderAlpha"
    )
    Box(
        modifier = modifier.height(headerHeight),
        contentAlignment = Alignment.CenterStart
    ) {
        if (showTitle) {
            AvalonText(
                text = title,
                style = AvalonTheme.typography.sectionTitle,
                color = textColor,
                modifier = Modifier.graphicsLayer { alpha = textAlpha }
            )
        }
    }
}

/**
 * Replaces a placeholder with real content without a mid-transition dark dip:
 * - Delays showing [placeholder] by [PLACEHOLDER_GRACE_DELAY_MS] so fast cached loads never flash skeletons.
 * - Keeps the placeholder underneath while [content] fades in on top, then removes the placeholder.
 */
@Composable
fun AvalonPlaceholderTransition(
    isLoading: Boolean,
    modifier: Modifier = Modifier,
    placeholder: @Composable () -> Unit,
    content: @Composable () -> Unit
) {
    val state = remember { PlaceholderTransitionState(initialLoading = isLoading) }

    LaunchedEffect(isLoading) {
        state.transitionTo(isLoading)
    }

    Box(modifier = modifier) {
        if (state.keepPlaceholder) {
            Box(modifier = Modifier.graphicsLayer { alpha = state.placeholderAlpha.value }) {
                placeholder()
            }
        }
        if (!isLoading) {
            Box(modifier = Modifier.graphicsLayer { alpha = state.contentAlpha.value }) {
                content()
            }
        }
    }
}

private class PlaceholderTransitionState(initialLoading: Boolean) {
    var wasLoading by mutableStateOf(initialLoading)
        private set
    var keepPlaceholder by mutableStateOf(initialLoading)
        private set
    val placeholderAlpha = Animatable(0f)
    val contentAlpha = Animatable(if (initialLoading) 0f else 1f)

    suspend fun transitionTo(isLoading: Boolean) {
        if (isLoading) {
            wasLoading = true
            keepPlaceholder = true
            contentAlpha.snapTo(0f)
            delay(PLACEHOLDER_GRACE_DELAY_MS)
            placeholderAlpha.animateTo(1f, tween(PLACEHOLDER_FADE_IN_MS, easing = AvalonMotion.EaseOut))
            return
        }
        if (wasLoading) {
            contentAlpha.animateTo(1f, tween(CONTENT_DISSOLVE_MS, easing = AvalonMotion.EaseOut))
        } else {
            contentAlpha.snapTo(1f)
        }
        keepPlaceholder = false
        placeholderAlpha.snapTo(0f)
    }
}
