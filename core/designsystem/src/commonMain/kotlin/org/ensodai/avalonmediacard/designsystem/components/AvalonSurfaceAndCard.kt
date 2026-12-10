package org.ensodai.avalonmediacard.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonSurfaceColors
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.designsystem.theme.LocalAvalonContentColor

/**
 * Pure Compose Foundation replacement for Material 3 Surface.
 */
@Composable
fun AvalonSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    color: Color = AvalonTheme.colors.bgSurface,
    contentColor: Color = AvalonTheme.colors.textPrimary,
    border: BorderStroke? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    role: AvalonInteractiveRole = AvalonInteractiveRole.Control,
    hoverColor: Color = Color.Unspecified,
    pressedColor: Color = Color.Unspecified,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit
) {
    val surfaceModifier = if (onClick != null) {
        Modifier.avalonInteractive(
            role = role,
            shape = shape,
            onClick = onClick,
            enabled = enabled,
            surfaceColors = AvalonSurfaceColors(
                default = color,
                hover = hoverColor,
                pressed = pressedColor
            ),
            baseBorder = border,
            interactionSource = interactionSource
        )
    } else {
        Modifier
            .then(if (border != null) Modifier.border(border, shape) else Modifier)
            .background(color = color, shape = shape)
            .clip(shape)
    }

    CompositionLocalProvider(LocalAvalonContentColor provides contentColor) {
        Box(
            modifier = modifier.then(surfaceModifier),
            propagateMinConstraints = false
        ) {
            content()
        }
    }
}

@Immutable
data class AvalonCardColors(val containerColor: Color, val contentColor: Color)

object CardDefaults {
    @Composable
    fun cardColors(
        containerColor: Color = AvalonTheme.colors.bgSurface,
        contentColor: Color = AvalonTheme.colors.textPrimary
    ): AvalonCardColors = AvalonCardColors(containerColor, contentColor)

    @Composable
    fun cardElevation(defaultElevation: Dp = 0.dp): Dp = defaultElevation
}

/**
 * Pure Compose Foundation replacement for Material 3 Card.
 */
@Composable
fun AvalonCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp),
    colors: AvalonCardColors = CardDefaults.cardColors(),
    border: BorderStroke? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    AvalonSurface(
        modifier = modifier,
        shape = shape,
        color = colors.containerColor,
        contentColor = colors.contentColor,
        border = border,
        onClick = onClick,
        enabled = enabled,
        content = content
    )
}

/**
 * 1dp subtle hairline divider.
 */
@Composable
fun AvalonDivider(
    modifier: Modifier = Modifier,
    color: Color = AvalonTheme.colors.borderSubtle,
    thickness: Dp = 1.dp
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(thickness)
            .background(color)
    )
}
