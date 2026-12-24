package org.ensodai.avalonmediacard.designsystem.interaction

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import org.ensodai.avalonmediacard.designsystem.theme.AvalonColors
import org.ensodai.avalonmediacard.designsystem.theme.AvalonElevation
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.designsystem.theme.LocalAvalonColors
import org.ensodai.avalonmediacard.designsystem.theme.LocalAvalonElevation
import kotlin.time.Duration.Companion.milliseconds

private const val TV_PRESS_SCALE = 0.96f
private const val POINTER_PRESS_SCALE = 0.98f
private const val CARD_POINTER_PRESS_SCALE = 0.992f
private const val GROW_DP = 8
private const val MEDIA_GROW_DP = 24
private const val TV_SHRINK_DP = 4
private const val WEB_SHRINK_DP = 2
private const val TV_MIN_PRESS_SCALE = 0.85f
private const val WEB_MIN_PRESS_SCALE = 0.95f
private const val MAX_PRESS_SCALE = 0.995f
private const val TV_PRESS_BUFFER_CAPACITY = 10
private const val TV_PRESS_RELEASE_DELAY_MS = 100
private const val PRESS_SCALE_ANIM_MS = 50
private const val BG_ANIM_MS = 120
private const val BORDER_ANIM_MS = 100
private const val CAMERA_DISTANCE_FACTOR = 12f

private data class InteractiveFlags(
    val modality: AvalonInputModality,
    val isMouseHovered: Boolean,
    val isKeyboardFocused: Boolean,
    val isTvActive: Boolean,
    val isPressed: Boolean,
    val isActive: Boolean
)

private data class InteractiveStyleInput(
    val role: AvalonInteractiveRole,
    val baseBorder: BorderStroke?,
    val surfaceColors: AvalonSurfaceColors,
    val colors: AvalonColors,
    val elevation: AvalonElevation,
    val showFocusRing: Boolean
)

private data class InteractiveAnimationState(
    val scale: Float,
    val bgColor: Color,
    val borderWidth: Dp,
    val borderColor: Color
)

/**
 * Universal interactive modifier for Core UI.
 * Single Source of Truth for Web Mouse, TV D-pad, Keyboard, and Touch.
 */
fun Modifier.avalonInteractive(
    role: AvalonInteractiveRole = AvalonInteractiveRole.Control,
    shape: Shape,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    semanticRole: Role? = null,
    surfaceColors: AvalonSurfaceColors = AvalonSurfaceColors(),
    baseBorder: BorderStroke? = null,
    interactionSource: MutableInteractionSource? = null,
    showFocusRing: Boolean = true,
    onStateChange: ((isActive: Boolean) -> Unit)? = null
): Modifier = composed {
    val density = LocalDensity.current
    val isTv = AvalonTheme.isTv
    val modality = if (isTv) AvalonInputModality.TvDpad else LocalAvalonInputModalityState.current.modality
    val colors = LocalAvalonColors.current
    val elevation = LocalAvalonElevation.current

    var isFocused by remember { mutableStateOf(false) }
    var tvPressed by remember { mutableStateOf(false) }
    var maxDimensionPx by remember { mutableStateOf(0f) }
    val effectiveSource = interactionSource ?: remember { MutableInteractionSource() }
    val isItemPressed by effectiveSource.collectIsPressedAsState()
    val isItemHovered by effectiveSource.collectIsHoveredAsState()

    val flags = buildInteractiveFlags(modality, isFocused, isItemHovered, isItemPressed, tvPressed)
    val tvPressEvents = remember { MutableSharedFlow<Boolean>(extraBufferCapacity = TV_PRESS_BUFFER_CAPACITY) }

    LaunchedEffect(Unit) {
        tvPressEvents.collectLatest { pressed ->
            if (!pressed) delay(TV_PRESS_RELEASE_DELAY_MS.milliseconds)
            tvPressed = pressed
        }
    }
    LaunchedEffect(flags.isActive) { onStateChange?.invoke(flags.isActive) }

    val styleInput = InteractiveStyleInput(role, baseBorder, surfaceColors, colors, elevation, showFocusRing)
    val anim = rememberInteractiveAnimation(flags, styleInput, maxDimensionPx, density)
    val hasClickableFocus = enabled && onClick != null
    val focusModifier = if (hasClickableFocus) Modifier else Modifier.focusable(enabled, effectiveSource)
    this
        .onSizeChanged { size -> maxDimensionPx = maxOf(size.width, size.height).toFloat() }
        .zIndex(if (flags.isActive) 1f else 0f)
        .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
        .onPreviewKeyEvent { event -> handleActivationKeyEvent(event, enabled, onClick, tvPressEvents) }
        .focusProperties { canFocus = enabled }
        .then(focusModifier)
        .pointerHoverIcon(if (hasClickableFocus) PointerIcon.Hand else PointerIcon.Default, true)
        .clickableIfEnabled(enabled, onClick, effectiveSource, semanticRole)
        .hoverable(interactionSource = effectiveSource, enabled = enabled)
        .interactiveVisualLayer(shape, anim, density.density)
}

