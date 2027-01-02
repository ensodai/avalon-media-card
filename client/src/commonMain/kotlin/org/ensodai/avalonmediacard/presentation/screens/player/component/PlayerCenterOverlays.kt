package org.ensodai.avalonmediacard.presentation.screens.player.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.delay
import org.ensodai.avalonmediacard.core.PlaybackController
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

private const val SEEK_STEP_SECONDS = 10
private const val SEEK_DEBOUNCE_DELAY_MS = 650L
private const val SEEK_HIDE_DELAY_MS = 200L
private const val DOUBLE_TAP_LEFT_BOUNDARY = 0.4f
private const val DOUBLE_TAP_RIGHT_BOUNDARY = 0.6f
private const val MULTI_TAP_LEFT_BOUNDARY = 0.45f
private const val MULTI_TAP_RIGHT_BOUNDARY = 0.55f

private enum class SeekDirection {
    BACKWARD,
    FORWARD
}

@Composable
fun PlayerCenterOverlays(
    modifier: Modifier = Modifier,
    controller: PlaybackController,
    state: PlayerViewState,
    areControlsVisible: Boolean = true,
    onTap: (() -> Unit)? = null,
) {
    val isTouch = LocalDeviceTarget.current.isTouch
    var seekDirection by remember { mutableStateOf<SeekDirection?>(null) }
    var accumulatedSeconds by remember { mutableIntStateOf(0) }
    var seekTrigger by remember { mutableLongStateOf(0L) }

    fun triggerSeek(direction: SeekDirection) {
        accumulatedSeconds = if (seekDirection == direction) {
            accumulatedSeconds + SEEK_STEP_SECONDS
        } else {
            SEEK_STEP_SECONDS
        }
        seekDirection = direction
        seekTrigger = Clock.System.now().toEpochMilliseconds()
    }

    SeekAccumulationEffect(isTouch, seekTrigger, seekDirection, accumulatedSeconds, controller) {
        seekDirection = null
        accumulatedSeconds = 0
    }
    PlayerCenterOverlaysContent(
        modifier = modifier,
        isTouch = isTouch,
        controller = controller,
        state = state,
        areControlsVisible = areControlsVisible,
        seekOverlay = SeekOverlayState(seekDirection, accumulatedSeconds, ::triggerSeek),
        onTap = onTap
    )
}

private data class SeekOverlayState(
    val direction: SeekDirection?,
    val accumulatedSeconds: Int,
    val onTriggerSeek: (SeekDirection) -> Unit
)

@Composable
private fun PlayerCenterOverlaysContent(
    modifier: Modifier,
    isTouch: Boolean,
    controller: PlaybackController,
    state: PlayerViewState,
    areControlsVisible: Boolean,
    seekOverlay: SeekOverlayState,
    onTap: (() -> Unit)?
) {
    val url = state.currentStreamUrl
    val playbackError = state.errorMessage ?: controller.state.playbackError
    val isBuffering = controller.state.isBuffering || url.isNullOrBlank()
    Box(modifier = modifier.fillMaxSize()) {
        if (isTouch && seekOverlay.direction != null) {
            SeekSideGradient(isBackward = seekOverlay.direction == SeekDirection.BACKWARD)
        }
        CenterTapLayer(isTouch, controller, seekOverlay.direction, seekOverlay.onTriggerSeek, onTap)
        SeekFeedbackBadge(
            isBackward = true,
            visible = isTouch && seekOverlay.direction == SeekDirection.BACKWARD,
            accumulatedSeconds = seekOverlay.accumulatedSeconds
        )
        SeekFeedbackBadge(
            isBackward = false,
            visible = isTouch && seekOverlay.direction == SeekDirection.FORWARD,
            accumulatedSeconds = seekOverlay.accumulatedSeconds
        )
        if (playbackError != null) PlaybackErrorOverlay(playbackError, url, state.title)
        else if (isBuffering) PlaybackBufferingOverlay(url.isNullOrBlank(), state.bufferingReason)
        PlayerOsdToastOverlay(toast = state.osdToast)
        val currentSubtitleText = controller.state.currentSubtitleText.orEmpty()
        if (currentSubtitleText.isNotBlank()) {
            PlayerSubtitleOverlay(subtitleText = currentSubtitleText, areControlsVisible = areControlsVisible)
        }
    }
}

