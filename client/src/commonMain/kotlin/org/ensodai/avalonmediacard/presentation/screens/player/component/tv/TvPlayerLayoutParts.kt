package org.ensodai.avalonmediacard.presentation.screens.player.component.tv

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Smile
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.player_settings_title
import org.ensodai.avalonmediacard.core.PlaybackController
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.LocalTvDrawerState
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions
import org.ensodai.avalonmediacard.presentation.screens.player.component.PremiumSeekBar
import org.ensodai.avalonmediacard.presentation.screens.player.component.pc.chat.WatchPartyChatPanel
import org.ensodai.avalonmediacard.presentation.screens.player.component.pc.formatTime
import org.ensodai.avalonmediacard.presentation.screens.player.component.pc.resolveEffectiveDuration
import org.ensodai.avalonmediacard.presentation.screens.player.component.reactions.WatchPartyReactionsBar
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerMode
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

private const val SWIPE_THRESHOLD_PX = 12f
private const val DEFAULT_SHELF_HEIGHT_DP = 240

internal class TvLayoutStateHolder {
    var isUiVisible by mutableStateOf(true)
    var showReactionsBar by mutableStateOf(false)
    var shelfState by mutableStateOf(TvShelfState.COLLAPSED)
    var showRatingPopup by mutableStateOf(false)
    var lastInteractionTrigger by mutableLongStateOf(0L)

    val isShelfExpanded: Boolean get() = shelfState == TvShelfState.EXPANDED

    fun wakeUpUi() {
        isUiVisible = true
        lastInteractionTrigger = Clock.System.now().toEpochMilliseconds()
    }
}

internal class TvPlayerFocusHolders {
    val playPause = FocusRequester()
    val settingsButton = FocusRequester()
    val watchedButton = FocusRequester()
    val ratingButton = FocusRequester()
    val participantsButton = FocusRequester()
    val playerDomain = FocusRequester()
    val mainInput = FocusRequester()
    val smileButton = FocusRequester()
    val reactionFirstItem = FocusRequester()
}

internal class TvBottomDockCallbacks(
    val onWakeUpUi: () -> Unit,
    val onToggleReactionsBar: () -> Unit,
    val onCloseReactionsBar: () -> Unit,
    val onShelfStateChange: (TvShelfState) -> Unit
)

@Suppress("LongParameterList")
@Composable
internal fun BoxScope.TvPlayerBottomDock(
    state: PlayerViewState,
    actions: PlayerActions,
    controller: PlaybackController,
    isUiVisible: Boolean,
    shelfState: TvShelfState,
    showReactionsBar: Boolean,
    focusHolders: TvPlayerFocusHolders,
    callbacks: TvBottomDockCallbacks
) {
    val isShelfExpanded = shelfState == TvShelfState.EXPANDED
    var shelfHeightPx by remember { mutableIntStateOf(0) }
    val shelfHeightDp = with(LocalDensity.current) { shelfHeightPx.toDp() }
    val columnOffsetY by animateDpAsState(
        targetValue = when {
            !state.hasEpisodesContext || isShelfExpanded -> 0.dp
            shelfHeightPx > 0 -> shelfHeightDp
            else -> DEFAULT_SHELF_HEIGHT_DP.dp
        },
        label = "columnOffsetY"
    )
    AnimatedVisibility(
        visible = isUiVisible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.BottomCenter)
    ) {
        TvBottomDockColumn(
            state, actions, controller, isShelfExpanded, showReactionsBar,
            focusHolders, callbacks, columnOffsetY
        ) { shelfHeightPx = it }
    }
}

