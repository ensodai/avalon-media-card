package org.ensodai.avalonmediacard.designsystem.interaction

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlin.time.Duration.Companion.milliseconds

enum class AvalonInputModality {
    Pointer,
    Keyboard,
    TvDpad,
    Touch
}

enum class AvalonInteractiveRole(
    val tvScale: Float,
    val isMediaCard: Boolean = false
) {
    Control(tvScale = 1.06f),
    PrimaryCta(tvScale = 1.06f),
    NavItem(tvScale = 1.04f),
    Tab(tvScale = 1.04f),
    Card(tvScale = 1.04f),
    Row(tvScale = 1.02f),
    MediaWide(tvScale = 1.12f, isMediaCard = true),
    MediaPoster(tvScale = 1.14f, isMediaCard = true)
}

@Immutable
data class AvalonSurfaceColors(
    val default: Color = Color.Transparent,
    val hover: Color = Color.Unspecified,
    val pressed: Color = Color.Unspecified
)

@Stable
class AvalonInputModalityState(initial: AvalonInputModality) {
    var modality: AvalonInputModality by mutableStateOf(initial)
        internal set
}

val LocalAvalonInputModalityState = staticCompositionLocalOf {
    AvalonInputModalityState(AvalonInputModality.Pointer)
}

@Composable
fun AvalonInputModalityProvider(
    isTv: Boolean,
    content: @Composable () -> Unit
) {
    val state = remember(isTv) {
        AvalonInputModalityState(if (isTv) AvalonInputModality.TvDpad else AvalonInputModality.Pointer)
    }

    CompositionLocalProvider(LocalAvalonInputModalityState provides state) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .trackKeyboardModality(isTv, state)
                .trackPointerModality(isTv, state)
        ) {
            content()
        }
    }
}

private fun Modifier.trackKeyboardModality(
    isTv: Boolean,
    state: AvalonInputModalityState
): Modifier = onPreviewKeyEvent { event ->
    val switchToKeyboard = !isTv &&
        event.type == KeyEventType.KeyDown &&
        event.key.isAvalonNavigationKey()
    if (switchToKeyboard && state.modality != AvalonInputModality.Keyboard) {
        state.modality = AvalonInputModality.Keyboard
    }
    false
}

private fun Modifier.trackPointerModality(
    isTv: Boolean,
    state: AvalonInputModalityState
): Modifier = if (isTv) {
    this
} else {
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                updateModalityFromPointer(awaitPointerEvent(PointerEventPass.Initial), state)
            }
        }
    }
}

private fun updateModalityFromPointer(event: PointerEvent, state: AvalonInputModalityState) {
    val pointerType = event.changes.firstOrNull()?.type
    val isTouchPress = event.type == PointerEventType.Press && pointerType == PointerType.Touch
    val isMouseInteraction = pointerType == PointerType.Mouse && (
        event.type == PointerEventType.Press ||
            (event.type == PointerEventType.Move && state.modality == AvalonInputModality.Touch)
        )

    when {
        isTouchPress -> state.modality = AvalonInputModality.Touch
        isMouseInteraction -> state.modality = AvalonInputModality.Pointer
    }
}

private fun Key.isAvalonNavigationKey(): Boolean = when (this) {
    Key.Tab, Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight,
    Key.MoveHome, Key.MoveEnd, Key.PageUp, Key.PageDown -> true
    else -> false
}

internal fun handleActivationKeyEvent(
    event: KeyEvent,
    enabled: Boolean,
    onClick: (() -> Unit)?,
    tvPressEvents: MutableSharedFlow<Boolean>
): Boolean {
    val isActivation = event.key == Key.DirectionCenter ||
        event.key == Key.Enter ||
        event.key == Key.NumPadEnter
    if (!enabled || onClick == null || !isActivation) return false
    return when (event.type) {
        KeyEventType.KeyDown -> {
            tvPressEvents.tryEmit(true)
            true
        }
        KeyEventType.KeyUp -> {
            tvPressEvents.tryEmit(false)
            onClick()
            true
        }
        else -> false
    }
}

@Composable
internal fun ObserveTvPressEvents(
    tvPressEvents: MutableSharedFlow<Boolean>,
    releaseDelayMs: Int,
    onPressedChange: (Boolean) -> Unit
) {
    LaunchedEffect(tvPressEvents) {
        tvPressEvents.collectLatest { pressed ->
            if (!pressed) delay(releaseDelayMs.milliseconds)
            onPressedChange(pressed)
        }
    }
}

internal fun resolveEffectiveModality(isTv: Boolean, currentModality: AvalonInputModality): AvalonInputModality =
    if (isTv) AvalonInputModality.TvDpad else currentModality
