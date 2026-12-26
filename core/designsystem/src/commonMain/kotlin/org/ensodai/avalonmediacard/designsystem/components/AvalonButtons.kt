package org.ensodai.avalonmediacard.designsystem.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonSurfaceColors
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.designsystem.theme.LocalAvalonContentColor

private const val PRIMARY_DIVIDER_ALPHA = 0.16f
private const val SPLIT_DIVIDER_INSET_RATIO = 0.25f
private const val SPLIT_CHEVRON_WIDTH_RATIO = 0.85f
private const val MICRO_SPINNER_DURATION_MS = 800
private const val MICRO_SPINNER_TRACK_ALPHA = 0.22f
private const val FULL_CIRCLE_DEGREES = 360f
private const val MICRO_SPINNER_SWEEP_DEGREES = 100f

@Composable
fun AvalonButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: AvalonButtonVariant = AvalonButtonVariant.Secondary,
    size: AvalonButtonSize = AvalonButtonSize.Standard,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    colors: AvalonButtonColors = AvalonButtonDefaults.colors(variant)
) {
    AvalonButtonCore(
        text = text,
        onClick = onClick,
        shape = AvalonTheme.shapes.control,
        modifier = modifier,
        variant = variant,
        size = size,
        enabled = enabled,
        isLoading = isLoading,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        colors = colors
    )
}

@Composable
private fun AvalonButtonCore(
    text: String,
    onClick: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
    variant: AvalonButtonVariant = AvalonButtonVariant.Secondary,
    size: AvalonButtonSize = AvalonButtonSize.Standard,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    colors: AvalonButtonColors = AvalonButtonDefaults.colors(variant)
) {
    val metrics = AvalonButtonDefaults.metrics(size)
    val startPad = resolveSidePadding(metrics, hasIcon = leadingIcon != null)
    val endPad = resolveSidePadding(metrics, hasIcon = trailingIcon != null)
    var isActive by remember { mutableStateOf(false) }
    val contentCol = resolveButtonForeground(
        enabled,
        isActive,
        colors.contentColor,
        colors.focused.contentColor,
        colors
    )
    val iconCol = resolveButtonForeground(enabled, isActive, colors.iconColor, colors.focused.iconColor, colors)
    val interactiveRole = if (variant == AvalonButtonVariant.Primary) {
        AvalonInteractiveRole.PrimaryCta
    } else {
        AvalonInteractiveRole.Control
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(metrics.height)
            .avalonInteractive(
                role = interactiveRole,
                shape = shape,
                enabled = enabled && !isLoading,
                semanticRole = Role.Button,
                surfaceColors = resolveActiveSurface(enabled, colors),
                onStateChange = { isActive = it },
                onClick = onClick
            )
            .padding(PaddingValues(start = startPad, end = endPad))
    ) {
        ButtonRowContent(text, metrics, contentCol, iconCol, isLoading, leadingIcon, trailingIcon)
        if (isLoading) {
            AvalonMicroSpinner(color = contentCol, size = metrics.iconSize)
        }
    }
}

private fun resolveButtonForeground(
    enabled: Boolean,
    isActive: Boolean,
    restingColor: Color,
    focusedColor: Color,
    colors: AvalonButtonColors
): Color = when {
    !enabled -> colors.disabledContentColor
    isActive -> focusedColor
    else -> restingColor
}

private fun resolveSidePadding(metrics: AvalonButtonMetrics, hasIcon: Boolean): Dp =
    if (hasIcon) metrics.horizontalPadding - metrics.iconSideReduction else metrics.horizontalPadding

@Composable
private fun ButtonRowContent(
    text: String,
    metrics: AvalonButtonMetrics,
    contentColor: Color,
    iconColor: Color,
    isLoading: Boolean,
    leadingIcon: (@Composable () -> Unit)?,
    trailingIcon: (@Composable () -> Unit)?
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.graphicsLayer { alpha = if (isLoading) 0f else 1f }
    ) {
        if (leadingIcon != null) {
            ButtonIconSlot(iconColor, metrics.iconSize, leadingIcon)
            Spacer(Modifier.width(metrics.iconGap))
        }
        BasicText(
            text = text,
            style = AvalonTheme.typography.uiLabel.copy(color = contentColor),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (trailingIcon != null) {
            Spacer(Modifier.width(metrics.iconGap))
            ButtonIconSlot(iconColor, metrics.iconSize, trailingIcon)
        }
    }
}

@Composable
private fun ButtonIconSlot(iconColor: Color, iconSize: Dp, icon: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAvalonContentColor provides iconColor) {
        Box(Modifier.size(iconSize), contentAlignment = Alignment.Center) {
            icon()
        }
    }
}

