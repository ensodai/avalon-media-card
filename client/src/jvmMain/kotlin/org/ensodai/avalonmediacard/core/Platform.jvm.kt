package org.ensodai.avalonmediacard.core

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import java.awt.Desktop
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.io.IOException
import java.net.URI
import java.net.URISyntaxException
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.core.player.DesktopMpvPlaybackController
import org.ensodai.avalonmediacard.core.player.MpvVideoSurface
import org.ensodai.avalonmediacard.core.player.StreamUrlResolver
import org.ensodai.avalonmediacard.data.TokenStorage
import org.ensodai.avalonmediacard.data.platformServerUrl
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions
import org.ensodai.avalonmediacard.presentation.screens.player.component.UnifiedVideoPlayer
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState
import org.koin.compose.koinInject

private val jvmPlatformLogger = AppLogging.logger("JVMPlatform")
private val jvmPrefs = mutableMapOf<String, String>()

actual fun getPlatform(): Platform = object : Platform {
    override val name: String = "Java ${System.getProperty("java.version")}"
}

actual fun saveSetting(key: String, value: String) {
    jvmPrefs[key] = value
}

actual fun loadSetting(key: String): String? = jvmPrefs[key]

actual fun openUrl(url: String) {
    try {
        if (Desktop.isDesktopSupported()) {
            Desktop.getDesktop().browse(URI(url))
        }
    } catch (e: IOException) {
        jvmPlatformLogger.w(e) { "Failed to open URL: $url" }
    } catch (e: URISyntaxException) {
        jvmPlatformLogger.w(e) { "Invalid URL: $url" }
    } catch (e: UnsupportedOperationException) {
        jvmPlatformLogger.w(e) { "Desktop browse unsupported for URL: $url" }
    } catch (e: SecurityException) {
        jvmPlatformLogger.w(e) { "Access denied opening URL: $url" }
    }
}

actual fun getUrlQueryParameters(): Map<String, String> = emptyMap()

actual fun openInExternalPlayer(streamUrl: String, title: String) {
    openUrl(streamUrl)
}

actual fun clearUrlQueryParameters() = Unit

actual fun togglePlatformFullscreen() = Unit

@Composable
actual fun VideoPlayer(
    state: PlayerViewState,
    actions: PlayerActions,
    modifier: Modifier
) {
    val tokenStorage = koinInject<TokenStorage>()
    val controller = remember {
        DesktopMpvPlaybackController(
            ioDispatcher = DesktopDispatchers.io,
            defaultDispatcher = ClientDispatchers.default
        )
    }
    val url = state.currentStreamUrl
    val audioTrackIndex = state.selectedAudioTrackIndex
    val resolvedUrl = remember(url, audioTrackIndex) {
        StreamUrlResolver.resolve(
            rawUrl = url,
            serverUrl = tokenStorage.cachedServerUrl,
            fallbackServerUrl = platformServerUrl,
            audioTrackIndex = audioTrackIndex
        )
    }

    DesktopPlayerSideEffects(controller, state, actions, resolvedUrl)

    UnifiedVideoPlayer(
        state = state,
        actions = actions,
        controller = controller,
        videoSurface = {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                MpvVideoSurface(
                    controller = controller,
                    modifier = Modifier.fillMaxSize()
                )
            }
        },
        modifier = modifier
    )
}

@Composable
actual fun SystemFullscreenHandler(
    isFullscreen: Boolean,
    onFullscreenChange: (Boolean) -> Unit
) {
    val window = remember { findActiveDesktopWindow() }

    DisposableEffect(isFullscreen, window) {
        val frame = window as? Frame ?: return@DisposableEffect onDispose {}
        val graphicsDevice = GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice
        applyDesktopFullscreenState(frame, graphicsDevice, isFullscreen)
        onDispose {
            if (graphicsDevice.fullScreenWindow == frame) graphicsDevice.fullScreenWindow = null
            frame.extendedState = Frame.NORMAL
        }
    }
}
