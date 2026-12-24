@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package org.ensodai.avalonmediacard.core

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.delay
import org.ensodai.avalonmediacard.core.player.engine.WasmStreamEngine
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions
import org.ensodai.avalonmediacard.presentation.screens.player.component.UnifiedVideoPlayer
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState
import org.w3c.dom.HTMLCanvasElement
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLVideoElement
import org.w3c.dom.events.Event
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun VideoUnderlay(
    element: HTMLElement,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .onGloballyPositioned { coordinates ->
                element.setAttribute("style", computeUnderlayCssStyle(coordinates))
            }
            .drawBehind {
                drawRect(color = Color.Transparent, size = this.size, blendMode = BlendMode.Clear)
            }
    )
}

private fun computeUnderlayCssStyle(coordinates: LayoutCoordinates): String {
    val position = coordinates.positionInWindow()
    val size = coordinates.size
    val canvas = document.querySelector("canvas") as? HTMLCanvasElement
    val rect = canvas?.getBoundingClientRect()
    val dprScale = 1.0 / (window.devicePixelRatio.takeIf { it > 0.0 } ?: 1.0)
    val scaleX = resolveAxisScale(rect?.width ?: canvas?.clientWidth?.toDouble(), canvas?.width, dprScale)
    val scaleY = resolveAxisScale(rect?.height ?: canvas?.clientHeight?.toDouble(), canvas?.height, dprScale)
    val cssLeft = "${(rect?.left ?: 0.0) + (position.x * scaleX)}px"
    val cssTop = "${(rect?.top ?: 0.0) + (position.y * scaleY)}px"
    val cssWidth = "${size.width.toFloat() * scaleX}px"
    val cssHeight = "${size.height.toFloat() * scaleY}px"
    return "position: absolute; left: $cssLeft; top: $cssTop; " +
        "width: $cssWidth; height: $cssHeight; z-index: -1; " +
        "pointer-events: none; background: black;"
}

private fun resolveAxisScale(
    clientDim: Double?,
    canvasDim: Int?,
    fallbackScale: Double
): Double {
    if (clientDim == null || canvasDim == null) return fallbackScale
    return if (clientDim > 0.0 && canvasDim > 0) {
        clientDim / canvasDim.toDouble()
    } else {
        fallbackScale
    }
}

@Composable
internal fun WasmVideoPlayerContent(
    state: PlayerViewState,
    actions: PlayerActions,
    modifier: Modifier
) {
    val url = state.currentStreamUrl?.takeIf { it.isNotBlank() }
    val videoElement = rememberWasmVideoElement(url)
    val container = rememberWasmUnderlayContainer()
    val controller = remember(videoElement) { VideoElementPlaybackController(videoElement) }

    DisposableEffect(controller) {
        actions.onAttachController(controller)
        onDispose { actions.onDetachController() }
    }

    val lastKnownTime = remember { mutableStateOf(0.0) }
    val currentUrl = remember { mutableStateOf<String?>(null) }
    var activeEngine by remember { mutableStateOf<WasmStreamEngine?>(null) }
    syncWasmInitialSeekUrl(url, state.currentTime.toInt(), currentUrl, lastKnownTime)

    WasmTrackSyncEffects(url, state, controller, videoElement, activeEngine, currentUrl, lastKnownTime)
    val subtitleSessionCache = remember(url?.substringBefore("?") ?: "") { SubtitleSessionCache() }
    var activeTrackCache by remember { mutableStateOf<TrackCache?>(null) }
    WasmSubtitleSetupEffect(url, state, controller, subtitleSessionCache) { activeTrackCache = it }
    WasmSubtitlePrefetchEffect(activeTrackCache, videoElement, lastKnownTime.value)
    WasmEngineLifecycleEffect(
        config = WasmEngineConfig(
            url = url,
            audioTrackIndex = state.selectedAudioTrackIndex,
            startPositionSeconds = state.currentTime.toInt(),
            videoElement = videoElement,
            container = container,
            controller = controller,
            actions = actions,
            lastKnownTime = lastKnownTime
        ),
        onActiveEngineChanged = { activeEngine = it }
    )
    WasmPositionAndCueSyncEffect(controller, videoElement, activeTrackCache, lastKnownTime)

    UnifiedVideoPlayer(
        state = state,
        actions = actions,
        controller = controller,
        videoSurface = { VideoUnderlay(element = videoElement, modifier = Modifier.fillMaxSize()) },
        modifier = modifier
    )
}

