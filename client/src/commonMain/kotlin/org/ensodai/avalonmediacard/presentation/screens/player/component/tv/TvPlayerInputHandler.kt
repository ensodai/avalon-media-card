package org.ensodai.avalonmediacard.presentation.screens.player.component.tv

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import org.ensodai.avalonmediacard.core.PlaybackController
import org.ensodai.avalonmediacard.presentation.navigation.AvalonBackHandler
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions

private class TvInputNavigationConfig(
    val isUiVisible: Boolean,
    val isShelfVisible: Boolean,
    val isChatVisible: Boolean,
    val isParticipantsVisible: Boolean,
    val isReactionsVisible: Boolean,
    val onCloseReactions: () -> Unit,
    val onCloseParticipants: () -> Unit,
    val onCloseChat: () -> Unit,
    val onCloseShelf: () -> Unit,
    val onHideUi: () -> Unit,
    val onClosePlayer: () -> Unit
)

/**
 * Обработчик клавиш пульта (D-Pad) и удержания фокуса на ТВ.
 */
@Composable
fun TvPlayerInputHandler(
    actions: PlayerActions,
    controller: PlaybackController,
    isUiVisible: Boolean,
    isShelfVisible: Boolean,
    isChatVisible: Boolean = false,
    isChatInputFocused: Boolean = false,
    isParticipantsVisible: Boolean = false,
    isReactionsVisible: Boolean = false,
    onCloseChat: () -> Unit = {},
    onCloseParticipants: () -> Unit = {},
    onCloseReactions: () -> Unit = {},
    onWakeUpUi: () -> Unit,
    onHideUi: () -> Unit,
    onToggleShelf: () -> Unit,
    onCloseShelf: () -> Unit,
    onClosePlayer: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val navConfig = TvInputNavigationConfig(
        isUiVisible = isUiVisible,
        isShelfVisible = isShelfVisible,
        isChatVisible = isChatVisible,
        isParticipantsVisible = isParticipantsVisible,
        isReactionsVisible = isReactionsVisible,
        onCloseReactions = onCloseReactions,
        onCloseParticipants = onCloseParticipants,
        onCloseChat = onCloseChat,
        onCloseShelf = onCloseShelf,
        onHideUi = onHideUi,
        onClosePlayer = onClosePlayer
    )

    AvalonBackHandler(enabled = true) {
        dismissTopOverlayOrClose(navConfig)
    }

    Box(
        modifier = modifier
            .focusRequester(focusRequester)
            .focusable(enabled = !isUiVisible)
            .onPreviewKeyEvent { event ->
                handleTvPreviewKeyEvent(
                    event = event,
                    isChatInputFocused = isChatInputFocused,
                    onWakeUpUi = onWakeUpUi,
                    actions = actions,
                    navConfig = navConfig
                )
            }
    ) {
        content()
    }
}

private fun dismissTopOverlayOrClose(config: TvInputNavigationConfig) {
    when {
        config.isReactionsVisible -> config.onCloseReactions()
        config.isParticipantsVisible -> config.onCloseParticipants()
        config.isChatVisible -> config.onCloseChat()
        config.isShelfVisible -> config.onCloseShelf()
        config.isUiVisible -> config.onHideUi()
        else -> config.onClosePlayer()
    }
}

private fun handleTvPreviewKeyEvent(
    event: KeyEvent,
    isChatInputFocused: Boolean,
    onWakeUpUi: () -> Unit,
    actions: PlayerActions,
    navConfig: TvInputNavigationConfig
): Boolean {
    if (isChatInputFocused || event.type != KeyEventType.KeyDown) return false
    if (event.key != Key.Back && event.key != Key.Escape) {
        onWakeUpUi()
    }
    return if (!navConfig.isUiVisible) {
        handleHiddenUiKey(event.key, actions, navConfig)
    } else {
        handleVisibleUiKey(event.key, actions, navConfig)
    }
}

private fun handleHiddenUiKey(
    key: Key,
    actions: PlayerActions,
    navConfig: TvInputNavigationConfig
): Boolean = when (key) {
    Key.DirectionCenter, Key.Enter,
    Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight -> true
    Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> {
        actions.onPlayPauseClicked()
        true
    }
    Key.Escape -> {
        navConfig.onClosePlayer()
        true
    }
    else -> false
}

private fun handleVisibleUiKey(
    key: Key,
    actions: PlayerActions,
    navConfig: TvInputNavigationConfig
): Boolean = when (key) {
    Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> {
        actions.onPlayPauseClicked()
        true
    }
    Key.Escape -> {
        dismissTopOverlayOrClose(navConfig)
        true
    }
    else -> false
}