@Composable
fun AvalonIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    variant: AvalonButtonVariant = AvalonButtonVariant.Secondary,
    size: AvalonButtonSize = AvalonButtonSize.Standard,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    colors: AvalonButtonColors = AvalonButtonDefaults.colors(variant),
    icon: @Composable () -> Unit
) {
    val metrics = AvalonButtonDefaults.metrics(size)
    val activeSurface = resolveActiveSurface(enabled, colors)
    val iconCol = if (enabled) colors.iconColor else colors.disabledContentColor
    val semanticsModifier = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(metrics.height)
            .then(semanticsModifier)
            .avalonInteractive(
                role = AvalonInteractiveRole.Control,
                shape = AvalonTheme.shapes.control,
                enabled = enabled && !isLoading,
                semanticRole = Role.Button,
                surfaceColors = activeSurface,
                onClick = onClick
            )
    ) {
        if (isLoading) {
            AvalonMicroSpinner(color = iconCol, size = metrics.iconSize)
        } else {
            ButtonIconSlot(iconCol, metrics.iconSize, icon)
        }
    }
}

@Composable
fun AvalonSplitButton(
    primaryText: String,
    onPrimaryClick: () -> Unit,
    onDropdownClick: () -> Unit,
    dropdownContentDescription: String,
    modifier: Modifier = Modifier,
    variant: AvalonButtonVariant = AvalonButtonVariant.Primary,
    size: AvalonButtonSize = AvalonButtonSize.Hero,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    chevronIcon: @Composable () -> Unit
) {
    val metrics = AvalonButtonDefaults.metrics(size)
    val colors = AvalonButtonDefaults.colors(variant)
    val activeSurface = resolveActiveSurface(enabled, colors)
    val dividerColor = if (variant == AvalonButtonVariant.Primary) {
        colors.contentColor.copy(alpha = PRIMARY_DIVIDER_ALPHA)
    } else {
        AvalonTheme.colors.borderStrong
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.height(metrics.height)
    ) {
        AvalonButtonCore(
            text = primaryText,
            onClick = onPrimaryClick,
            shape = RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp),
            variant = variant,
            size = size,
            enabled = enabled,
            isLoading = isLoading,
            leadingIcon = leadingIcon,
            colors = colors
        )
        SplitVerticalDivider(metrics.height, activeSurface.default, dividerColor)
        SplitChevronButton(
            metrics = metrics,
            iconColor = colors.iconColor,
            activeSurface = activeSurface,
            enabled = enabled && !isLoading,
            contentDescription = dropdownContentDescription,
            onClick = onDropdownClick,
            chevronIcon = chevronIcon
        )
    }
}

@Composable
private fun SplitVerticalDivider(height: Dp, backgroundColor: Color, dividerColor: Color) {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(height)
            .background(backgroundColor)
            .padding(vertical = height * SPLIT_DIVIDER_INSET_RATIO)
            .background(dividerColor)
    )
}

@Composable
private fun SplitChevronButton(
    metrics: AvalonButtonMetrics,
    iconColor: Color,
    activeSurface: AvalonSurfaceColors,
    enabled: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    chevronIcon: @Composable () -> Unit
) {
    val endHalfShape = RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .defaultMinSize(minWidth = metrics.height * SPLIT_CHEVRON_WIDTH_RATIO, minHeight = metrics.height)
            .semantics { this.contentDescription = contentDescription }
            .avalonInteractive(
                role = AvalonInteractiveRole.Control,
                shape = endHalfShape,
                enabled = enabled,
                semanticRole = Role.DropdownList,
                surfaceColors = activeSurface,
                onClick = onClick
            )
    ) {
        ButtonIconSlot(iconColor, metrics.iconSize, chevronIcon)
    }
}

@Composable
internal fun AvalonMicroSpinner(
    color: Color,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "AvalonSpinner")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = FULL_CIRCLE_DEGREES,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = MICRO_SPINNER_DURATION_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "SpinnerAngle"
    )

    Canvas(modifier = modifier.size(size)) {
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        drawArc(
            color = color.copy(alpha = MICRO_SPINNER_TRACK_ALPHA),
            startAngle = 0f,
            sweepAngle = FULL_CIRCLE_DEGREES,
            useCenter = false,
            style = stroke
        )
        drawArc(
            color = color,
            startAngle = angle,
            sweepAngle = MICRO_SPINNER_SWEEP_DEGREES,
            useCenter = false,
            style = stroke
        )
    }
}

private fun resolveActiveSurface(enabled: Boolean, colors: AvalonButtonColors): AvalonSurfaceColors =
    if (enabled) colors.surface else AvalonSurfaceColors(default = colors.disabledContainerColor)
