package org.ensodai.avalonmediacard.core

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import org.ensodai.avalonmediacard.core.player.AndroidVideoPlayerContent
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState

actual fun getPlatform(): Platform = object : Platform {
    override val name: String = "Android TV"
}

private val settingsMap = mutableMapOf<String, String>()

actual fun saveSetting(key: String, value: String) {
    settingsMap[key] = value
}

actual fun loadSetting(key: String): String? = settingsMap[key]

actual fun openUrl(url: String) = Unit

actual fun openInExternalPlayer(streamUrl: String, title: String) = Unit

actual fun getUrlQueryParameters(): Map<String, String> = emptyMap()

actual fun clearUrlQueryParameters() = Unit

actual fun togglePlatformFullscreen() = Unit

@Composable
actual fun VideoPlayer(
    state: PlayerViewState,
    actions: PlayerActions,
    modifier: Modifier
) {
    AndroidVideoPlayerContent(state = state, actions = actions, modifier = modifier)
}

private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@Composable
actual fun SystemFullscreenHandler(
    isFullscreen: Boolean,
    onFullscreenChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    DisposableEffect(isFullscreen, activity) {
        val window = activity?.window ?: return@DisposableEffect onDispose {}
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        insetsController.hide(WindowInsetsCompat.Type.systemBars())
        insetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        onDispose {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            insetsController.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}
