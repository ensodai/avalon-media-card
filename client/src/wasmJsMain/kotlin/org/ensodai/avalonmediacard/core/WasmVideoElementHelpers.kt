@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package org.ensodai.avalonmediacard.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.remember
import kotlinx.browser.document
import org.ensodai.avalonmediacard.core.player.StreamUrlResolver
import org.ensodai.avalonmediacard.core.player.engine.WasmStreamEngine
import org.ensodai.avalonmediacard.core.player.engine.WasmStreamEngineFactory
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlaybackStatus
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLVideoElement
import org.w3c.dom.events.Event

private const val CONTAINER_STYLE =
    "position: absolute; top: 0; left: 0; width: 100%; height: 100%; " +
            "z-index: -1; pointer-events: none;"

@Composable
internal fun rememberWasmVideoElement(url: String?): HTMLVideoElement = remember(url) {
    (document.createElement("video") as HTMLVideoElement).apply {
        autoplay = true
        muted = false
        setAttribute("playsinline", "true")
    }
}

@Composable
internal fun rememberWasmUnderlayContainer(): HTMLElement = remember {
    (document.getElementById("video-underlay-container") as? HTMLElement)
        ?: (document.createElement("div") as HTMLElement).apply {
            id = "video-underlay-container"
            setAttribute("style", CONTAINER_STYLE)
            document.body?.appendChild(this)
        }
}

internal fun syncWasmInitialSeekUrl(
    url: String?,
    currentTimeSeconds: Int,
    currentUrl: MutableState<String?>,
    lastKnownTime: MutableState<Double>
) {
    if (currentUrl.value != url) {
        lastKnownTime.value = if (currentTimeSeconds > 0) currentTimeSeconds.toDouble() else 0.0
        currentUrl.value = url
    }
}

internal fun createWasmVideoListeners(
    videoElement: HTMLVideoElement,
    controller: VideoElementPlaybackController,
    actions: PlayerActions
): List<Pair<String, (Event) -> Unit>> {
    val waiting: (Event) -> Unit = {
        controller.setBuffering(true)
        actions.onPlaybackStateChanged(PlaybackStatus.BUFFERING)
    }
    val playing: (Event) -> Unit = {
        controller.setBuffering(false)
        actions.onPlaybackStateChanged(PlaybackStatus.PLAYING)
    }
    val paused: (Event) -> Unit = { actions.onPlaybackStateChanged(PlaybackStatus.PAUSED) }
    val timeUpdate: (Event) -> Unit = {
        if (!controller.isSeeking && videoElement.duration > 0.0) {
            actions.onProgressUpdate(videoElement.currentTime, videoElement.duration)
        }
    }
    return listOf(
        "waiting" to waiting,
        "stalled" to waiting,
        "playing" to playing,
        "pause" to paused,
        "timeupdate" to timeUpdate
    )
}

internal fun startWasmStreamEngine(
    url: String?,
    audioTrackIndex: Int?,
    videoElement: HTMLVideoElement,
    controller: VideoElementPlaybackController,
    lastKnownTime: MutableState<Double>,
    loadedResolvedUrl: MutableState<String?>
): WasmStreamEngine? {
    if (url == null) {
        loadedResolvedUrl.value = null
        return null
    }
    val finalUrl = StreamUrlResolver.resolve(url, null, "", audioTrackIndex) ?: url
    loadedResolvedUrl.value = finalUrl
    val engine = WasmStreamEngineFactory.create(
        finalUrl,
        videoElement,
        controller
    ) { lastKnownTime.value }
    if (engine != null) {
        engine.load(finalUrl, lastKnownTime.value, audioTrackIndex)
    } else {
        controller.state.playbackError =
            "This video format is not supported in the browser. Please open in an external player."
        controller.setBuffering(false)
    }
    return engine
}

internal fun cleanupWasmVideoElement(container: HTMLElement, videoElement: HTMLVideoElement) {
    videoElement.pause()
    videoElement.removeAttribute("src")
    videoElement.load()
    if (container.contains(videoElement)) container.removeChild(videoElement)
}
