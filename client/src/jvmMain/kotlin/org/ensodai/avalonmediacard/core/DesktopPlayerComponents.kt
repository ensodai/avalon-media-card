package org.ensodai.avalonmediacard.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import java.awt.Frame
import java.awt.GraphicsDevice
import java.awt.KeyboardFocusManager
import java.awt.Window
import kotlinx.coroutines.flow.distinctUntilChanged
import org.ensodai.avalonmediacard.core.player.DesktopMpvPlaybackController
import org.ensodai.avalonmediacard.core.player.StreamUrlResolver
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlaybackStatus
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState

@Composable
internal fun DesktopPlayerSideEffects(
    controller: DesktopMpvPlaybackController,
    state: PlayerViewState,
    actions: PlayerActions,
    resolvedUrl: String?
) {
    DisposableEffect(controller) {
        actions.onAttachController(controller)
        onDispose { actions.onDetachController() }
    }

    LaunchedEffect(state.audioTracks, state.subtitleTracks, resolvedUrl) {
        val isGst = StreamUrlResolver.isGstStream(resolvedUrl)
        val hasMetadataTracks = state.audioTracks.isNotEmpty() || state.subtitleTracks.isNotEmpty()
        if (hasMetadataTracks && (isGst || controller.audioTracks.isEmpty())) {
            controller.setTracks(state.audioTracks, state.subtitleTracks)
        }
    }

    LaunchedEffect(state.selectedAudioTrackIndex, state.audioTracks) {
        val selectedIdx = state.selectedAudioTrackIndex ?: return@LaunchedEffect
        syncDesktopAudioTrack(controller, selectedIdx)
    }

    LaunchedEffect(state.selectedSubtitleTrack) {
        controller.selectSubtitleTrack(state.selectedSubtitleTrack)
    }

    var lastLoadedUrl by remember { mutableStateOf<String?>(null) }
    DisposableEffect(resolvedUrl) {
        if (!resolvedUrl.isNullOrBlank() && lastLoadedUrl != resolvedUrl) {
            val startPos = resolveDesktopStartPosition(lastLoadedUrl, resolvedUrl, controller, state)
            lastLoadedUrl = resolvedUrl
            controller.loadMedia(resolvedUrl, startPos)
        } else if (resolvedUrl.isNullOrBlank()) {
            lastLoadedUrl = null
            controller.stop()
        }
        onDispose {}
    }

    DesktopPlaybackStatusSyncEffect(controller, actions, resolvedUrl)
    DesktopProgressReportEffect(controller, state.duration, actions, resolvedUrl)

    DisposableEffect(Unit) {
        onDispose { controller.release() }
    }
}

@Composable
private fun DesktopPlaybackStatusSyncEffect(
    controller: DesktopMpvPlaybackController,
    actions: PlayerActions,
    resolvedUrl: String?
) {
    val latestActions by rememberUpdatedState(actions)

    LaunchedEffect(controller, resolvedUrl) {
        if (resolvedUrl.isNullOrBlank()) return@LaunchedEffect
        snapshotFlow { resolveDesktopPlaybackStatus(controller) }
            .distinctUntilChanged()
            .collect { status ->
                if (status == PlaybackStatus.ERROR) {
                    latestActions.onError(controller.state.playbackError.orEmpty())
                } else {
                    latestActions.onPlaybackStateChanged(status)
                }
            }
    }
}

@Composable
private fun DesktopProgressReportEffect(
    controller: DesktopMpvPlaybackController,
    fallbackDuration: Double,
    actions: PlayerActions,
    resolvedUrl: String?
) {
    val latestActions by rememberUpdatedState(actions)
    val latestFallbackDuration by rememberUpdatedState(fallbackDuration)

    LaunchedEffect(controller, resolvedUrl) {
        if (resolvedUrl.isNullOrBlank()) return@LaunchedEffect
        var lastReportedSec = -1L
        var lastReportedDuration = 0.0
        snapshotFlow { controller.state.currentTime to controller.state.duration }
            .collect { (currentTime, duration) ->
                val effectiveDuration = if (duration > 0.0) duration else latestFallbackDuration
                val currentSec = currentTime.toLong()
                val shouldReport = currentTime > 0.0 &&
                    effectiveDuration > 0.0 &&
                    (currentSec != lastReportedSec || effectiveDuration != lastReportedDuration)
                if (shouldReport) {
                    lastReportedSec = currentSec
                    lastReportedDuration = effectiveDuration
                    latestActions.onProgressUpdate(currentTime, effectiveDuration)
                }
            }
    }
}

private fun resolveDesktopPlaybackStatus(controller: DesktopMpvPlaybackController): PlaybackStatus {
    val ctrlState = controller.state
    return when {
        ctrlState.playbackError != null -> PlaybackStatus.ERROR
        ctrlState.isBuffering -> PlaybackStatus.BUFFERING
        ctrlState.isPlaying -> PlaybackStatus.PLAYING
        else -> PlaybackStatus.PAUSED
    }
}

private fun resolveDesktopStartPosition(
    lastLoadedUrl: String?,
    resolvedUrl: String,
    controller: DesktopMpvPlaybackController,
    state: PlayerViewState
): Double {
    val isSameBase = lastLoadedUrl?.substringBefore("?") == resolvedUrl.substringBefore("?")
    val rawPos = if (isSameBase) {
        controller.state.currentTime.takeIf { it > 0.0 } ?: state.currentTime
    } else {
        state.currentTime
    }
    return rawPos.coerceAtLeast(0.0)
}

private fun syncDesktopAudioTrack(
    controller: DesktopMpvPlaybackController,
    selectedIdx: Int
) {
    val track = controller.audioTracks.find { it.id == selectedIdx.toString() } ?: return
    if (controller.selectedAudioTrack?.id != track.id) {
        controller.selectAudioTrack(track)
    }
}

internal fun findActiveDesktopWindow(): Window? =
    KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow
        ?: Window.getWindows().firstOrNull { it.isShowing && it.isFocused }
        ?: Window.getWindows().firstOrNull { it.isShowing }

internal fun applyDesktopFullscreenState(
    frame: Frame,
    graphicsDevice: GraphicsDevice,
    isFullscreen: Boolean
) {
    if (!isFullscreen) {
        if (graphicsDevice.fullScreenWindow == frame) graphicsDevice.fullScreenWindow = null
        frame.extendedState = Frame.NORMAL
        return
    }
    if (graphicsDevice.isFullScreenSupported) {
        try {
            graphicsDevice.fullScreenWindow = frame
        } catch (_: Throwable) {
            frame.extendedState = Frame.MAXIMIZED_BOTH
        }
    } else {
        frame.extendedState = Frame.MAXIMIZED_BOTH
    }
}
