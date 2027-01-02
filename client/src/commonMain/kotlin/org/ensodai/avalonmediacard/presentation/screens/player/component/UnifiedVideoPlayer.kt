package org.ensodai.avalonmediacard.presentation.screens.player.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.ensodai.avalonmediacard.core.PlaybackController
import org.ensodai.avalonmediacard.core.SystemFullscreenHandler
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions
import org.ensodai.avalonmediacard.presentation.screens.player.component.pc.EpisodeAutoScrollEffect
import org.ensodai.avalonmediacard.presentation.screens.player.component.pc.PlayerBottomBar
import org.ensodai.avalonmediacard.presentation.screens.player.component.pc.PlayerInputHandler
import org.ensodai.avalonmediacard.presentation.screens.player.component.pc.PlayerRightPanelOverlay
import org.ensodai.avalonmediacard.presentation.screens.player.component.pc.PlayerTopBar
import org.ensodai.avalonmediacard.presentation.screens.player.component.pc.UnifiedVideoPlayerLayout
import org.ensodai.avalonmediacard.presentation.screens.player.component.pc.chat.WatchPartyChatPanel
import org.ensodai.avalonmediacard.presentation.screens.player.component.reactions.WatchPartyReactionOverlay
import org.ensodai.avalonmediacard.presentation.screens.player.component.reactions.WatchPartyReactionsControl
import org.ensodai.avalonmediacard.presentation.screens.player.component.tv.TvPlayerLayout
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerMode
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState
import kotlin.time.Duration.Companion.milliseconds

private const val MOUSE_IDLE_HIDE_MS = 3000L

@Composable
fun UnifiedVideoPlayer(
    state: PlayerViewState,
    actions: PlayerActions,
    controller: PlaybackController,
    videoSurface: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    SystemFullscreenHandler(
        isFullscreen = state.isFullscreen,
        onFullscreenChange = { actions.onFullscreenChanged(it) }
    )

    val deviceTarget = LocalDeviceTarget.current
    if (deviceTarget.isTv || deviceTarget.isTouch) {
        TvPlayerLayout(
            state = state,
            actions = actions,
            controller = controller,
            videoSurface = videoSurface,
            modifier = modifier
        )
    } else {
        DesktopVideoPlayer(
            state = state,
            actions = actions,
            controller = controller,
            videoSurface = videoSurface,
            modifier = modifier
        )
    }
}

@Composable
private fun DesktopVideoPlayer(
    state: PlayerViewState,
    actions: PlayerActions,
    controller: PlaybackController,
    videoSurface: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    var mouseActivityTrigger by remember { mutableIntStateOf(0) }
    var isMouseActive by remember { mutableStateOf(true) }
    var isMenuOpen by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(mouseActivityTrigger, state.chatState.isInputFocused, isMenuOpen) {
        isMouseActive = true
        if (!state.chatState.isInputFocused && !isMenuOpen) {
            delay(MOUSE_IDLE_HIDE_MS.milliseconds)
            isMouseActive = false
        }
    }

    val showUiOverlay = isMouseActive || state.chatState.isInputFocused || isMenuOpen
    PlayerInputHandler(
        state = state,
        actions = actions,
        controller = controller,
        showUiOverlay = showUiOverlay,
        onFullscreenToggle = { actions.onToggleFullscreen() },
        onMouseMoved = { _, _ -> mouseActivityTrigger++ },
        focusRequester = focusRequester,
        modifier = modifier.fillMaxSize().background(Color.Black)
    ) {
        DesktopPlayerLayoutContent(
            state = state,
            actions = actions,
            controller = controller,
            showUiOverlay = showUiOverlay,
            onMenuOpenChanged = { isMenuOpen = it },
            videoSurface = videoSurface
        )
    }
}

@Composable
private fun DesktopPlayerLayoutContent(
    state: PlayerViewState,
    actions: PlayerActions,
    controller: PlaybackController,
    showUiOverlay: Boolean,
    onMenuOpenChanged: (Boolean) -> Unit,
    videoSurface: @Composable () -> Unit
) {
    val episodesListState = rememberLazyListState()
    val episodesTabState = rememberLazyListState()
    val showEpisodesPanel = state.hasEpisodesContext && showUiOverlay
    val showChatPanel = state.mode == PlayerMode.WATCH_PARTY && showUiOverlay
    val rightPadding by animateDpAsState(if (showEpisodesPanel) 360.dp + 48.dp else 24.dp, label = "topBarRightPadding")

    UnifiedVideoPlayerLayout(
        showUiOverlay = showUiOverlay,
        videoSurface = videoSurface,
        centerOverlays = {
            PlayerCenterOverlays(
                controller = controller,
                state = state,
                areControlsVisible = showUiOverlay,
                onTap = { actions.onPlayPauseClicked() },
                modifier = Modifier.fillMaxSize()
            )
        },
        topBar = { PlayerTopBar(state, actions, rightPadding) },
        bottomBar = { PlayerBottomBar(state, actions, controller, onMenuOpenChanged = onMenuOpenChanged) },
        reactionOverlay = {
            if (state.mode == PlayerMode.WATCH_PARTY) {
                WatchPartyReactionOverlay(state.lastReaction, Modifier.fillMaxSize())
            }
        },
        leftPanelOverlay = { DesktopLeftChatOverlay(showChatPanel, state, actions) },
        rightPanelOverlay = {
            DesktopRightEpisodesOverlay(showEpisodesPanel, state, episodesListState, episodesTabState, actions)
        }
    )
}

@Composable
private fun BoxScope.DesktopRightEpisodesOverlay(
    showEpisodesPanel: Boolean,
    state: PlayerViewState,
    episodesListState: androidx.compose.foundation.lazy.LazyListState,
    episodesTabState: androidx.compose.foundation.lazy.LazyListState,
    actions: PlayerActions
) {
    EpisodeAutoScrollEffect(
        seasonEpisodes = state.seasonEpisodes,
        currentStreamId = state.currentStreamId,
        currentUrl = state.currentStreamUrl,
        currentEpisode = state.currentEpisode,
        listState = episodesListState,
        isVisible = showEpisodesPanel
    )
    PlayerRightPanelOverlay(
        showEpisodes = showEpisodesPanel,
        seasonEpisodes = state.seasonEpisodes,
        currentStreamId = state.currentStreamId,
        url = state.currentStreamUrl,
        isLoadingEpisodes = false,
        listState = episodesListState,
        tabState = episodesTabState,
        onEpisodeClick = { actions.onEpisodeSelected(it) }
    )
}

@Composable
private fun BoxScope.DesktopLeftChatOverlay(
    showChatPanel: Boolean,
    state: PlayerViewState,
    actions: PlayerActions
) {
    val episodeTitle = state.displayTitleData.bottomText
        .takeIf { it.isNotBlank() && it != state.title }
    AnimatedVisibility(
        visible = showChatPanel,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(top = 84.dp, bottom = 100.dp, start = 24.dp)
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WatchPartyChatPanel(
                chatState = state.chatState,
                actions = actions.chat,
                episodeTitle = episodeTitle
            )
            WatchPartyReactionsControl(onSendReaction = actions.onSendReaction)
        }
    }
}
