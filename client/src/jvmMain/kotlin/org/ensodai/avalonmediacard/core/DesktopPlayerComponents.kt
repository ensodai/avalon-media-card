package org.ensodai.avalonmediacard.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.awt.Frame
import java.awt.GraphicsDevice
import java.awt.KeyboardFocusManager
import java.awt.Window
import org.ensodai.avalonmediacard.core.player.DesktopMpvPlaybackController
import org.ensodai.avalonmediacard.core.player.StreamUrlResolver
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions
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
            lastLoadedUrl = resolvedUrl
            controller.loadMedia(resolvedUrl, state.currentTime.coerceAtLeast(0.0))
        } else if (resolvedUrl.isNullOrBlank()) {
            lastLoadedUrl = null
            controller.stop()
        }
        onDispose {}
    }

    DisposableEffect(Unit) {
        onDispose { controller.release() }
    }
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
