package org.ensodai.avalonmediacard.core

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform

expect fun saveSetting(key: String, value: String)
expect fun loadSetting(key: String): String?

expect fun openUrl(url: String)
expect fun openInExternalPlayer(streamUrl: String, title: String)

expect fun getUrlQueryParameters(): Map<String, String>
expect fun clearUrlQueryParameters()

@Composable
expect fun VideoPlayer(
    state: PlayerViewState,
    actions: PlayerActions,
    modifier: Modifier = Modifier
)

expect fun togglePlatformFullscreen()

@Composable
expect fun SystemFullscreenHandler(
    isFullscreen: Boolean,
    onFullscreenChange: (Boolean) -> Unit
)
