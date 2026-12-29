package org.ensodai.avalonmediacard.designsystem.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val EASE_OUT_X1 = 0.16f
private const val EASE_OUT_Y1 = 1f
private const val EASE_OUT_X2 = 0.3f
private const val EASE_OUT_Y2 = 1f
private const val REVEAL_DURATION_MS = 220

/**
 * Motion tokens for episodic entrances (DESIGN.md §8): ease-out only, GPU-only properties.
 */
object AvalonMotion {
    val EaseOut: Easing = CubicBezierEasing(EASE_OUT_X1, EASE_OUT_Y1, EASE_OUT_X2, EASE_OUT_Y2)
}

/**
 * Restrained entrance cadence for hero blocks: subtle lift and minimal stagger so text and actions
 * settle together without looking like a flashy landing-page animation.
 */
enum class AvalonRevealStep(val delayMs: Long, val travel: Dp) {
    Headline(delayMs = 0L, travel = 6.dp),
    Supporting(delayMs = 35L, travel = 4.dp),
    Actions(delayMs = 40L, travel = 4.dp)
}

/**
 * Running entrance of a single element: animated [progress] in `0f..1f` and the distance it travels.
 */
@Stable
class AvalonRevealState(val progress: State<Float>, val travel: Dp)

/**
 * Starts the entrance of [step] once [visible] becomes true, playing only once per composition.
 */
@Composable
fun rememberAvalonReveal(step: AvalonRevealStep, visible: Boolean = true): AvalonRevealState {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(progress, visible) {
        if (visible && progress.targetValue < 1f) {
            if (step.delayMs > 0L) delay(step.delayMs)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = REVEAL_DURATION_MS, easing = AvalonMotion.EaseOut)
            )
        }
    }
    return remember(progress, step) { AvalonRevealState(progress.asState(), step.travel) }
}

/**
 * Applies a reveal progress as alpha and subtle upward lift inside the graphics layer (no relayout).
 */
fun Modifier.avalonReveal(state: AvalonRevealState): Modifier = graphicsLayer {
    val value = state.progress.value
    alpha = value
    translationY = (1f - value) * state.travel.toPx()
}
