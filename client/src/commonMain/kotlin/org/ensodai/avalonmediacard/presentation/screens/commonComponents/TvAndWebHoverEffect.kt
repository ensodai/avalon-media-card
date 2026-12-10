package org.ensodai.avalonmediacard.presentation.screens.commonComponents

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlin.time.Duration.Companion.milliseconds

private const val DEFAULT_SCALE_TARGET = 1.08f
private const val WEB_HOVER_SCALE_WHEN_LARGE = 1.02f
private const val DEFAULT_ACTIVE_BORDER_DP = 2
private const val TV_PRESS_BUFFER_CAPACITY = 10
private const val TV_PRESS_RELEASE_MS = 100L
private const val PRESS_SCALE_ANIM_MS = 50
private const val BG_COLOR_ANIM_MS = 120
private const val CAMERA_DISTANCE_MULTIPLIER = 12f

private class HoverMutableStates(
    val maxDimensionPx: MutableState<Float>,
    val isHovered: MutableState<Boolean>,
    val isFocused: MutableState<Boolean>,
    val tvPressed: MutableState<Boolean>,
    val componentSize: MutableState<IntSize>,
    val targetRotationX: MutableState<Float>,
    val targetRotationY: MutableState<Float>,
    val interactionSource: MutableInteractionSource,
    val tvPressEvents: MutableSharedFlow<Boolean>
)

private class HoverAnimatedStyle(
    val isActive: Boolean,
    val scale: Float,
    val rotationX: Float,
    val rotationY: Float,
    val borderWidth: Dp,
    val borderColor: Color,
    val bgColor: Color
)

@Suppress("LongParameterList")
fun Modifier.tvAndWebHoverEffect(
    scaleTarget: Float = DEFAULT_SCALE_TARGET,
    webHoverScale: Float = if (scaleTarget > 1.0f) WEB_HOVER_SCALE_WHEN_LARGE else 1.0f,
    activeBorderWidth: Dp = DEFAULT_ACTIVE_BORDER_DP.dp,
    activeBorderColor: Color = Color.White,
    webHoverBorderWidth: Dp? = null,
    webHoverBorderColor: Color? = null,
    defaultBorderWidth: Dp = 0.dp,
    defaultBorderColor: Color = Color.Transparent,
    defaultBgColor: Color = Color.Transparent,
    hoverBgColor: Color? = null,
    shape: Shape,
    clickEnabled: Boolean = true,
    focusEnabled: Boolean = true,
    tiltEnabled: Boolean = false,
    onClick: (() -> Unit)? = null,
    onStateChange: ((isActive: Boolean) -> Unit)? = null
): Modifier = composed {
    val density = LocalDensity.current
    val states = rememberHoverMutableStates()
    val style = rememberHoverAnimatedStyle(
        states, density, scaleTarget, webHoverScale, activeBorderWidth, activeBorderColor,
        webHoverBorderWidth, webHoverBorderColor, defaultBorderWidth, defaultBorderColor,
        defaultBgColor, hoverBgColor, onStateChange
    )

    this
        .onSizeChanged { size ->
            states.componentSize.value = size
            states.maxDimensionPx.value = maxOf(size.width, size.height).toFloat()
        }
        .zIndex(if (style.isActive) 1f else 0f)
        .applyHoverFocusAndClick(
            focusEnabled, clickEnabled, states.interactionSource, states.tvPressEvents,
            onFocusChanged = { states.isFocused.value = it },
            onClick = onClick
        )
        .applyHoverPointerTilt(
            tiltEnabled,
            componentSizeProvider = { states.componentSize.value },
            maxDimensionPxProvider = { states.maxDimensionPx.value },
            onHoverChange = { states.isHovered.value = it },
            onRotationChange = { rx, ry ->
                states.targetRotationX.value = rx
                states.targetRotationY.value = ry
            }
        )
        .graphicsLayer {
            scaleX = style.scale
            scaleY = style.scale
            rotationX = style.rotationX
            rotationY = style.rotationY
            cameraDistance = CAMERA_DISTANCE_MULTIPLIER * density.density
        }
        .applyHoverDecorations(style.borderWidth, style.borderColor, style.bgColor, shape)
}

@Composable
private fun rememberHoverMutableStates(): HoverMutableStates {
    val interactionSource = remember { MutableInteractionSource() }
    val tvPressEvents = remember { MutableSharedFlow<Boolean>(extraBufferCapacity = TV_PRESS_BUFFER_CAPACITY) }
    val tvPressed = remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        tvPressEvents.collectLatest { pressed ->
            if (pressed) {
                tvPressed.value = true
            } else {
                delay(TV_PRESS_RELEASE_MS.milliseconds)
                tvPressed.value = false
            }
        }
    }

    return HoverMutableStates(
        maxDimensionPx = remember { mutableStateOf(0f) },
        isHovered = remember { mutableStateOf(false) },
        isFocused = remember { mutableStateOf(false) },
        tvPressed = tvPressed,
        componentSize = remember { mutableStateOf(IntSize.Zero) },
        targetRotationX = remember { mutableStateOf(0f) },
        targetRotationY = remember { mutableStateOf(0f) },
        interactionSource = interactionSource,
        tvPressEvents = tvPressEvents
    )
}

@Suppress("LongParameterList")
@Composable
private fun rememberHoverAnimatedStyle(
    states: HoverMutableStates,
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
    hoverBgColor: Color?,
    onStateChange: ((Boolean) -> Unit)?
): HoverAnimatedStyle {
    val isTv = LocalDeviceTarget.current.isTv
    val isItemPressed by states.interactionSource.collectIsPressedAsState()
    val isItemHovered by states.interactionSource.collectIsHoveredAsState()
    val flags = computeHoverInteractionFlags(
        isTv, states.isHovered.value, isItemHovered, states.isFocused.value, isItemPressed, states.tvPressed.value
    )
    LaunchedEffect(flags.isActive) { onStateChange?.invoke(flags.isActive) }
    val targets = resolveHoverVisualTargets(
        flags, isTv, states.maxDimensionPx.value, density, scaleTarget, webHoverScale,
        activeBorderWidth, activeBorderColor, webHoverBorderWidth, webHoverBorderColor,
        defaultBorderWidth, defaultBorderColor, defaultBgColor, hoverBgColor
    )
    val scale by animateFloatAsState(
        targets.scale, if (flags.isPressed) tween(PRESS_SCALE_ANIM_MS) else spring(), label = "hover_scale"
    )
    val rotX by animateFloatAsState(states.targetRotationX.value, label = "rotX")
    val rotY by animateFloatAsState(states.targetRotationY.value, label = "rotY")
    val borderW by animateDpAsState(targets.borderWidth, label = "hover_border_width")
    val borderC by animateColorAsState(targets.borderColor, label = "hover_border_color")
    val bgC by animateColorAsState(targets.bgColor, tween(BG_COLOR_ANIM_MS), label = "hover_bg_color")
    return HoverAnimatedStyle(flags.isActive, scale, rotX, rotY, borderW, borderC, bgC)
}

private fun Modifier.applyHoverDecorations(
    borderWidth: Dp,
    borderColor: Color,
    bgColor: Color,
    shape: Shape
): Modifier = this
    .then(
        if (borderWidth > 0.dp && borderColor != Color.Transparent) {
            Modifier.border(borderWidth, borderColor, shape)
        } else {
            Modifier
        }
    )
    .then(if (bgColor != Color.Transparent) Modifier.background(bgColor, shape) else Modifier)
    .clip(shape)
