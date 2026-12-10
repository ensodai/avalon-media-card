package org.ensodai.avalonmediacard.core.player

import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import `is`.xyz.mpv.MPV
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.core.PlaybackController
import org.ensodai.avalonmediacard.data.TokenStorage
import org.ensodai.avalonmediacard.data.platformServerUrl
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions
import org.ensodai.avalonmediacard.presentation.screens.player.component.UnifiedVideoPlayer
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlaybackStatus
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerEngine
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerMode
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState
import org.koin.compose.koinInject

private val logger = AppLogging.logger("VideoPlayer")
private const val MILLIS_PER_SECOND = 1000L

@OptIn(UnstableApi::class)
@Composable
internal fun AndroidVideoPlayerContent(
    state: PlayerViewState,
    actions: PlayerActions,
    modifier: Modifier
) {
    val url = state.currentStreamUrl?.takeIf { it.isNotBlank() }
    val context = LocalContext.current
    var currentEngine by remember { mutableStateOf(state.defaultPlayerEngine) }
    var fallbackTimeMs by remember(url) {
        mutableStateOf(state.currentTime.toLong() * MILLIS_PER_SECOND)
    }
    val exoPlayer = remember { TorExoPlayerFactory.create(context) }
    val mpvControllerLazy = remember { lazy { MpvPlaybackController(context) } }
    val exoController = rememberExoFallbackController(exoPlayer, { currentEngine }) { posMs ->
        fallbackTimeMs = posMs.takeIf { it > 0L } ?: exoPlayer.currentPosition.coerceAtLeast(0L)
        currentEngine = PlayerEngine.MPV
        actions.onChangeDefaultPlayer(PlayerEngine.MPV)
    }
    val resolvedUrl = rememberResolvedAndroidUrl(url, state.selectedAudioTrackIndex)
    EngineSwitchEffect(
        state.defaultPlayerEngine, currentEngine, state.currentTime, exoPlayer, mpvControllerLazy
    ) { savedMs, newEngine ->
        fallbackTimeMs = savedMs
        currentEngine = newEngine
    }
    val activeController: PlaybackController =
        if (currentEngine == PlayerEngine.MEDIA3) exoController else mpvControllerLazy.value
    AndroidPlayerBindings(
        activeController, resolvedUrl, currentEngine, state, actions,
        fallbackTimeMs, exoPlayer, mpvControllerLazy
    ) { fallbackTimeMs = it }
    DisposableEffect(Unit) {
        onDispose {
            exoController.release()
            if (mpvControllerLazy.isInitialized()) mpvControllerLazy.value.release()
        }
    }
    PlayerLifecycleHandler(controller = activeController)
    UnifiedVideoPlayer(
        videoSurface = { AndroidVideoSurface(currentEngine, exoPlayer, mpvControllerLazy) },
        state = state, actions = actions, controller = activeController, modifier = modifier
    )
}

@Composable
private fun rememberResolvedAndroidUrl(url: String?, audioTrackIndex: Int?): String? {
    val tokenStorage = koinInject<TokenStorage>()
    return remember(url, audioTrackIndex) {
        StreamUrlResolver.resolve(
            rawUrl = url,
            serverUrl = tokenStorage.cachedServerUrl,
            fallbackServerUrl = platformServerUrl,
            audioTrackIndex = audioTrackIndex
        )
    }
}

@Composable
private fun rememberExoFallbackController(
    exoPlayer: ExoPlayer,
    currentEngineProvider: () -> PlayerEngine,
    onFallbackToMpv: (Long) -> Unit
): AndroidPlaybackController = remember(exoPlayer) {
    AndroidPlaybackController(
        exoPlayer,
        onFatalError = { posMs ->
            if (currentEngineProvider() == PlayerEngine.MEDIA3) {
                logger.e { "onFatalError: switching engine to MPV at posMs=$posMs" }
                exoPlayer.stop()
                exoPlayer.clearMediaItems()
                onFallbackToMpv(posMs)
            }
        }
    )
}

