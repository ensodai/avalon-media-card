package org.ensodai.avalonmediacard.presentation.screens.player.component.pc

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.player_volume
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Volume1
import com.composables.icons.lucide.Volume2
import com.composables.icons.lucide.VolumeX
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.jetbrains.compose.resources.stringResource

private const val SLIDER_ANIM_MS = 200
private const val LOW_VOLUME_THRESHOLD = 0.5
private const val TRACK_INACTIVE_ALPHA = 0.3f

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun VolumeControl(
    volume: Double,
    isMuted: Boolean,
    onVolumeChange: (Double) -> Unit,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isHovered by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    val isExpanded = isHovered || isDragging
    val sliderWidth by animateDpAsState(
        targetValue = if (isExpanded) 80.dp else 0.dp,
        animationSpec = tween(durationMillis = SLIDER_ANIM_MS)
    )
    val sliderAlpha by animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0f,
        animationSpec = tween(durationMillis = SLIDER_ANIM_MS)
    )
    val currentVolume = if (isMuted) 0.0 else volume.coerceIn(0.0, 1.0)
    val currentOnVolumeChange by rememberUpdatedState(onVolumeChange)
    val currentOnToggleMute by rememberUpdatedState(onToggleMute)
    val currentIsMuted by rememberUpdatedState(isMuted)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.pointerHoverState { isHovered = it }
    ) {
        VolumeMuteIconButton(
            isMuted = isMuted,
            currentVolume = currentVolume,
            onToggleMute = { currentOnToggleMute() }
        )
        if (sliderWidth > 0.dp) {
            VolumeSliderTrack(
                sliderWidth = sliderWidth,
                sliderAlpha = sliderAlpha,
                currentVolume = currentVolume,
                onDragStateChanged = { isDragging = it },
                onVolumeSelected = { nextVol ->
                    applyVolumeSelection(nextVol, currentIsMuted, currentOnToggleMute, currentOnVolumeChange)
                }
            )
        }
    }
}

private fun applyVolumeSelection(
    nextVol: Double,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onVolumeChange: (Double) -> Unit
) {
    if (isMuted && nextVol > 0.0) onToggleMute()
    onVolumeChange(nextVol)
}

@Composable
private fun VolumeMuteIconButton(
    isMuted: Boolean,
    currentVolume: Double,
    onToggleMute: () -> Unit
) {
    val icon = when {
        isMuted || currentVolume == 0.0 -> Lucide.VolumeX
        currentVolume < LOW_VOLUME_THRESHOLD -> Lucide.Volume1
        else -> Lucide.Volume2
    }
    Box(
        modifier = Modifier
            .size(36.dp)
            .avalonInteractive(
                role = AvalonInteractiveRole.Control,
                shape = CircleShape,
                onClick = onToggleMute
            )
            .clip(CircleShape),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = icon,
            contentDescription = stringResource(Res.string.player_volume),
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun VolumeSliderTrack(
    sliderWidth: Dp,
    sliderAlpha: Float,
    currentVolume: Double,
    onDragStateChanged: (Boolean) -> Unit,
    onVolumeSelected: (Double) -> Unit
) {
    Box(
        modifier = Modifier
            .width(sliderWidth)
            .height(36.dp)
            .clipToBounds()
            .graphicsLayer { alpha = sliderAlpha }
            .padding(end = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerHoverIcon(PointerIcon.Hand)
                .volumeDragInput(
                    onDragStateChanged = onDragStateChanged,
                    onVolumeSelected = onVolumeSelected
                )
        ) {
            drawVolumeBar(currentVolume = currentVolume)
        }
    }
}

private fun Modifier.pointerHoverState(onHoverChange: (Boolean) -> Unit): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            when (event.type) {
                PointerEventType.Enter -> onHoverChange(true)
                PointerEventType.Exit -> onHoverChange(false)
            }
        }
    }
}

private fun Modifier.volumeDragInput(
    onDragStateChanged: (Boolean) -> Unit,
    onVolumeSelected: (Double) -> Unit
): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val down = awaitFirstDown(requireUnconsumed = false)
            onDragStateChanged(true)
            emitVolumeAtX(down.position.x, size.width.toFloat(), onVolumeSelected)
            trackVolumeDragPointer(down.id, onVolumeSelected)
            onDragStateChanged(false)
        }
    }
}

private suspend fun AwaitPointerEventScope.trackVolumeDragPointer(
    pointerId: PointerId,
    onVolumeSelected: (Double) -> Unit
) {
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == pointerId } ?: return
        if (!change.pressed) return
        emitVolumeAtX(change.position.x, size.width.toFloat(), onVolumeSelected)
        change.consume()
    }
}

private fun emitVolumeAtX(x: Float, width: Float, onVolumeSelected: (Double) -> Unit) {
    if (width > 0f) {
        onVolumeSelected((x / width).toDouble().coerceIn(0.0, 1.0))
    }
}

private fun DrawScope.drawVolumeBar(currentVolume: Double) {
    val trackH = 4.dp.toPx()
    val cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
    val topY = (size.height - trackH) / 2f
    val fillWidth = size.width * currentVolume.toFloat()

    drawRoundRect(
        color = Color.White.copy(alpha = TRACK_INACTIVE_ALPHA),
        topLeft = Offset(0f, topY),
        size = Size(size.width, trackH),
        cornerRadius = cornerRadius
    )
    if (fillWidth > 0f) {
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(0f, topY),
            size = Size(fillWidth, trackH),
            cornerRadius = cornerRadius
        )
    }
    drawCircle(
        color = Color.White,
        radius = 6.dp.toPx(),
        center = Offset(fillWidth, size.height / 2f)
    )
}
