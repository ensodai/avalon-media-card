package org.ensodai.avalonmediacard.presentation.screens.commonComponents

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.flow.MutableSharedFlow

private const val DEFAULT_MAX_ROTATION = 10f
private const val TILT_REFERENCE_SIZE_PX = 300f
private const val TILT_MIN_ROTATION = 1.5f

@Suppress("LongParameterList")
internal fun Modifier.applyHoverFocusAndClick(
    focusEnabled: Boolean,
    clickEnabled: Boolean,
    interactionSource: MutableInteractionSource,
    tvPressEvents: MutableSharedFlow<Boolean>,
    onFocusChanged: (Boolean) -> Unit,
    onClick: (() -> Unit)?
): Modifier {
    val clickableMod = if (clickEnabled && onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = true,
            onClick = onClick
        )
    } else {
        Modifier
    }
    return this
        .onFocusChanged { onFocusChanged(it.isFocused || it.hasFocus) }
        .onPreviewKeyEvent { event ->
            handleHoverKeyEvent(event, focusEnabled, clickEnabled, tvPressEvents, onClick)
        }
        .focusable(enabled = focusEnabled)
        .pointerHoverIcon(
            if (onClick != null && clickEnabled) PointerIcon.Hand else PointerIcon.Default,
            overrideDescendants = onClick != null && clickEnabled
        )
        .then(clickableMod)
        .hoverable(interactionSource = interactionSource, enabled = clickEnabled || focusEnabled)
        .focusProperties { canFocus = focusEnabled }
}

private fun handleHoverKeyEvent(
    event: KeyEvent,
    focusEnabled: Boolean,
    clickEnabled: Boolean,
    tvPressEvents: MutableSharedFlow<Boolean>,
    onClick: (() -> Unit)?
): Boolean {
    val isSelectKey = event.key == Key.DirectionCenter ||
        event.key == Key.Enter ||
        event.key == Key.NumPadEnter
    if (!focusEnabled || !clickEnabled || !isSelectKey) return false
    return when (event.type) {
        KeyEventType.KeyDown -> {
            tvPressEvents.tryEmit(true)
            true
        }
        KeyEventType.KeyUp -> {
            tvPressEvents.tryEmit(false)
            onClick?.invoke()
            true
        }
        else -> false
    }
}

internal fun Modifier.applyHoverPointerTilt(
    tiltEnabled: Boolean,
    componentSizeProvider: () -> IntSize,
    maxDimensionPxProvider: () -> Float,
    onHoverChange: (Boolean) -> Unit,
    onRotationChange: (Float, Float) -> Unit
): Modifier = pointerInput(tiltEnabled) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            when (event.type) {
                PointerEventType.Enter -> onHoverChange(true)
                PointerEventType.Move -> {
                    onHoverChange(true)
                    val size = componentSizeProvider()
                    val pos = event.changes.firstOrNull()?.position
                    val hasValidSize = size.width > 0 && size.height > 0
                    val canTilt = tiltEnabled && hasValidSize
                    if (canTilt && pos != null) {
                        val (rx, ry) = computePointerTiltRotation(pos, size, maxDimensionPxProvider())
                        onRotationChange(rx, ry)
                    }
                }
                PointerEventType.Exit -> {
                    onHoverChange(false)
                    onRotationChange(0f, 0f)
                }
            }
        }
    }
}

private fun computePointerTiltRotation(pos: Offset, size: IntSize, maxDim: Float): Pair<Float, Float> {
    val nx = (pos.x / size.width) * 2f - 1f
    val ny = (pos.y / size.height) * 2f - 1f
    val maxRot = if (maxDim <= 0f) {
        DEFAULT_MAX_ROTATION
    } else {
        (TILT_REFERENCE_SIZE_PX / maxDim * DEFAULT_MAX_ROTATION)
            .coerceIn(TILT_MIN_ROTATION, DEFAULT_MAX_ROTATION)
    }
    return (-ny * maxRot) to (nx * maxRot)
}