@Suppress("LongParameterList")
@Composable
private fun AndroidPlayerBindings(
    activeController: PlaybackController,
    resolvedUrl: String?,
    currentEngine: PlayerEngine,
    state: PlayerViewState,
    actions: PlayerActions,
    fallbackTimeMs: Long,
    exoPlayer: ExoPlayer,
    mpvControllerLazy: Lazy<MpvPlaybackController>,
    onUpdateFallbackTime: (Long) -> Unit
) {
    ControllerBindingsEffect(activeController, state, resolvedUrl, actions)
    MediaLoadEffect(
        resolvedUrl, currentEngine, state, fallbackTimeMs, exoPlayer,
        mpvControllerLazy, onUpdateFallbackTime
    )
}

@Composable
private fun EngineSwitchEffect(
    targetEngine: PlayerEngine,
    currentEngine: PlayerEngine,
    currentTimeSeconds: Double,
    exoPlayer: ExoPlayer,
    mpvControllerLazy: Lazy<MpvPlaybackController>,
    onSavePositionAndSwitch: (Long, PlayerEngine) -> Unit
) {
    LaunchedEffect(targetEngine) {
        if (currentEngine == targetEngine) return@LaunchedEffect
        val pos = when (currentEngine) {
            PlayerEngine.MEDIA3 -> exoPlayer.currentPosition
            PlayerEngine.MPV -> (currentTimeSeconds * MILLIS_PER_SECOND.toDouble()).toLong()
        }
        when (currentEngine) {
            PlayerEngine.MEDIA3 -> {
                exoPlayer.stop()
                exoPlayer.clearMediaItems()
            }
            PlayerEngine.MPV -> {
                if (mpvControllerLazy.isInitialized()) mpvControllerLazy.value.pause()
            }
        }
        onSavePositionAndSwitch(pos.coerceAtLeast(0L), targetEngine)
    }
}