@Suppress("LongParameterList")
@Composable
private fun TvBottomDockColumn(
    state: PlayerViewState,
    actions: PlayerActions,
    controller: PlaybackController,
    isShelfExpanded: Boolean,
    showReactionsBar: Boolean,
    focusHolders: TvPlayerFocusHolders,
    callbacks: TvBottomDockCallbacks,
    columnOffsetY: androidx.compose.ui.unit.Dp,
    onShelfMeasured: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .offset(y = columnOffsetY)
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount < -SWIPE_THRESHOLD_PX) callbacks.onShelfStateChange(TvShelfState.EXPANDED)
                    else if (dragAmount > SWIPE_THRESHOLD_PX) callbacks.onShelfStateChange(TvShelfState.COLLAPSED)
                }
            }
    ) {
        TvBottomControlsSection(state, actions, controller, isShelfExpanded, showReactionsBar, focusHolders, callbacks)
        if (state.hasEpisodesContext) {
            TvBottomEpisodeShelf(
                seasonEpisodes = state.seasonEpisodes,
                currentStreamId = state.currentStreamId,
                currentUrl = state.currentStreamUrl,
                currentEpisode = state.currentEpisode,
                onEpisodeClick = { actions.onEpisodeSelected(it) },
                upTarget = focusHolders.playPause,
                onFocusChanged = { hasFocus ->
                    callbacks.onShelfStateChange(if (hasFocus) TvShelfState.EXPANDED else TvShelfState.COLLAPSED)
                },
                modifier = Modifier.onSizeChanged { onShelfMeasured(it.height) }
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun TvBottomControlsSection(
    state: PlayerViewState,
    actions: PlayerActions,
    controller: PlaybackController,
    isShelfExpanded: Boolean,
    showReactionsBar: Boolean,
    focusHolders: TvPlayerFocusHolders,
    callbacks: TvBottomDockCallbacks
) {
    val duration = resolveEffectiveDuration(state.duration, controller.state)
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = if (isShelfExpanded) 6.dp else 16.dp)) {
        AnimatedVisibility(
            visible = !isShelfExpanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            if (duration > 0.0) {
                TvSeekAndTimeBlock(state, actions, controller, duration, showReactionsBar, focusHolders, callbacks)
            }
        }
        if (state.hasEpisodesContext) {
            TvEpisodeShelfExpander(
                isExpanded = isShelfExpanded,
                onClick = {
                    val next = if (isShelfExpanded) TvShelfState.COLLAPSED else TvShelfState.EXPANDED
                    callbacks.onShelfStateChange(next)
                }
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun TvSeekAndTimeBlock(
    state: PlayerViewState,
    actions: PlayerActions,
    controller: PlaybackController,
    duration: Double,
    showReactionsBar: Boolean,
    focusHolders: TvPlayerFocusHolders,
    callbacks: TvBottomDockCallbacks
) {
    val currentTime = controller.state.currentTime
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp)) {
        if (state.mode == PlayerMode.WATCH_PARTY) {
            Box(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp), contentAlignment = Alignment.BottomCenter) {
                WatchPartyReactionsBar(
                    isVisible = showReactionsBar,
                    firstItemFocusRequester = focusHolders.reactionFirstItem,
                    onDismissRequest = {
                        callbacks.onCloseReactionsBar()
                        val _ = focusHolders.smileButton.safeRequestFocus()
                    },
                    onSendReaction = { emoji -> callbacks.onWakeUpUi(); actions.onSendReaction(emoji) }
                )
            }
        }
        Box(modifier = Modifier.fillMaxWidth().focusGroup()) {
            PremiumSeekBar(
                currentTime = currentTime,
                duration = duration,
                bufferTime = currentTime + controller.state.bufferAheadSeconds,
                onSeek = { actions.onSeek(it) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        TvTimeAndReactionsRow(
            currentTime, duration, state.mode == PlayerMode.WATCH_PARTY,
            showReactionsBar, focusHolders.smileButton
        ) {
            callbacks.onWakeUpUi()
            callbacks.onToggleReactionsBar()
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun TvTimeAndReactionsRow(
    currentTime: Double,
    duration: Double,
    isWatchParty: Boolean,
    showReactionsBar: Boolean,
    smileFocusRequester: FocusRequester,
    onToggleReactions: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvalonText(
                text = formatTime(currentTime),
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            AvalonText(text = " / ${formatTime(duration)}", color = Color.White.copy(alpha = 0.55f), fontSize = 14.sp)
        }
        if (isWatchParty) {
            TvReactionsSmilePill(showReactionsBar, smileFocusRequester, onToggleReactions)
        }
        val remainingTime = (duration - currentTime).coerceAtLeast(0.0)
        AvalonText(text = "-${formatTime(remainingTime)}", color = Color.White.copy(alpha = 0.55f), fontSize = 13.sp)
    }
}

@Composable
private fun TvReactionsSmilePill(
    showReactionsBar: Boolean,
    focusRequester: FocusRequester,
    onClick: () -> Unit
) {
    val bgColor = if (showReactionsBar) {
        AvalonTheme.colors.primary.copy(alpha = 0.35f)
    } else {
        Color.White.copy(alpha = 0.12f)
    }
    Box(
        modifier = Modifier
            .size(34.dp)
            .focusRequester(focusRequester)
            .tvAndWebHoverEffect(
                scaleTarget = 1.15f,
                shape = CircleShape,
                activeBorderColor = AvalonTheme.colors.primary,
                activeBorderWidth = 2.dp,
                onClick = onClick
            )
            .clip(CircleShape)
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = Lucide.Smile,
            contentDescription = "Reactions",
            tint = if (showReactionsBar) AvalonTheme.colors.primary else Color.White,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
internal fun BoxScope.TvPlayerChatOverlay(
    state: PlayerViewState,
    actions: PlayerActions,
    isUiVisible: Boolean,
    isShelfExpanded: Boolean
) {
    val episodeTitle = state.displayTitleData.bottomText
        .takeIf { it.isNotBlank() && it != state.title }
    AnimatedVisibility(
        visible = state.mode == PlayerMode.WATCH_PARTY && isUiVisible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
            .align(Alignment.TopStart)
            .imePadding()
            .padding(top = 84.dp, bottom = if (isShelfExpanded) 220.dp else 100.dp, start = 24.dp)
            .focusProperties { left = FocusRequester.Cancel }
    ) {
        WatchPartyChatPanel(
            chatState = state.chatState,
            actions = actions.chat,
            episodeTitle = episodeTitle
        )
    }
}

@Composable
internal fun TvPlayerTopBarContent(
    state: PlayerViewState,
    actions: PlayerActions,
    controller: PlaybackController,
    uiState: TvLayoutStateHolder,
    focusHolders: TvPlayerFocusHolders
) {
    val tvDrawerState = LocalTvDrawerState.current
    val settingsTitle = stringResource(Res.string.player_settings_title)
    val hasCustomTracks = controller.selectedAudioTrack != null || controller.selectedSubtitleTrack != null
    val currentEpisode = state.currentEpisode
    val titleData = state.displayTitleData

    TvPlayerTopBar(
        topText = titleData.topText,
        bottomText = titleData.bottomText,
        onClose = { actions.onCloseClicked() },
        onOpenSettings = {
            uiState.wakeUpUi()
            val screen = PlayerSettingsDrawerScreen(
                settingsTitle, focusHolders.settingsButton, state, controller, actions
            )
            tvDrawerState.open(screen = screen, caller = focusHolders.settingsButton)
        },
        hasCustomAudioOrSubtitle = hasCustomTracks,
        currentEpisode = currentEpisode,
        onToggleEpisodeWatched = currentEpisode?.let { ep ->
            { uiState.wakeUpUi(); actions.onToggleEpisodeWatched(ep) }
        },
        onRateEpisode = { uiState.wakeUpUi(); uiState.showRatingPopup = true },
        settingsFocusRequester = focusHolders.settingsButton,
        watchedFocusRequester = focusHolders.watchedButton,
        ratingFocusRequester = focusHolders.ratingButton,
        isWatchParty = state.mode == PlayerMode.WATCH_PARTY,
        participants = state.watchRoomParticipants,
        currentUserId = state.currentUserId,
        isParticipantsExpanded = state.isParticipantsPanelVisible,
        onToggleParticipantsExpanded = { uiState.wakeUpUi(); actions.onToggleParticipantsPanel() },
        isLocalBuffering = controller.state.isBuffering,
        participantsFocusRequester = focusHolders.participantsButton
    )
}