@Composable
private fun rememberInteractiveAnimation(
    flags: InteractiveFlags,
    input: InteractiveStyleInput,
    maxDimensionPx: Float,
    density: Density
): InteractiveAnimationState {
    val targetScale = resolveTargetScale(flags, input.role, maxDimensionPx, density)
    val (targetBorderWidth, targetBorderColor) = resolveTargetBorder(
        flags, input.role, input.baseBorder, input.colors, input.elevation, input.showFocusRing
    )
    val targetBgColor = resolveTargetBgColor(flags, input.role, input.surfaceColors, input.colors)

    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = if (flags.isPressed) tween(PRESS_SCALE_ANIM_MS) else spring(),
        label = "avalon_scale"
    )
    val bg by animateColorAsState(targetBgColor, tween(BG_ANIM_MS), label = "avalon_bg")
    val borderWidth by animateDpAsState(targetBorderWidth, tween(BORDER_ANIM_MS), label = "avalon_border_w")
    val borderColor by animateColorAsState(targetBorderColor, tween(BORDER_ANIM_MS), label = "avalon_border_c")
    return InteractiveAnimationState(scale, bg, borderWidth, borderColor)
}

private fun Modifier.clickableIfEnabled(
    enabled: Boolean,
    onClick: (() -> Unit)?,
    interactionSource: MutableInteractionSource,
    semanticRole: Role?
): Modifier = if (enabled && onClick != null) {
    clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = true,
        role = semanticRole,
        onClick = onClick
    )
} else {
    this
}

private fun Modifier.interactiveVisualLayer(
    shape: Shape,
    anim: InteractiveAnimationState,
    densityScale: Float
): Modifier {
    val withScale = graphicsLayer {
        scaleX = anim.scale
        scaleY = anim.scale
        cameraDistance = CAMERA_DISTANCE_FACTOR * densityScale
    }
    val withBorder = if (anim.borderWidth > 0.dp && anim.borderColor != Color.Transparent) {
        withScale.border(anim.borderWidth, anim.borderColor, shape)
    } else {
        withScale
    }
    return withBorder.background(anim.bgColor, shape).clip(shape)
}

private fun buildInteractiveFlags(
    modality: AvalonInputModality,
    isFocused: Boolean,
    isItemHovered: Boolean,
    isItemPressed: Boolean,
    tvPressed: Boolean
): InteractiveFlags {
    val isMouseHovered = isItemHovered && modality == AvalonInputModality.Pointer
    val isKeyboardFocused = isFocused && modality == AvalonInputModality.Keyboard
    val isTvActive = (isFocused || isItemHovered) && modality == AvalonInputModality.TvDpad
    return InteractiveFlags(
        modality = modality,
        isMouseHovered = isMouseHovered,
        isKeyboardFocused = isKeyboardFocused,
        isTvActive = isTvActive,
        isPressed = isItemPressed || tvPressed,
        isActive = isMouseHovered || isKeyboardFocused || isTvActive
    )
}