@Composable
private fun ControllerBindingsEffect(
    activeController: PlaybackController,
    state: PlayerViewState,
    resolvedUrl: String?,
    actions: PlayerActions
) {
    DisposableEffect(activeController) {
        actions.onAttachController(activeController)
        onDispose { actions.onDetachController() }
    }
    LaunchedEffect(state.audioTracks, state.subtitleTracks) {
        if (state.audioTracks.isNotEmpty() && activeController.audioTracks.isEmpty()) {
            activeController.setTracks(state.audioTracks, state.subtitleTracks)
        }
    }
    LaunchedEffect(state.selectedAudioTrackIndex) {
        val selectedIdx = state.selectedAudioTrackIndex
        if (selectedIdx != null && !StreamUrlResolver.isGstStream(resolvedUrl)) {
            val track = activeController.audioTracks.find { it.id == selectedIdx.toString() }
            if (track != null && activeController.selectedAudioTrack?.id != track.id) {
                activeController.selectAudioTrack(track)
            }
        }
    }
    LaunchedEffect(state.selectedSubtitleTrack) {
        if (!StreamUrlResolver.isGstStream(resolvedUrl)) {
            activeController.selectSubtitleTrack(state.selectedSubtitleTrack)
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun MediaLoadEffect(
    resolvedUrl: String?,
    currentEngine: PlayerEngine,
    state: PlayerViewState,
    fallbackTimeMs: Long,
    exoPlayer: ExoPlayer,
    mpvControllerLazy: Lazy<MpvPlaybackController>,
    onUpdateFallbackTime: (Long) -> Unit
) {
    var lastLoadedUrl by remember { mutableStateOf<String?>(null) }

    DisposableEffect(resolvedUrl, currentEngine) {
        if (resolvedUrl != null) {
            val startPosMs = if (lastLoadedUrl != resolvedUrl) {
                lastLoadedUrl = resolvedUrl
                (state.currentTime * MILLIS_PER_SECOND.toDouble()).toLong().coerceAtLeast(0L)
                    .also(onUpdateFallbackTime)
            } else {
                fallbackTimeMs
            }
            val shouldAutoPlay =
                state.mode != PlayerMode.WATCH_PARTY && state.status != PlaybackStatus.PAUSED
            loadMediaIntoEngine(
                engine = currentEngine,
                resolvedUrl = resolvedUrl,
                startPosMs = startPosMs,
                shouldAutoPlay = shouldAutoPlay,
                exoPlayer = exoPlayer,
                mpvControllerLazy = mpvControllerLazy
            )
        }
        onDispose {
            logger.d { "VideoPlayer DisposableEffect DISPOSED for engine=$currentEngine" }
        }
    }
}

@Suppress("LongParameterList")
private fun loadMediaIntoEngine(
    engine: PlayerEngine,
    resolvedUrl: String,
    startPosMs: Long,
    shouldAutoPlay: Boolean,
    exoPlayer: ExoPlayer,
    mpvControllerLazy: Lazy<MpvPlaybackController>
) {
    when (engine) {
        PlayerEngine.MEDIA3 -> {
            val currentUri = exoPlayer.currentMediaItem?.localConfiguration?.uri?.toString()
            if (currentUri != resolvedUrl) {
                logger.d {
                    "ExoPlayer PREPARE for resolvedUrl=$resolvedUrl " +
                        "(restorePos=${startPosMs}ms, shouldAutoPlay=$shouldAutoPlay)"
                }
                exoPlayer.setMediaItem(MediaItem.fromUri(resolvedUrl))
                exoPlayer.prepare()
                if (shouldAutoPlay) exoPlayer.play()
                if (startPosMs > 0L) exoPlayer.seekTo(startPosMs)
            } else {
                logger.d { "ExoPlayer SKIP PREPARE because url is identical" }
            }
        }
        PlayerEngine.MPV -> {
            logger.d {
                "MPV LOAD for resolvedUrl=$resolvedUrl " +
                    "at timeMs=$startPosMs (shouldAutoPlay=$shouldAutoPlay)"
            }
            mpvControllerLazy.value.loadAndPlay(resolvedUrl, startPosMs, autoPlay = shouldAutoPlay)
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun AndroidVideoSurface(
    currentEngine: PlayerEngine,
    exoPlayer: ExoPlayer,
    mpvControllerLazy: Lazy<MpvPlaybackController>
) {
    when (currentEngine) {
        PlayerEngine.MEDIA3 -> ExoAndroidView(exoPlayer)
        PlayerEngine.MPV -> MpvAndroidView(mpvControllerLazy.value.mpv)
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun ExoAndroidView(exoPlayer: ExoPlayer) {
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                player = exoPlayer
                useController = false
                isFocusable = false
                isFocusableInTouchMode = false
                descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
        },
        modifier = Modifier.fillMaxSize().background(Color.Black)
    )
}

@Composable
private fun MpvAndroidView(mpv: MPV) {
    AndroidView(
        factory = { ctx ->
            SurfaceView(ctx).apply {
                setZOrderMediaOverlay(true)
                isFocusable = false
                isFocusableInTouchMode = false
                holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(holder: SurfaceHolder) {
                        logger.d { "MPV Surface created -> attachSurface" }
                        mpv.attachSurface(holder.surface)
                        mpv.setPropertyString("vo", "gpu")
                    }

                    override fun surfaceChanged(
                        holder: SurfaceHolder,
                        format: Int,
                        width: Int,
                        height: Int
                    ) {
                        mpv.setPropertyString("android-surface-size", "${width}x$height")
                    }

                    override fun surfaceDestroyed(holder: SurfaceHolder) {
                        logger.d { "MPV Surface destroyed -> detachSurface" }
                        mpv.setPropertyString("vo", "null")
                        mpv.detachSurface()
                    }
                })
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
        },
        modifier = Modifier.fillMaxSize().background(Color.Black)
    )
}