@Composable
private fun SeekAccumulationEffect(
    isTouch: Boolean,
    seekTrigger: Long,
    seekDirection: SeekDirection?,
    accumulatedSeconds: Int,
    controller: PlaybackController,
    onReset: () -> Unit
) {
    LaunchedEffect(seekTrigger) {
        val shouldSeek = isTouch && seekTrigger > 0L
        val hasPendingSeek = seekDirection != null && accumulatedSeconds > 0
        if (shouldSeek && hasPendingSeek) {
            delay(SEEK_DEBOUNCE_DELAY_MS.milliseconds)
            val target = computeSeekTarget(
                direction = seekDirection,
                current = controller.state.currentTime,
                duration = controller.state.duration,
                accumulatedSeconds = accumulatedSeconds
            )
            controller.seek(target)
            delay(SEEK_HIDE_DELAY_MS.milliseconds)
            onReset()
        }
    }
}

private fun computeSeekTarget(
    direction: SeekDirection?,
    current: Double,
    duration: Double,
    accumulatedSeconds: Int
): Double = when (direction) {
    SeekDirection.BACKWARD -> (current - accumulatedSeconds).coerceAtLeast(0.0)
    SeekDirection.FORWARD -> {
        if (duration > 0.0) {
            (current + accumulatedSeconds).coerceAtMost(duration)
        } else {
            current + accumulatedSeconds
        }
    }
    null -> current
}

@Composable
private fun CenterTapLayer(
    isTouch: Boolean,
    controller: PlaybackController,
    seekDirection: SeekDirection?,
    onTriggerSeek: (SeekDirection) -> Unit,
    onTap: (() -> Unit)?
) {
    val tapModifier = if (isTouch) {
        Modifier.pointerInput(seekDirection, onTap) {
            detectTapGestures(
                onTap = { handleTouchSingleTap(it.x, size.width, seekDirection, controller, onTriggerSeek, onTap) },
                onDoubleTap = { handleTouchDoubleTap(it.x, size.width, controller, onTriggerSeek, onTap) }
            )
        }
    } else {
        Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
            invokeTapOrTogglePlayback(controller, onTap)
        }
    }
    Box(modifier = Modifier.fillMaxSize().then(tapModifier))
}

private fun handleTouchSingleTap(
    tapX: Float,
    width: Int,
    seekDirection: SeekDirection?,
    controller: PlaybackController,
    onTriggerSeek: (SeekDirection) -> Unit,
    onTap: (() -> Unit)?
) {
    when {
        seekDirection == SeekDirection.BACKWARD && tapX < width * MULTI_TAP_LEFT_BOUNDARY -> {
            onTriggerSeek(SeekDirection.BACKWARD)
        }
        seekDirection == SeekDirection.FORWARD && tapX > width * MULTI_TAP_RIGHT_BOUNDARY -> {
            onTriggerSeek(SeekDirection.FORWARD)
        }
        else -> invokeTapOrTogglePlayback(controller, onTap)
    }
}

private fun handleTouchDoubleTap(
    tapX: Float,
    width: Int,
    controller: PlaybackController,
    onTriggerSeek: (SeekDirection) -> Unit,
    onTap: (() -> Unit)?
) {
    when {
        tapX < width * DOUBLE_TAP_LEFT_BOUNDARY -> onTriggerSeek(SeekDirection.BACKWARD)
        tapX > width * DOUBLE_TAP_RIGHT_BOUNDARY -> onTriggerSeek(SeekDirection.FORWARD)
        else -> invokeTapOrTogglePlayback(controller, onTap)
    }
}

private fun invokeTapOrTogglePlayback(
    controller: PlaybackController,
    onTap: (() -> Unit)?
) {
    if (onTap != null) {
        onTap()
    } else if (controller.state.isPlaying) {
        controller.pause()
    } else {
        controller.play()
    }
}
