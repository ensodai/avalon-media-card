package org.ensodai.avalonmediacard.presentation.screens.player.component.pc

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import org.ensodai.avalonmediacard.core.PlaybackController
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState
import kotlin.math.abs

private const val MIN_POINTER_MOVE_DELTA_PX = 1f

@Composable
fun PlayerInputHandler(
    state: PlayerViewState,
    actions: PlayerActions,
    controller: PlaybackController,
    showUiOverlay: Boolean = true,
    onFullscreenToggle: () -> Unit,
    onMouseMoved: (x: Float, y: Float) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val isChatInputFocused = state.chatState.isInputFocused
    LaunchedEffect(Unit, showUiOverlay) {
        if (!isChatInputFocused) {
            focusRequester.safeRequestFocus().let { }
        }
    }

    Box(
        modifier = modifier
            .onPreviewKeyEvent { event ->
                handlePlayerInputKeyEvent(
                    event = event,
                    state = state,
                    controller = controller,
                    actions = actions,
                    onFullscreenToggle = onFullscreenToggle
                )
            }
            .focusRequester(focusRequester)
            .focusable()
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
        var lastPosition = Offset.Unspecified
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            lastPosition = processPointerEvent(event, lastPosition, focusRequester, onMouseMoved)
        }
    }
}

private fun processPointerEvent(
    event: PointerEvent,
    lastPosition: Offset,
    focusRequester: FocusRequester,
    onMouseMoved: (x: Float, y: Float) -> Unit
): Offset {
    val position = event.changes.firstOrNull()?.position ?: return lastPosition
    return when (event.type) {
        PointerEventType.Move -> handlePointerMove(position, lastPosition, onMouseMoved)
        PointerEventType.Press -> {
            onMouseMoved(position.x, position.y)
            focusRequester.safeRequestFocus().let { }
            position
        }
        else -> lastPosition
    }
}

private fun handlePointerMove(
    position: Offset,
    lastPosition: Offset,
    onMouseMoved: (x: Float, y: Float) -> Unit
): Offset {
    val isFirstMove = lastPosition == Offset.Unspecified
    val hasMoved = isFirstMove ||
        abs(position.x - lastPosition.x) >= MIN_POINTER_MOVE_DELTA_PX ||
        abs(position.y - lastPosition.y) >= MIN_POINTER_MOVE_DELTA_PX
    if (!hasMoved) return lastPosition
    onMouseMoved(position.x, position.y)
    return position
}
