package org.ensodai.avalonmediacard.presentation.screens.player.component.pc

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import org.ensodai.avalonmediacard.core.PlaybackController
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions
import kotlin.math.abs

private const val MIN_POINTER_MOVE_DELTA_PX = 1f

@Composable
fun PlayerInputHandler(
    actions: PlayerActions,
    controller: PlaybackController,
    isFullscreen: Boolean,
    showUiOverlay: Boolean = true,
    isChatInputFocused: Boolean = false,
    onFullscreenToggle: () -> Unit,
    onMouseMoved: (x: Float, y: Float) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    LaunchedEffect(Unit, showUiOverlay) {
        if (!isChatInputFocused) {
            val _ = focusRequester.safeRequestFocus()
        }
    }

    Box(
        modifier = modifier
            .focusRequester(focusRequester)
            .focusable()
            .onKeyEvent { event ->
                handlePlayerInputKeyEvent(
                    event,
                    controller,
                    actions,
                    isFullscreen,
                    isChatInputFocused,
                    onFullscreenToggle
                )
            }
            .playerPointerTracker(focusRequester = focusRequester, onMouseMoved = onMouseMoved)
    ) {
        content()
    }
}

private fun Modifier.playerPointerTracker(
    focusRequester: FocusRequester,
    onMouseMoved: (x: Float, y: Float) -> Unit
): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        var lastX = Float.NaN
        var lastY = Float.NaN
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type == PointerEventType.Move) {
                val position = event.changes.first().position
                val isFirstMove = lastX.isNaN() || lastY.isNaN()
                val hasMoved = isFirstMove ||
                    abs(position.x - lastX) >= MIN_POINTER_MOVE_DELTA_PX ||
                    abs(position.y - lastY) >= MIN_POINTER_MOVE_DELTA_PX
                if (hasMoved) {
                    lastX = position.x
                    lastY = position.y
                    onMouseMoved(position.x, position.y)
                }
            } else if (event.type == PointerEventType.Press) {
                val position = event.changes.first().position
                lastX = position.x
                lastY = position.y
                onMouseMoved(position.x, position.y)
                val _ = focusRequester.safeRequestFocus()
            }
        }
    }
}
