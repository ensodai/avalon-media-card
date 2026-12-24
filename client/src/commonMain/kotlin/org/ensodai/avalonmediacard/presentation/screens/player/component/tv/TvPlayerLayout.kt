package org.ensodai.avalonmediacard.presentation.screens.player.component.tv

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay
import org.ensodai.avalonmediacard.core.PlaybackController
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalContentFocusRequester
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.TvEpisodeRatingPopup
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.focusDomain
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.LocalTvDrawerState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.TvDrawerNavigator
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions
import org.ensodai.avalonmediacard.presentation.screens.player.component.PlayerCenterOverlays
import org.ensodai.avalonmediacard.presentation.screens.player.component.reactions.WatchPartyReactionOverlay
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerMode
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState
import kotlin.time.Duration.Companion.milliseconds

private const val REACTIONS_FOCUS_DELAY_MS = 50L
private const val UI_AUTO_HIDE_DELAY_MS = 5000L
private const val MAX_EPISODE_RATING = 10

/**
 * Специализированная верстка плеера под ТВ-таргет (D-Pad и выезжающие ТВ-шторки).
 */
@Composable
fun TvPlayerLayout(
    state: PlayerViewState,
    actions: PlayerActions,
    controller: PlaybackController,
    videoSurface: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val tvDrawerState = LocalTvDrawerState.current
    val uiState = remember { TvLayoutStateHolder() }
    val focusHolders = remember { TvPlayerFocusHolders() }

    TvPlayerFocusEffects(tvDrawerState, uiState, focusHolders)
    TvPlayerAutoHideEffect(state, controller, tvDrawerState, uiState)

    CompositionLocalProvider(LocalContentFocusRequester provides focusHolders.playerDomain) {
        TvPlayerInputContainer(state, actions, controller, uiState, focusHolders, modifier) {
            TvPlayerStageContent(state, actions, controller, videoSurface, uiState, focusHolders)
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun TvPlayerInputContainer(
    state: PlayerViewState,
    actions: PlayerActions,
    controller: PlaybackController,
    uiState: TvLayoutStateHolder,
    focusHolders: TvPlayerFocusHolders,
    modifier: Modifier,
    content: @Composable () -> Unit
) {
    TvPlayerInputHandler(
        actions = actions,
        controller = controller,
        isUiVisible = uiState.isUiVisible,
        isShelfVisible = uiState.isShelfExpanded,
        isChatVisible = state.chatState.isVisible,
        isChatInputFocused = state.chatState.isInputFocused,
        isParticipantsVisible = state.isParticipantsPanelVisible,
        isReactionsVisible = uiState.showReactionsBar,
        onCloseChat = { actions.chat.onToggleChatVisibility() },
        onCloseParticipants = { actions.onToggleParticipantsPanel() },
        onCloseReactions = { uiState.showReactionsBar = false; focusHolders.smileButton.safeRequestFocus().let { } },
        onWakeUpUi = { uiState.wakeUpUi() },
        onHideUi = { uiState.isUiVisible = false },
        onToggleShelf = {
            uiState.shelfState = if (uiState.isShelfExpanded) TvShelfState.COLLAPSED else TvShelfState.EXPANDED
        },
        onCloseShelf = { uiState.shelfState = TvShelfState.COLLAPSED },
        onClosePlayer = { actions.onCloseClicked() },
        focusRequester = focusHolders.mainInput,
        modifier = modifier.fillMaxSize().background(Color.Black),
        content = content
    )
}

@Composable
private fun TvPlayerFocusEffects(
    tvDrawerState: TvDrawerNavigator,
    uiState: TvLayoutStateHolder,
    focusHolders: TvPlayerFocusHolders
) {
    LaunchedEffect(uiState.showReactionsBar) {
        if (uiState.showReactionsBar) {
            delay(REACTIONS_FOCUS_DELAY_MS.milliseconds)
            focusHolders.reactionFirstItem.safeRequestFocus().let { }
        }
    }
    var wasDrawerOpen by remember { mutableStateOf(false) }
    LaunchedEffect(tvDrawerState.isOpen) {
        if (tvDrawerState.isOpen) {
            wasDrawerOpen = true
        } else if (wasDrawerOpen) {
            wasDrawerOpen = false
            uiState.wakeUpUi()
            focusHolders.settingsButton.safeRequestFocus().let { }
        }
    }
    LaunchedEffect(uiState.isUiVisible) {
        val target = if (uiState.isUiVisible) focusHolders.playPause else focusHolders.mainInput
        target.safeRequestFocus().let { }
    }
}

@Composable
private fun TvPlayerAutoHideEffect(
    state: PlayerViewState,
    controller: PlaybackController,
    tvDrawerState: TvDrawerNavigator,
    uiState: TvLayoutStateHolder
) {
    LaunchedEffect(
        uiState.isUiVisible,
        controller.state.isPlaying,
        uiState.isShelfExpanded,
        state.chatState.isInputFocused,
        state.isParticipantsPanelVisible,
        uiState.showReactionsBar,
        uiState.lastInteractionTrigger
    ) {
        val canAutoHide = uiState.isUiVisible && controller.state.isPlaying
        val hasModalOpen = tvDrawerState.isOpen || uiState.isShelfExpanded || state.chatState.isInputFocused
        val hasPartyPopup = state.isParticipantsPanelVisible || uiState.showReactionsBar
        if (canAutoHide && !hasModalOpen && !hasPartyPopup) {
            delay(UI_AUTO_HIDE_DELAY_MS.milliseconds)
            uiState.isUiVisible = false
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun TvPlayerStageContent(
    state: PlayerViewState,
    actions: PlayerActions,
    controller: PlaybackController,
    videoSurface: @Composable () -> Unit,
    uiState: TvLayoutStateHolder,
    focusHolders: TvPlayerFocusHolders
) {
    val dockCallbacks = remember(uiState) {
        TvBottomDockCallbacks(
            onWakeUpUi = { uiState.wakeUpUi() },
            onToggleReactionsBar = { uiState.showReactionsBar = !uiState.showReactionsBar },
            onCloseReactionsBar = { uiState.showReactionsBar = false },
            onShelfStateChange = { uiState.shelfState = it }
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .focusDomain(domainRequester = focusHolders.playerDomain, fallbackRequester = focusHolders.playPause)
    ) {
        videoSurface()
        PlayerCenterOverlays(
            controller = controller,
            url = state.currentStreamUrl,
            title = state.title,
            errorOverride = state.errorMessage,
            onTap = { uiState.isUiVisible = !uiState.isUiVisible },
            modifier = Modifier.fillMaxSize()
        )
        TvPlayerCenterOverlay(
            state, actions, controller,
            uiState.isUiVisible && !uiState.isShelfExpanded,
            focusHolders.playPause
        )
        TvPlayerTopBarOverlay(state, actions, controller, uiState, focusHolders)
        TvPlayerBottomDock(
            state, actions, controller, uiState.isUiVisible,
            uiState.shelfState, uiState.showReactionsBar, focusHolders, dockCallbacks
        )
        TvPlayerAuxiliaryOverlays(state, actions, uiState, focusHolders)
    }
}

@Composable
private fun BoxScope.TvPlayerCenterOverlay(
    state: PlayerViewState,
    actions: PlayerActions,
    controller: PlaybackController,
    visible: Boolean,
    playPauseFocusRequester: FocusRequester
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.Center)
    ) {
        val playlist = state.playlist
        val currentIndex = playlist.indexOfFirst { it.url == state.currentStreamUrl }
        val prevEp = if (currentIndex > 0) playlist.getOrNull(currentIndex - 1) else null
        val nextEp = if (currentIndex in 0 until playlist.size - 1) playlist.getOrNull(currentIndex + 1) else null
        TvPlayerCenterControls(
            controller = controller,
            hasEpisodesContext = state.hasEpisodesContext,
            prevEpisode = prevEp,
            nextEpisode = nextEp,
            onSelectEpisode = { actions.onEpisodeSelected(it) },
            playPauseFocusRequester = playPauseFocusRequester,
            onPlayPauseClick = { actions.onPlayPauseClicked() },
            onSeek = { actions.onSeek(it) }
        )
    }
}

@Composable
private fun BoxScope.TvPlayerTopBarOverlay(
    state: PlayerViewState,
    actions: PlayerActions,
    controller: PlaybackController,
    uiState: TvLayoutStateHolder,
    focusHolders: TvPlayerFocusHolders
) {
    AnimatedVisibility(
        visible = uiState.isUiVisible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.TopCenter)
    ) {
        TvPlayerTopBarContent(state, actions, controller, uiState, focusHolders)
    }
}

@Composable
private fun BoxScope.TvPlayerAuxiliaryOverlays(
    state: PlayerViewState,
    actions: PlayerActions,
    uiState: TvLayoutStateHolder,
    focusHolders: TvPlayerFocusHolders
) {
    val currentEpisode = state.currentEpisode
    if (uiState.showRatingPopup && currentEpisode != null) {
        TvEpisodeRatingPopup(
            currentRating = currentEpisode.userRating,
            maxRating = MAX_EPISODE_RATING,
            callerFocusRequester = focusHolders.ratingButton,
            onDismiss = { uiState.wakeUpUi(); uiState.showRatingPopup = false },
            onRate = { newRating ->
                uiState.wakeUpUi()
                actions.onRateEpisode(currentEpisode, newRating)
                uiState.showRatingPopup = false
            }
        )
    }
    TvPlayerChatOverlay(state, actions, uiState.isUiVisible, uiState.isShelfExpanded)
    if (state.mode == PlayerMode.WATCH_PARTY) {
        WatchPartyReactionOverlay(lastReaction = state.lastReaction, modifier = Modifier.fillMaxSize())
    }
}
