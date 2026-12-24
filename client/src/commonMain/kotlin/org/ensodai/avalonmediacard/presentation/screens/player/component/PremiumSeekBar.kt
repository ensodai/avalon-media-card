package org.ensodai.avalonmediacard.presentation.screens.player.component

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget

private const val INACTIVE_ALPHA = 0.7f

private class SeekBarInteractionState(
    var isTv: Boolean,
    var currentTime: Double,
    var duration: Double,
    var bufferTime: Double,
    var onSeek: (Double) -> Unit
) {
    var isDragging by mutableStateOf(false)
    var dragProgress by mutableFloatStateOf(0f)
    var hoverProgress by mutableFloatStateOf(-1f)
    var isFocused by mutableStateOf(false)
    var pendingSeekTime by mutableStateOf<Double?>(null)
}

@Composable
fun PremiumSeekBar(
    currentTime: Double,
    duration: Double,
    bufferTime: Double = 0.0,
    onSeek: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val isTv = LocalDeviceTarget.current.isTv
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val state = remember {
        SeekBarInteractionState(isTv, currentTime, duration, bufferTime, onSeek)
    }.apply {
        this.isTv = isTv
        this.currentTime = currentTime
        this.duration = duration
        this.bufferTime = bufferTime
        this.onSeek = onSeek
    }

    BoxWithConstraints(modifier = modifier) {
        val widthPx = constraints.maxWidth.toFloat()
        SeekBarInteractiveCanvas(
            state = state,
            interactionSource = interactionSource,
            isHovered = isHovered
        )
        val isDpadSeeking = state.isFocused && state.pendingSeekTime != null
        val isActive = isHovered || state.isDragging || state.isFocused
        val pendingProgress = state.pendingSeekTime?.let { computeFraction(it, duration) }
        SeekBarTooltip(
            tooltipProgress = resolveTooltipProgress(state, isDpadSeeking, pendingProgress, isActive),
            tooltipTime = resolveTooltipTime(state, isDpadSeeking, isActive),
            duration = duration,
            widthPx = widthPx
        )
    }
}

@Composable
private fun SeekBarInteractiveCanvas(
    state: SeekBarInteractionState,
    interactionSource: MutableInteractionSource,
    isHovered: Boolean
) {
    val isDpadSeeking = state.isFocused && state.pendingSeekTime != null
    val isActive = isHovered || state.isDragging || state.isFocused
    val seekColors = rememberSeekBarColors()
    val trackHeight by animateDpAsState(if (isActive) 6.dp else 3.dp)
    val thumbRadius by animateDpAsState(resolveThumbRadiusDp(isDpadSeeking, state.isFocused, isActive))
    val activeAlpha by animateFloatAsState(if (isActive) 1f else INACTIVE_ALPHA)
    val drawConfig = buildDrawConfig(state, trackHeight, thumbRadius, activeAlpha, isActive)

    Canvas(
        modifier = buildSeekBarCanvasModifier(state, interactionSource)
    ) {
        drawSeekBarTracks(config = drawConfig, colors = seekColors)
    }
}

private fun buildSeekBarCanvasModifier(
    state: SeekBarInteractionState,
    interactionSource: MutableInteractionSource
): Modifier = Modifier
    .fillMaxWidth()
    .height(24.dp)
    .hoverable(interactionSource)
    .pointerHoverIcon(PointerIcon.Hand)
    .onFocusChanged { focusState ->
        val newFocused = focusState.isFocused || focusState.hasFocus
        if (!newFocused && state.isFocused) state.pendingSeekTime = null
        state.isFocused = newFocused
    }
    .focusable()
    .onPreviewKeyEvent {
        handleSeekBarKeyEvent(
            event = it,
            config = SeekBarKeyConfig(
                isTv = state.isTv,
                currentTime = state.currentTime,
                duration = state.duration,
                pendingSeekTime = state.pendingSeekTime,
                onPendingSeekChange = { next -> state.pendingSeekTime = next },
                onSeek = state.onSeek
            )
        )
    }
    .seekBarHoverTracking { state.hoverProgress = it }
    .seekBarDragTracking(
        duration = state.duration,
        onDragStart = { start -> state.isDragging = true; state.dragProgress = start },
        onDragMove = { move -> state.dragProgress = move },
        onDragEnd = { state.isDragging = false; state.onSeek(state.dragProgress.toDouble() * state.duration) }
    )

private fun buildDrawConfig(
    state: SeekBarInteractionState,
    trackHeight: androidx.compose.ui.unit.Dp,
    thumbRadius: androidx.compose.ui.unit.Dp,
    activeAlpha: Float,
    isActive: Boolean
): SeekBarDrawConfig {
    val progress = computeFraction(state.currentTime, state.duration)
    val bufferProgress = if (state.duration > 0.0) {
        (state.bufferTime / state.duration).toFloat().coerceIn(progress, 1f)
    } else {
        0f
    }
    val pendingProgress = state.pendingSeekTime?.let { computeFraction(it, state.duration) }
    val drawProgress = when {
        state.isDragging -> state.dragProgress
        pendingProgress != null -> pendingProgress
        else -> progress
    }
    return SeekBarDrawConfig(
        trackHeight = trackHeight,
        thumbRadius = thumbRadius,
        activeAlpha = activeAlpha,
        bufferProgress = bufferProgress,
        hoverProgress = state.hoverProgress,
        currentDrawProgress = drawProgress,
        isActive = isActive,
        isDragging = state.isDragging,
        isFocused = state.isFocused
    )
}

private fun resolveThumbRadiusDp(
    isDpadSeeking: Boolean,
    isFocused: Boolean,
    isActive: Boolean
) = when {
    isDpadSeeking -> 10.dp
    isFocused -> 9.dp
    isActive -> 8.dp
    else -> 0.dp
}

private fun computeFraction(value: Double, duration: Double): Float =
    if (duration > 0.0) (value / duration).toFloat().coerceIn(0f, 1f) else 0f

private fun resolveTooltipProgress(
    state: SeekBarInteractionState,
    isDpadSeeking: Boolean,
    pendingProgress: Float?,
    isActive: Boolean
): Float? = when {
    state.isDragging -> state.dragProgress
    isDpadSeeking -> pendingProgress
    isActive && state.hoverProgress >= 0f -> state.hoverProgress
    else -> null
}

private fun resolveTooltipTime(
    state: SeekBarInteractionState,
    isDpadSeeking: Boolean,
    isActive: Boolean
): Double? = when {
    state.isDragging -> (state.dragProgress * state.duration).coerceIn(0.0, state.duration)
    isDpadSeeking -> state.pendingSeekTime
    isActive && state.hoverProgress >= 0f -> (state.hoverProgress * state.duration).coerceIn(0.0, state.duration)
    else -> null
}
