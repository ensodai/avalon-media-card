package org.ensodai.avalonmediacard.presentation.screens.player.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.player.component.pc.formatTime

private const val TV_SEEK_MIN_STEP_SEC = 10.0
private const val TV_SEEK_STEP_FRACTION = 0.005
private const val DESKTOP_SEEK_STEP_SEC = 5.0
private const val THUMB_INNER_RADIUS_RATIO = 0.45f
private const val BUFFER_ALPHA = 0.35f

internal class SeekBarColors(
    val primaryColor: Color,
    val trackInactiveColor: Color,
    val bufferColor: Color,
    val hoverPreviewColor: Color,
    val focusedThumbInnerColor: Color
)

internal class SeekBarKeyConfig(
    val isTv: Boolean,
    val currentTime: Double,
    val duration: Double,
    val pendingSeekTime: Double?,
    val onPendingSeekChange: (Double?) -> Unit,
    val onSeek: (Double) -> Unit
)

internal class SeekBarDrawConfig(
    val trackHeight: Dp,
    val thumbRadius: Dp,
    val activeAlpha: Float,
    val bufferProgress: Float,
    val hoverProgress: Float,
    val currentDrawProgress: Float,
    val isActive: Boolean,
    val isDragging: Boolean,
    val isFocused: Boolean
)

@Composable
internal fun rememberSeekBarColors(): SeekBarColors {
    val colors = AvalonTheme.colors
    return SeekBarColors(
        primaryColor = colors.accentPrimary,
        trackInactiveColor = colors.chartTrack,
        bufferColor = colors.textMuted.copy(alpha = BUFFER_ALPHA),
        hoverPreviewColor = colors.borderStrong,
        focusedThumbInnerColor = colors.bgCanvas
    )
}

internal fun handleSeekBarKeyEvent(event: KeyEvent, config: SeekBarKeyConfig): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    return when (event.key) {
        Key.DirectionLeft -> applyDirectionalSeek(deltaSign = -1, config = config)
        Key.DirectionRight -> applyDirectionalSeek(deltaSign = 1, config = config)
        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> confirmPendingSeek(config)
        Key.Back, Key.Escape -> cancelPendingSeek(config)
        else -> false
    }
}

private fun confirmPendingSeek(config: SeekBarKeyConfig): Boolean {
    val pending = config.pendingSeekTime ?: return false
    config.onSeek(pending)
    config.onPendingSeekChange(null)
    return true
}

private fun cancelPendingSeek(config: SeekBarKeyConfig): Boolean {
    val hasPending = config.pendingSeekTime != null
    if (hasPending) config.onPendingSeekChange(null)
    return hasPending
}

private fun applyDirectionalSeek(deltaSign: Int, config: SeekBarKeyConfig): Boolean {
    if (config.duration <= 0.0) return true
    if (config.isTv) {
        val current = config.pendingSeekTime ?: config.currentTime
        val step = maxOf(TV_SEEK_MIN_STEP_SEC, config.duration * TV_SEEK_STEP_FRACTION)
        config.onPendingSeekChange((current + deltaSign * step).coerceIn(0.0, config.duration))
    } else {
        config.onSeek((config.currentTime + deltaSign * DESKTOP_SEEK_STEP_SEC).coerceIn(0.0, config.duration))
    }
    return true
}

internal fun Modifier.seekBarHoverTracking(onHoverProgress: (Float) -> Unit): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            handleSeekBarHoverEvent(awaitPointerEvent(), size.width.toFloat(), onHoverProgress)
        }
    }
}

private fun handleSeekBarHoverEvent(
    event: PointerEvent,
    width: Float,
    onHoverProgress: (Float) -> Unit
) {
    when (event.type) {
        PointerEventType.Move, PointerEventType.Enter -> {
            val change = event.changes.firstOrNull() ?: return
            if (width > 0f) onHoverProgress((change.position.x / width).coerceIn(0f, 1f))
        }
        PointerEventType.Exit -> onHoverProgress(-1f)
    }
}

internal fun Modifier.seekBarDragTracking(
    duration: Double,
    onDragStart: (Float) -> Unit,
    onDragMove: (Float) -> Unit,
    onDragEnd: () -> Unit
): Modifier = pointerInput(duration) {
    if (duration <= 0.0) return@pointerInput
    awaitPointerEventScope {
        while (true) {
            val down = awaitFirstDown()
            val width = size.width.toFloat()
            onDragStart((down.position.x / width).coerceIn(0f, 1f))
            trackSeekBarDragPointer(down.id, width, onDragMove)
            onDragEnd()
        }
    }
}

private suspend fun AwaitPointerEventScope.trackSeekBarDragPointer(
    pointerId: PointerId,
    width: Float,
    onDragMove: (Float) -> Unit
) {
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == pointerId } ?: return
        if (!change.pressed) return
        onDragMove((change.position.x / width).coerceIn(0f, 1f))
        change.consume()
    }
}

internal fun DrawScope.drawSeekBarTracks(config: SeekBarDrawConfig, colors: SeekBarColors) {
    val trackH = config.trackHeight.toPx()
    val topY = (size.height - trackH) / 2f
    val cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)

    drawRoundRect(colors.trackInactiveColor, Offset(0f, topY), Size(size.width, trackH), cornerRadius)
    if (config.bufferProgress > 0f) {
        drawRoundRect(
            colors.bufferColor,
            Offset(0f, topY),
            Size(size.width * config.bufferProgress, trackH),
            cornerRadius
        )
    }
    if (config.isActive && !config.isDragging && config.hoverProgress > config.currentDrawProgress) {
        drawRoundRect(
            colors.hoverPreviewColor,
            Offset(0f, topY),
            Size(size.width * config.hoverProgress, trackH),
            cornerRadius
        )
    }
    drawRoundRect(
        colors.primaryColor.copy(alpha = config.activeAlpha),
        Offset(0f, topY),
        Size(size.width * config.currentDrawProgress, trackH),
        cornerRadius
    )
    drawSeekBarThumb(
        thumbRadiusPx = config.thumbRadius.toPx(),
        center = Offset(size.width * config.currentDrawProgress, size.height / 2f),
        isFocused = config.isFocused,
        colors = colors
    )
}

private fun DrawScope.drawSeekBarThumb(
    thumbRadiusPx: Float,
    center: Offset,
    isFocused: Boolean,
    colors: SeekBarColors
) {
    if (thumbRadiusPx <= 0f) return
    drawCircle(color = colors.primaryColor, radius = thumbRadiusPx, center = center)
    if (isFocused) {
        drawCircle(
            color = colors.focusedThumbInnerColor,
            radius = thumbRadiusPx * THUMB_INNER_RADIUS_RATIO,
            center = center
        )
    }
}

@Composable
internal fun SeekBarTooltip(
    tooltipProgress: Float?,
    tooltipTime: Double?,
    duration: Double,
    widthPx: Float
) {
    if (tooltipProgress == null || tooltipTime == null || duration <= 0.0) return
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    Box(
        modifier = Modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(0, 0) { placeable.place(0, 0) }
            }
            .graphicsLayer {
                val xPos = (tooltipProgress * widthPx) - (size.width / 2f)
                val maxX = (widthPx - size.width).coerceAtLeast(0f)
                translationX = xPos.coerceIn(0f, maxX)
                translationY = -size.height - 6.dp.toPx()
            }
            .background(colors.bgOverlay, shapes.micro)
            .border(1.dp, colors.borderOverlay, shapes.micro)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        AvalonText(
            text = formatTime(tooltipTime),
            color = colors.textPrimary,
            style = AvalonTheme.typography.monoTech
        )
    }
}
