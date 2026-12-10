package org.ensodai.avalonmediacard.presentation.screens.commonComponents

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val GROW_PX_DP = 8
private const val TV_FALLBACK_PRESS_SCALE = 0.95f
private const val WEB_FALLBACK_PRESS_SCALE = 0.98f
private const val TV_SHRINK_DP = 4
private const val WEB_SHRINK_DP = 2
private const val TV_MIN_PRESS_SCALE = 0.85f
private const val WEB_MIN_PRESS_SCALE = 0.95f
private const val MAX_PRESS_SCALE = 0.995f
private const val WEB_BORDER_WHITE_ALPHA = 0.35f

internal data class HoverInteractionFlags(
    val isMouseHovered: Boolean,
    val isKeyboardFocused: Boolean,
    val isTvActive: Boolean,
    val isPressed: Boolean,
    val isActive: Boolean
)

internal data class HoverVisualTargets(
    val scale: Float,
    val borderWidth: Dp,
    val borderColor: Color,
    val bgColor: Color
)

@Suppress("LongParameterList")
internal fun computeHoverInteractionFlags(
    isTv: Boolean,
    isHovered: Boolean,
    isItemHovered: Boolean,
    isFocused: Boolean,
    isItemPressed: Boolean,
    tvPressed: Boolean
): HoverInteractionFlags {
    val combinedHover = isHovered || isItemHovered
    val isMouseHovered = combinedHover && !isTv
    val isKeyboardFocused = isFocused && !isTv && !isMouseHovered
    val isTvActive = (isFocused || combinedHover) && isTv
    val isPressed = isItemPressed || tvPressed
    val isActive = isMouseHovered || isKeyboardFocused || isTvActive
    return HoverInteractionFlags(isMouseHovered, isKeyboardFocused, isTvActive, isPressed, isActive)
}

@Suppress("LongParameterList")
internal fun resolveHoverVisualTargets(
    flags: HoverInteractionFlags,
    isTv: Boolean,
    maxDimensionPx: Float,
    density: Density,
    scaleTarget: Float,
    webHoverScale: Float,
    activeBorderWidth: Dp,
    activeBorderColor: Color,
    webHoverBorderWidth: Dp?,
    webHoverBorderColor: Color?,
    defaultBorderWidth: Dp,
    defaultBorderColor: Color,
    defaultBgColor: Color,
    hoverBgColor: Color?
): HoverVisualTargets {
    val hoverScale = computeHoverScale(maxDimensionPx, density, scaleTarget)
    val pressScale = computePressScale(maxDimensionPx, density, isTv)
    val targetScale = resolveHoverTargetScale(flags, hoverScale, pressScale, webHoverScale)
    val resolvedWebBorderWidth = webHoverBorderWidth ?: if (hoverBgColor != null) 0.dp else 1.dp
    val borderWidth = resolveHoverBorderWidth(
        flags, activeBorderWidth, resolvedWebBorderWidth, defaultBorderWidth
    )
    val borderColor = resolveHoverBorderColor(
        flags, activeBorderColor, webHoverBorderColor, resolvedWebBorderWidth, defaultBorderColor
    )
    val bgColor = resolveHoverBgColor(flags, hoverBgColor, defaultBgColor)
    return HoverVisualTargets(targetScale, borderWidth, borderColor, bgColor)
}

private fun resolveHoverTargetScale(
    flags: HoverInteractionFlags,
    hoverScale: Float,
    pressScale: Float,
    webHoverScale: Float
): Float = when {
    flags.isPressed -> pressScale
    flags.isTvActive -> hoverScale
    flags.isMouseHovered -> webHoverScale
    else -> 1.0f
}

private fun resolveHoverBorderWidth(
    flags: HoverInteractionFlags,
    activeBorderWidth: Dp,
    resolvedWebBorderWidth: Dp,
    defaultBorderWidth: Dp
): Dp = when {
    flags.isTvActive || flags.isKeyboardFocused -> activeBorderWidth
    flags.isMouseHovered -> resolvedWebBorderWidth
    else -> defaultBorderWidth
}

private fun resolveHoverBgColor(
    flags: HoverInteractionFlags,
    hoverBgColor: Color?,
    defaultBgColor: Color
): Color {
    val isHoverOrPress = flags.isPressed || flags.isMouseHovered
    return if (isHoverOrPress && hoverBgColor != null) hoverBgColor else defaultBgColor
}

private fun computeHoverScale(maxDimensionPx: Float, density: Density, scaleTarget: Float): Float =
    if (maxDimensionPx <= 0f) {
        scaleTarget
    } else {
        val growPx = with(density) { GROW_PX_DP.dp.toPx() }
        minOf(1f + (growPx / maxDimensionPx), scaleTarget)
    }

private fun computePressScale(maxDimensionPx: Float, density: Density, isTv: Boolean): Float =
    if (maxDimensionPx <= 0f) {
        if (isTv) TV_FALLBACK_PRESS_SCALE else WEB_FALLBACK_PRESS_SCALE
    } else {
        val shrinkDp = if (isTv) TV_SHRINK_DP.dp else WEB_SHRINK_DP.dp
        val shrinkPx = with(density) { shrinkDp.toPx() }
        val minScale = if (isTv) TV_MIN_PRESS_SCALE else WEB_MIN_PRESS_SCALE
        (1f - (shrinkPx / maxDimensionPx)).coerceIn(minScale, MAX_PRESS_SCALE)
    }

private fun resolveHoverBorderColor(
    flags: HoverInteractionFlags,
    activeBorderColor: Color,
    webHoverBorderColor: Color?,
    resolvedWebBorderWidth: Dp,
    defaultBorderColor: Color
): Color = when {
    flags.isTvActive || flags.isKeyboardFocused -> activeBorderColor
    flags.isMouseHovered -> resolveWebHoverBorderColor(
        webHoverBorderColor, resolvedWebBorderWidth, activeBorderColor
    )
    else -> defaultBorderColor
}

private fun resolveWebHoverBorderColor(
    webHoverBorderColor: Color?,
    resolvedWebBorderWidth: Dp,
    activeBorderColor: Color
): Color = when {
    webHoverBorderColor != null -> webHoverBorderColor
    resolvedWebBorderWidth == 0.dp || activeBorderColor == Color.Transparent -> Color.Transparent
    activeBorderColor == Color.White -> Color.White.copy(alpha = WEB_BORDER_WHITE_ALPHA)
    else -> activeBorderColor
}
