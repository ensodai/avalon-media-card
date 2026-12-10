package org.ensodai.avalonmediacard.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonSurfaceColors
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.designsystem.theme.LocalAvalonContentColor

private const val SPINNER_DURATION_MS = 1100
private const val SPINNER_SWEEP_ANGLE = 270f
private const val FULL_ROTATION_ANGLE = 360f
private const val DISABLED_CONTAINER_ALPHA = 0.35f
private const val DISABLED_CONTENT_ALPHA = 0.5f
private const val HOVER_CONTAINER_ALPHA = 0.88f
private const val PRESSED_CONTAINER_ALPHA = 0.75f
private const val SNACKBAR_DURATION_MS = 3500L

/**
 * Spinning ring indicator without Material 3 dependencies.
 */
@Composable
fun AvalonCircularProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = AvalonTheme.colors.accentPrimary,
    strokeWidth: Dp = 3.dp
) {
    val transition = rememberInfiniteTransition()
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = FULL_ROTATION_ANGLE,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = SPINNER_DURATION_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        )
    )

    Canvas(modifier = modifier.size(36.dp)) {
        drawArc(
            color = color,
            startAngle = rotation,
            sweepAngle = SPINNER_SWEEP_ANGLE,
            useCenter = false,
            style = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
        )
    }
}

object ButtonDefaults {
    @Composable
    fun buttonColors(
        containerColor: Color = AvalonTheme.colors.accentPrimary,
        contentColor: Color = AvalonTheme.colors.onAccentPrimary,
        disabledContainerColor: Color = containerColor.copy(alpha = DISABLED_CONTAINER_ALPHA),
        disabledContentColor: Color = contentColor.copy(alpha = DISABLED_CONTENT_ALPHA)
    ): AvalonButtonColors = AvalonButtonColors(
        surface = AvalonSurfaceColors(
            default = containerColor,
            hover = containerColor.copy(alpha = HOVER_CONTAINER_ALPHA),
            pressed = containerColor.copy(alpha = PRESSED_CONTAINER_ALPHA)
        ),
        contentColor = contentColor,
        iconColor = contentColor,
        disabledContainerColor = disabledContainerColor,
        disabledContentColor = disabledContentColor
    )
}

/**
 * Avalon Foundation Button (RowScope slot overload).
 */
@Composable
fun AvalonButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(10.dp),
    colors: AvalonButtonColors = ButtonDefaults.buttonColors(),
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit
) {
    val activeSurface = if (enabled) {
        colors.surface
    } else {
        AvalonSurfaceColors(default = colors.disabledContainerColor)
    }

    Box(
        modifier = modifier
            .avalonInteractive(
                role = AvalonInteractiveRole.Control,
                shape = shape,
                enabled = enabled,
                semanticRole = Role.Button,
                surfaceColors = activeSurface,
                onClick = onClick
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(
            LocalAvalonContentColor provides if (enabled) colors.contentColor else colors.disabledContentColor
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                content()
            }
        }
    }
}

/**
 * Animated toggle switch with unified TV D-Pad, Keyboard, and Pointer focus handling.
 */
@Composable
fun AvalonSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val trackColor by animateColorAsState(
        if (checked) AvalonTheme.colors.accentPrimary else AvalonTheme.colors.bgElevated
    )
    val thumbColor = if (checked) AvalonTheme.colors.onAccentPrimary else AvalonTheme.colors.textSecondary
    val thumbOffset by animateDpAsState(if (checked) 22.dp else 2.dp)
    val interactiveModifier = rememberSwitchModifier(checked, enabled, trackColor, onCheckedChange)

    Box(
        modifier = modifier
            .size(width = 46.dp, height = 26.dp)
            .then(interactiveModifier),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .padding(start = thumbOffset)
                .size(20.dp)
                .clip(CircleShape)
                .background(thumbColor)
        )
    }
}

@Composable
private fun rememberSwitchModifier(
    checked: Boolean,
    enabled: Boolean,
    trackColor: Color,
    onCheckedChange: ((Boolean) -> Unit)?
): Modifier {
    val switchShape = RoundedCornerShape(13.dp)
    val borderColor = AvalonTheme.colors.borderSubtle
    return if (onCheckedChange != null) {
        Modifier.avalonInteractive(
            role = AvalonInteractiveRole.Control,
            shape = switchShape,
            enabled = enabled,
            semanticRole = Role.Switch,
            surfaceColors = AvalonSurfaceColors(trackColor, trackColor, trackColor),
            baseBorder = BorderStroke(1.dp, borderColor),
            onClick = { onCheckedChange(!checked) }
        )
    } else {
        Modifier
            .clip(switchShape)
            .background(trackColor)
            .border(1.dp, borderColor, switchShape)
    }
}

/**
 * Snackbar state and host container.
 */
@Stable
class AvalonSnackbarHostState {
    var currentMessage by mutableStateOf<String?>(null)
        private set

    suspend fun showSnackbar(message: String) {
        currentMessage = message
        delay(SNACKBAR_DURATION_MS)
        if (currentMessage == message) {
            currentMessage = null
        }
    }
}

@Composable
fun AvalonSnackbarHost(
    hostState: AvalonSnackbarHostState,
    modifier: Modifier = Modifier
) {
    val message = hostState.currentMessage
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier.padding(16.dp)
    ) {
        if (message != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(AvalonTheme.colors.bgElevated)
                    .border(1.dp, AvalonTheme.colors.borderSubtle, RoundedCornerShape(10.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                AvalonText(
                    text = message,
                    style = AvalonTheme.typography.uiLabel,
                    color = AvalonTheme.colors.textPrimary
                )
            }
        }
    }
}
