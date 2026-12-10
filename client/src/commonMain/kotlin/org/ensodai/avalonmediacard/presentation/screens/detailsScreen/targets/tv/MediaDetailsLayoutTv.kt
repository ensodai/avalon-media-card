package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.tv

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalDensity
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalRootOverlay
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.playerSlot.PlayerSectionSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.viewState.DetailsViewState
import org.ensodai.avalonmediacard.presentation.screens.player.launchPlayerOverlay
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerInitParams
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerMode
import org.ensodai.avalonmediacard.presentation.screens.watchParty.WatchPartyScreen
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyStep

private val logger = AppLogging.logger("MediaDetailsLayoutTv")

private const val TV_SCROLL_THRESHOLD_RATIO = 0.3f
private const val HALF_DIVISOR = 2f
private const val PIVOT_HEADER = 0.90f
private const val PIVOT_SEASONS_HEADER = 0.08f
private const val BANNER_MIN_TOP_RATIO = 0.04f
private const val BANNER_MAX_BOTTOM_RATIO = 0.88f
private const val PIVOT_BANNER = 0.25f
private const val EPISODES_MIN_TOP_RATIO = 0.45f
private const val EPISODES_BOTTOM_THRESHOLD_RATIO = 0.88f
private const val PIVOT_EPISODES_UP = 0.65f
private const val PIVOT_MIDDLE = 0.35f
private const val PIVOT_BOTTOM = 0.38f

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
fun MediaDetailsLayoutTv(
    modifier: Modifier = Modifier,
    state: DetailsViewState,
    onAction: (Action) -> Unit,
    onClosePlayer: (() -> Unit)? = null,
    onRequestOtherSource: (() -> Unit)? = null,
    onCloseSources: (() -> Unit)? = null,
    onSelectSource: (
        (
            providerId: String,
            sourceId: String,
            seasonNumber: Int?,
            episodeNumber: Int?,
            onComplete: () -> Unit
        ) -> Unit
    )? = null,
    onRefreshSources: (() -> Unit)? = null,
    onOpenWatchParty: ((step: WatchPartyStep, roomId: Uuid?) -> Unit)? = null,
    onCloseWatchParty: (() -> Unit)? = null,
) {
    val isPlayerOpen = state.playerState !is DetailsViewState.PlayerState.Idle
    val scrollState = rememberScrollState()
    val backgroundColor = AvalonTheme.colors.background
    val buttonsFocusRequester = remember { FocusRequester() }
    val focusZone = remember { mutableStateOf(TvFocusZone.HEADER) }
    val callbacks = TvLayoutCallbacks(
        onAction, onClosePlayer, onRequestOtherSource, onCloseSources,
        onSelectSource, onRefreshSources, onOpenWatchParty, onCloseWatchParty
    )

    TvDetailsFocusEffects(state, isPlayerOpen, buttonsFocusRequester)
    val dynamicSpec = rememberTvBringIntoViewSpec(focusZone)

    BoxWithConstraints(modifier = modifier.fillMaxSize().background(backgroundColor)) {
        val screenHeight = maxHeight
        val scrollThresholdPx = with(LocalDensity.current) { (maxHeight * TV_SCROLL_THRESHOLD_RATIO).toPx() }
        val isDescriptionVisible = focusZone.value != TvFocusZone.HEADER || scrollState.value > scrollThresholdPx

        TvDetailsBackdropLayer(state, screenHeight, scrollState.value, backgroundColor)
        CompositionLocalProvider(LocalBringIntoViewSpec provides dynamicSpec) {
            TvDetailsScrollContent(
                state = state,
                callbacks = callbacks,
                scrollState = scrollState,
                screenHeight = screenHeight,
                buttonsFocusRequester = buttonsFocusRequester,
                focusZone = focusZone,
                isDescriptionVisible = isDescriptionVisible
            )
        }
        TvDetailsOverlays(state, callbacks, buttonsFocusRequester, isPlayerOpen)
    }
}