private fun resolveTargetScale(
    flags: InteractiveFlags,
    role: AvalonInteractiveRole,
    maxDimensionPx: Float,
    density: Density
): Float = when {
    flags.isPressed && flags.modality == AvalonInputModality.TvDpad ->
        computePressScale(maxDimensionPx, density, isTv = true, fallback = TV_PRESS_SCALE)
    flags.isPressed && role == AvalonInteractiveRole.Row -> 1.0f
    flags.isPressed && role == AvalonInteractiveRole.Card ->
        computePressScale(maxDimensionPx, density, isTv = false, fallback = CARD_POINTER_PRESS_SCALE)
    flags.isPressed ->
        computePressScale(maxDimensionPx, density, isTv = false, fallback = POINTER_PRESS_SCALE)
    flags.isTvActive -> computeHoverScale(maxDimensionPx, density, role)
    else -> 1.0f
}

private fun computeHoverScale(maxDimensionPx: Float, density: Density, role: AvalonInteractiveRole): Float =
    if (maxDimensionPx <= 0f) {
        role.tvScale
    } else {
        val growDp = if (role.isMediaCard) MEDIA_GROW_DP.dp else GROW_DP.dp
        val growPx = with(density) { growDp.toPx() }
        minOf(1f + (growPx / maxDimensionPx), role.tvScale)
    }

private fun computePressScale(
    maxDimensionPx: Float,
    density: Density,
    isTv: Boolean,
    fallback: Float
): Float = if (maxDimensionPx <= 0f) {
    fallback
} else {
    val shrinkDp = if (isTv) TV_SHRINK_DP.dp else WEB_SHRINK_DP.dp
    val shrinkPx = with(density) { shrinkDp.toPx() }
    val minScale = if (isTv) TV_MIN_PRESS_SCALE else WEB_MIN_PRESS_SCALE
    (1f - (shrinkPx / maxDimensionPx)).coerceIn(minScale, MAX_PRESS_SCALE)
}

private fun resolveTargetBorder(
    flags: InteractiveFlags,
    role: AvalonInteractiveRole,
    baseBorder: BorderStroke?,
    colors: AvalonColors,
    elevation: AvalonElevation,
    showFocusRing: Boolean
): Pair<Dp, Color> = when {
    showFocusRing && (flags.isTvActive || flags.isKeyboardFocused) -> elevation.focusBorderWidth to colors.borderFocus
    flags.isMouseHovered && role.isMediaCard -> elevation.borderWidth to colors.borderStrong
    flags.isMouseHovered && baseBorder != null -> baseBorder.width to colors.borderStrong
    baseBorder != null -> baseBorder.width to colors.borderSubtle
    else -> 0.dp to Color.Transparent
}

private fun resolveTargetBgColor(
    flags: InteractiveFlags,
    role: AvalonInteractiveRole,
    surfaceColors: AvalonSurfaceColors,
    colors: AvalonColors
): Color {
    val hoverBg = resolveHoverBg(role, surfaceColors, colors)
    val defaultBg = resolveDefaultBg(surfaceColors.default, hoverBg)
    return when {
        flags.isPressed && surfaceColors.pressed != Color.Unspecified -> surfaceColors.pressed
        flags.isMouseHovered -> hoverBg
        else -> defaultBg
    }
}

private fun resolveHoverBg(
    role: AvalonInteractiveRole,
    surfaceColors: AvalonSurfaceColors,
    colors: AvalonColors
): Color = when {
    surfaceColors.hover != Color.Unspecified -> surfaceColors.hover
    role == AvalonInteractiveRole.Row -> colors.bgElevated
    role == AvalonInteractiveRole.Card -> colors.bgOverlay
    else -> colors.stateLayerHover
}

private fun resolveDefaultBg(rawDefault: Color, hoverBg: Color): Color {
    val isTransparent = rawDefault == Color.Transparent ||
        rawDefault == Color.Unspecified ||
        rawDefault.alpha == 0f
    return if (isTransparent) hoverBg.copy(alpha = 0f) else rawDefault
}
