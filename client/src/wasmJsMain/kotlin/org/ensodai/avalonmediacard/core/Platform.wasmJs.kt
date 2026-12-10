@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package org.ensodai.avalonmediacard.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import kotlinx.browser.document
import kotlinx.browser.window
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState
import org.w3c.dom.events.Event

actual fun getPlatform(): Platform = object : Platform {
    override val name: String = "Web with Kotlin/Wasm"
}

actual fun saveSetting(key: String, value: String) {
    window.localStorage.setItem(key, value)
}

actual fun loadSetting(key: String): String? = window.localStorage.getItem(key)

actual fun openUrl(url: String) {
    window.open(url, "_blank")
}

actual fun getUrlQueryParameters(): Map<String, String> {
    val search = window.location.search
    if (search.isEmpty() || !search.startsWith("?")) return emptyMap()
    val params = mutableMapOf<String, String>()
    for (pair in search.substring(1).split("&")) {
        val parts = pair.split("=", limit = 2)
        if (parts.size == 2) {
            params[parts[0]] = parts[1]
        } else if (parts.size == 1) {
            params[parts[0]] = ""
        }
    }
    return params
}

actual fun clearUrlQueryParameters() {
    val cleanUrl = window.location.origin + window.location.pathname
    window.history.replaceState(null, "", cleanUrl)
}

actual fun openInExternalPlayer(streamUrl: String, title: String) {
    openExternalPlayerJs(streamUrl, title)
}

@Composable
actual fun VideoPlayer(
    state: PlayerViewState,
    actions: PlayerActions,
    modifier: Modifier
) {
    WasmVideoPlayerContent(state = state, actions = actions, modifier = modifier)
}

actual fun togglePlatformFullscreen() {
    toggleFullscreenJs()
}

@Composable
actual fun SystemFullscreenHandler(
    isFullscreen: Boolean,
    onFullscreenChange: (Boolean) -> Unit
) {
    DisposableEffect(Unit) {
        val listener: (Event) -> Unit = {
            onFullscreenChange(isFullscreenActiveJs())
        }
        document.addEventListener("fullscreenchange", listener)
        document.addEventListener("webkitfullscreenchange", listener)

        onDispose {
            document.removeEventListener("fullscreenchange", listener)
            document.removeEventListener("webkitfullscreenchange", listener)
            if (isFullscreenActiveJs()) {
                toggleFullscreenJs()
            }
        }
    }
}