@Composable
private fun TvDetailsFocusEffects(
    state: DetailsViewState,
    isPlayerOpen: Boolean,
    buttonsFocusRequester: FocusRequester
) {
    val hasButtons = state.playButtons?.state?.data != null || state.collectionButtons?.state?.data != null
    LaunchedEffect(isPlayerOpen) {
        logger.d { "🎬 [DETAILS] LaunchedEffect(isPlayerOpen=$isPlayerOpen)" }
        if (!isPlayerOpen) {
            logger.d {
                "🎬 [DETAILS] Экран деталей открыт / плеер закрыт -> " +
                    "запрашиваем buttonsFocusRequester.requestFocus()..."
            }
            val focused = buttonsFocusRequester.safeRequestFocus()
            logger.d { "🎬 [DETAILS] buttonsFocusRequester.requestFocus() результат: $focused" }
        }
    }
    LaunchedEffect(hasButtons) {
        if (hasButtons && !isPlayerOpen) {
            val focused = buttonsFocusRequester.safeRequestFocus()
            logger.d { "🎬 [DETAILS] Подстраховка hasButtons -> результат: $focused" }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun rememberTvBringIntoViewSpec(focusZone: State<TvFocusZone>): BringIntoViewSpec = remember {
    object : BringIntoViewSpec {
        override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
            computeTvScrollDistance(focusZone.value, offset, size, containerSize)
    }
}

private fun computeTvScrollDistance(
    zone: TvFocusZone,
    offset: Float,
    size: Float,
    containerSize: Float
): Float {
    val elementCenter = offset + (size / HALF_DIVISOR)
    return when (zone) {
        TvFocusZone.HEADER -> elementCenter - (containerSize * PIVOT_HEADER)
        TvFocusZone.SEASONS_HEADER -> elementCenter - (containerSize * PIVOT_SEASONS_HEADER)
        TvFocusZone.SEASONS_BANNER -> computeBannerScrollDistance(offset, size, containerSize, elementCenter)
        TvFocusZone.SEASONS_EPISODES -> computeEpisodesScrollDistance(offset, size, containerSize, elementCenter)
        TvFocusZone.MIDDLE -> elementCenter - (containerSize * PIVOT_MIDDLE)
        TvFocusZone.BOTTOM -> elementCenter - (containerSize * PIVOT_BOTTOM)
    }
}

private fun computeBannerScrollDistance(
    offset: Float,
    size: Float,
    containerSize: Float,
    elementCenter: Float
): Float {
    val minTop = containerSize * BANNER_MIN_TOP_RATIO
    val maxBottom = containerSize * BANNER_MAX_BOTTOM_RATIO
    return if (offset >= minTop && (offset + size) <= maxBottom) {
        0f
    } else {
        elementCenter - (containerSize * PIVOT_BANNER)
    }
}

private fun computeEpisodesScrollDistance(
    offset: Float,
    size: Float,
    containerSize: Float,
    elementCenter: Float
): Float {
    val minTop = containerSize * EPISODES_MIN_TOP_RATIO
    val bottomThreshold = containerSize * EPISODES_BOTTOM_THRESHOLD_RATIO
    return when {
        offset >= minTop && (offset + size) <= bottomThreshold -> 0f
        offset < minTop -> elementCenter - (containerSize * PIVOT_EPISODES_UP)
        else -> (offset + size) - bottomThreshold
    }
}

@Composable
private fun TvDetailsOverlays(
    state: DetailsViewState,
    callbacks: TvLayoutCallbacks,
    buttonsFocusRequester: FocusRequester,
    isPlayerOpen: Boolean
) {
    if (isPlayerOpen) {
        PlayerSectionSlot(
            mediaKey = state.mediaKey,
            seriesTitle = state.header?.state?.data?.title.orEmpty(),
            playerState = state.playerState,
            onClose = { callbacks.onClosePlayer?.invoke() },
            onRequestOtherSource = callbacks.onRequestOtherSource,
            onAction = callbacks.onAction
        )
    }
    TvWatchPartyOverlay(
        state = state,
        callbacks = callbacks,
        buttonsFocusRequester = buttonsFocusRequester
    )
}

@Composable
private fun TvWatchPartyOverlay(
    state: DetailsViewState,
    callbacks: TvLayoutCallbacks,
    buttonsFocusRequester: FocusRequester
) {
    val rootOverlay = LocalRootOverlay.current
    WatchPartyScreen(
        isVisible = state.isWatchPartyOpen,
        mediaKey = state.mediaKey,
        mediaTitle = state.header?.state?.data?.title,
        mediaSourcesList = state.mediaSourcesList,
        torrentInspectorState = state.torrentInspector?.state,
        onRefreshSources = callbacks.onRefreshSources,
        onAction = callbacks.onAction,
        initialStep = state.watchPartyInitialStep,
        initialRoomId = state.watchPartyRoomId,
        callerFocusRequester = buttonsFocusRequester,
        onClose = { callbacks.onCloseWatchParty?.invoke() },
        onStartPlayback = { roomId, season, episode, startPositionSeconds ->
            callbacks.onCloseWatchParty?.invoke()
            launchPlayerOverlay(
                rootOverlay = rootOverlay,
                params = PlayerInitParams(
                    title = state.header?.state?.data?.title ?: "Watch Party",
                    seriesTitle = state.header?.state?.data?.title,
                    mediaKey = state.mediaKey,
                    targetSeason = season,
                    targetEpisode = episode,
                    startPositionSeconds = startPositionSeconds,
                    mode = PlayerMode.WATCH_PARTY,
                    watchRoomId = roomId,
                    isHost = true
                ),
                onReturnToLobby = { retRoomId ->
                    callbacks.onOpenWatchParty?.invoke(WatchPartyStep.LOBBY, retRoomId)
                }
            )
        }
    )
}

enum class TvFocusZone {
    HEADER,
    MIDDLE,
    SEASONS_HEADER,
    SEASONS_BANNER,
    SEASONS_EPISODES,
    BOTTOM
}