@Composable
private fun WasmTrackSyncEffects(
    url: String?,
    state: PlayerViewState,
    controller: VideoElementPlaybackController,
    videoElement: HTMLVideoElement,
    activeEngine: WasmStreamEngine?,
    currentUrl: MutableState<String?>,
    lastKnownTime: MutableState<Double>
) {
    WasmAudioSelectionEffect(url, state, controller, videoElement, activeEngine, currentUrl, lastKnownTime)
    LaunchedEffect(state.selectedSubtitleTrack, controller) {
        val track = state.selectedSubtitleTrack
        if (controller.selectedSubtitleTrack?.id != track?.id) {
            controller.selectSubtitleTrack(track)
        }
    }
    LaunchedEffect(controller.selectedSubtitleTrack, activeEngine) {
        val trackId = controller.selectedSubtitleTrack?.id?.toIntOrNull() ?: -1
        activeEngine?.selectSubtitleTrack(trackId)
    }
    WasmTracksMergeEffect(state, controller)
}

private data class WasmEngineConfig(
    val url: String?,
    val audioTrackIndex: Int?,
    val startPositionSeconds: Int,
    val videoElement: HTMLVideoElement,
    val container: HTMLElement,
    val controller: VideoElementPlaybackController,
    val actions: PlayerActions,
    val lastKnownTime: MutableState<Double>
)

@Composable
private fun WasmEngineLifecycleEffect(
    config: WasmEngineConfig,
    onActiveEngineChanged: (WasmStreamEngine?) -> Unit
) {
    val url = config.url
    val videoElement = config.videoElement
    val container = config.container
    val controller = config.controller
    val lastKnownTime = config.lastKnownTime
    DisposableEffect(url) {
        controller.setBuffering(true)
        container.appendChild(videoElement)
        val listeners = createWasmVideoListeners(videoElement, controller, config.actions)
        listeners.forEach { (name, cb) -> videoElement.addEventListener(name, cb) }
        val engine = startWasmStreamEngine(url, config.audioTrackIndex, videoElement, controller, lastKnownTime)
        val visibility: (Event) -> Unit = { engine?.onVisibilityChanged(isDocumentVisibleWasm()) }
        document.addEventListener("visibilitychange", visibility)
        onActiveEngineChanged(engine)

        onDispose {
            document.removeEventListener("visibilitychange", visibility)
            listeners.forEach { (name, cb) -> videoElement.removeEventListener(name, cb) }
            engine?.destroy()
            onActiveEngineChanged(null)
            cleanupWasmVideoElement(container, videoElement)
        }
    }

    val initialStartPos = remember(url) { config.startPositionSeconds }
    DisposableEffect(url, initialStartPos) {
        var hasSeeked = false
        val listener: (Event) -> Unit = {
            if (!hasSeeked) {
                videoElement.currentTime = lastKnownTime.value
                hasSeeked = true
            }
        }
        videoElement.addEventListener("loadedmetadata", listener)
        onDispose {
            videoElement.removeEventListener("loadedmetadata", listener)
        }
    }
}

@Composable
private fun WasmPositionAndCueSyncEffect(
    controller: VideoElementPlaybackController,
    videoElement: HTMLVideoElement,
    activeTrackCache: TrackCache?,
    lastKnownTime: MutableState<Double>
) {
    LaunchedEffect(controller, activeTrackCache) {
        while (true) {
            syncWasmPlayerStateSnapshot(controller, videoElement, activeTrackCache, lastKnownTime)
            delay(SUBTITLE_POLL_INTERVAL_MS.milliseconds)
        }
    }
}

private fun syncWasmPlayerStateSnapshot(
    controller: VideoElementPlaybackController,
    videoElement: HTMLVideoElement,
    activeTrackCache: TrackCache?,
    lastKnownTime: MutableState<Double>
) {
    controller.evaluateBufferState()
    val pState = controller.state
    if (!controller.isSeeking) {
        pState.currentTime = videoElement.currentTime
        if (videoElement.readyState > 0) lastKnownTime.value = videoElement.currentTime
    }
    if (videoElement.duration > 0 && !videoElement.duration.isNaN()) {
        pState.duration = videoElement.duration
    }
    pState.isMuted = videoElement.muted
    pState.volume = videoElement.volume
    updateActiveSubtitleText(pState, activeTrackCache, videoElement.currentTime)
}
