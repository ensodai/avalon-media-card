package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.web

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.uuid.Uuid
import kotlinx.coroutines.delay
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.presentation.LocalSidebarInset
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalRootOverlay
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.carouselsSlot.CarouselsSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.commentsSlot.CommentsSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.continueWatchingSlot.ContinueWatchingSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.mediaSourcesSlot.MediaSourcesSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.playerSlot.PlayerSectionSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.web.components.WebCastSection
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.web.components.WebHeroSection
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.web.components.WebTvSeasonsSection
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.viewState.DetailsViewState
import org.ensodai.avalonmediacard.presentation.screens.player.launchPlayerOverlay
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerInitParams
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerMode
import org.ensodai.avalonmediacard.presentation.screens.watchParty.WatchPartyScreen
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyStep

private const val HERO_HEIGHT_SCREEN_RATIO = 0.88f
private const val HERO_SYNC_GRACE_MS = 300L

private data class WebLayoutCallbacks(
    val onAction: (Action) -> Unit,
    val onClosePlayer: (() -> Unit)?,
    val onRequestOtherSource: (() -> Unit)?,
    val onCloseSources: (() -> Unit)?,
    val onSelectSource: (
        (
            providerId: String,
            sourceId: String,
            seasonNumber: Int?,
            episodeNumber: Int?,
            onComplete: () -> Unit
        ) -> Unit
    )?,
    val onRefreshSources: (() -> Unit)?,
    val onOpenWatchParty: ((step: WatchPartyStep, roomId: Uuid?) -> Unit)?,
    val onCloseWatchParty: (() -> Unit)?
)

@Composable
fun MediaDetailsLayoutWeb(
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
    val scrollState = rememberScrollState()
    val primaryFocusRequester = remember { FocusRequester() }
    val isPlayerOpen = state.playerState !is DetailsViewState.PlayerState.Idle
    val isHeroReady = rememberWebHeroVisibility(state)
    val callbacks = WebLayoutCallbacks(
        onAction, onClosePlayer, onRequestOtherSource, onCloseSources,
        onSelectSource, onRefreshSources, onOpenWatchParty, onCloseWatchParty
    )

    LaunchedEffect(isPlayerOpen, isHeroReady) {
        if (!isPlayerOpen && isHeroReady) {
            primaryFocusRequester.safeRequestFocus().let { }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val heroHeight = (maxHeight * HERO_HEIGHT_SCREEN_RATIO).coerceIn(720.dp, 920.dp)
        WebDetailsScrollBody(
            state = state,
            callbacks = callbacks,
            scrollState = scrollState,
            heroHeight = heroHeight,
            isHeroReady = isHeroReady,
            primaryFocusRequester = primaryFocusRequester
        )
        WebDetailsOverlays(state = state, callbacks = callbacks)
    }
}

@Composable
private fun rememberWebHeroVisibility(state: DetailsViewState): Boolean {
    val isCoreReady = state.header?.state?.isInitialLoading != true &&
        state.description?.state?.isInitialLoading != true &&
        !state.header?.state?.data?.title.isNullOrBlank()
    val areActionsReady = state.playButtons?.state?.isInitialLoading != true &&
        state.collectionButtons?.state?.isInitialLoading != true &&
        state.userActions?.state?.isInitialLoading != true
    var graceElapsed by remember { mutableStateOf(false) }

    LaunchedEffect(isCoreReady) {
        if (isCoreReady) {
            delay(HERO_SYNC_GRACE_MS)
            graceElapsed = true
        }
    }
    return isCoreReady && (areActionsReady || graceElapsed)
}

internal fun DetailsViewState.resolveSeasonsSlotState(): SlotUiState<SlotData.TvSeasons>? =
    if (mediaKey.type == EntityType.TV) {
        tvSeasons?.state ?: SlotUiState(isLoading = true)
    } else {
        tvSeasons?.state?.takeIf { it.data?.seasons?.isNotEmpty() == true }
    }

@Composable
private fun WebDetailsScrollBody(
    state: DetailsViewState,
    callbacks: WebLayoutCallbacks,
    scrollState: ScrollState,
    heroHeight: Dp,
    isHeroReady: Boolean,
    primaryFocusRequester: FocusRequester
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(bottom = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        WebHeroSection(
            headerData = state.header?.state?.data,
            descriptionData = state.description?.state?.data,
            playButtons = state.playButtons?.state?.data,
            collectionButtons = state.collectionButtons?.state?.data,
            userActions = state.userActions?.state?.data,
            isHeroReady = isHeroReady,
            onAction = callbacks.onAction,
            scrollOffset = scrollState.value,
            heroHeight = heroHeight,
            primaryFocusRequester = primaryFocusRequester,
            onRequestOtherSource = callbacks.onRequestOtherSource,
            onOpenWatchParty = callbacks.onOpenWatchParty?.let { cb -> { cb(WatchPartyStep.SETUP, null) } }
        )
        WebDetailsContentSections(state = state, callbacks = callbacks)
    }
}

@Composable
private fun WebDetailsContentSections(
    state: DetailsViewState,
    callbacks: WebLayoutCallbacks
) {
    val sidebarInset = LocalSidebarInset.current
    Column(
        modifier = Modifier
            .padding(start = sidebarInset)
            .widthIn(max = 1320.dp)
            .fillMaxWidth()
            .padding(horizontal = 48.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        horizontalAlignment = Alignment.Start
    ) {
        ContinueWatchingSlot(state = state.continueWatching?.state, onAction = callbacks.onAction)
        MediaSourcesSlot(
            isExpanded = state.isSourcesExpanded,
            mediaSourcesList = state.mediaSourcesList,
            torrentInspectorState = state.torrentInspector?.state,
            onClose = { callbacks.onCloseSources?.invoke() },
            onSelectSource = callbacks.onSelectSource,
            onRefreshSources = callbacks.onRefreshSources,
            onAction = callbacks.onAction
        )
        WebTvSeasonsSection(state = state.resolveSeasonsSlotState(), onAction = callbacks.onAction)
        WebCastSection(
            castData = state.cast?.state?.data,
            placeholderTitle = state.cast?.state?.placeholderTitle.orEmpty(),
            isLoading = state.cast?.state?.let { it.isLoading || it.isInitialLoading } == true,
            onAction = callbacks.onAction
        )
        CommentsSlot(
            state = state.comments?.state,
            onAction = callbacks.onAction,
            horizontalPadding = 0.dp
        )
        CarouselsSlot(state = state.carousels, onAction = callbacks.onAction)
    }
}

@Composable
private fun WebDetailsOverlays(
    state: DetailsViewState,
    callbacks: WebLayoutCallbacks
) {
    val isPlayerOpen = state.playerState !is DetailsViewState.PlayerState.Idle
    if (isPlayerOpen) {
        PlayerSectionSlot(
            mediaKey = state.mediaKey,
            seriesTitle = state.header?.state?.data?.title.orEmpty(),
            playerState = state.playerState,
            onClose = { callbacks.onClosePlayer?.invoke() },
            onRequestOtherSource = callbacks.onRequestOtherSource
        )
    }
    WebWatchPartyOverlay(state = state, callbacks = callbacks)
}

@Composable
private fun WebWatchPartyOverlay(
    state: DetailsViewState,
    callbacks: WebLayoutCallbacks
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
