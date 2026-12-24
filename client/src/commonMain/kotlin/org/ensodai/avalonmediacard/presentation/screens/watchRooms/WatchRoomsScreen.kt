package org.ensodai.avalonmediacard.presentation.screens.watchRooms

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.WatchRoomPhase
import org.ensodai.avalonmediacard.contract.model.WatchRoomSummaryDto
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AdaptiveLayout
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalContentFocusRequester
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalRootOverlay
import org.ensodai.avalonmediacard.presentation.screens.player.launchPlayerOverlay
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerInitParams
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerMode
import org.ensodai.avalonmediacard.presentation.screens.watchParty.WatchPartyScreen
import org.ensodai.avalonmediacard.presentation.screens.watchParty.WatchPartyViewModel
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyViewState
import org.ensodai.avalonmediacard.presentation.screens.watchRooms.action.WatchRoomsActions
import org.ensodai.avalonmediacard.presentation.screens.watchRooms.targets.tv.WatchRoomsLayoutTv
import org.ensodai.avalonmediacard.presentation.screens.watchRooms.targets.web.WatchRoomsLayoutWeb
import org.ensodai.avalonmediacard.presentation.screens.watchRooms.viewState.WatchRoomsViewState
import org.koin.compose.koinInject
import kotlin.uuid.Uuid

@Composable
fun WatchRoomsScreen(
    onStartPlayback: ((roomId: Uuid, season: Int?, episode: Int?, startPositionSeconds: Long) -> Unit)? = null,
    viewModel: WatchRoomsViewModel = koinInject(),
    watchPartyViewModel: WatchPartyViewModel = koinInject(),
    expectedItemsCount: Int? = null
) {
    val state by viewModel.viewState.collectAsState()
    val actions = viewModel.actions
    var isPlayerOpen by remember { mutableStateOf(false) }
    val launchWatchPartyPlayer = rememberWatchRoomsPlayerLauncher(
        actions = actions,
        onPlayerOpenChanged = { isPlayerOpen = it }
    )

    Box(modifier = Modifier.fillMaxSize()) {
        WatchRoomsAdaptiveContent(
            state = state,
            actions = actions,
            isPlayerOpen = isPlayerOpen,
            expectedItemsCount = expectedItemsCount,
            onRoomClick = { room -> handleRoomClick(room, actions, onStartPlayback, launchWatchPartyPlayer) }
        )
        if (state.isModalOpen) {
            WatchRoomsModalHost(
                state = state,
                actions = actions,
                watchPartyViewModel = watchPartyViewModel,
                onStartPlayback = onStartPlayback,
                onLaunchPlayer = launchWatchPartyPlayer
            )
        }
    }
}

@Composable
private fun rememberWatchRoomsPlayerLauncher(
    actions: WatchRoomsActions,
    onPlayerOpenChanged: (Boolean) -> Unit
): (PlayerInitParams) -> Unit {
    val rootOverlay = LocalRootOverlay.current
    val contentFocusRequester = LocalContentFocusRequester.current
    return { params ->
        onPlayerOpenChanged(true)
        launchPlayerOverlay(
            rootOverlay = rootOverlay,
            params = params,
            onClose = {
                onPlayerOpenChanged(false)
                contentFocusRequester.safeRequestFocus().let { }
            },
            onReturnToLobby = { roomId ->
                onPlayerOpenChanged(false)
                actions.onOpenRoom(roomId)
            }
        )
    }
}

@Composable
private fun WatchRoomsAdaptiveContent(
    state: WatchRoomsViewState,
    actions: WatchRoomsActions,
    isPlayerOpen: Boolean,
    expectedItemsCount: Int?,
    onRoomClick: (WatchRoomSummaryDto) -> Unit
) {
    AdaptiveLayout(
        tv = {
            WatchRoomsLayoutTv(
                state = state,
                actions = actions,
                onRoomClick = onRoomClick,
                isPlayerOpen = isPlayerOpen,
                expectedItemsCount = expectedItemsCount,
                modifier = Modifier.fillMaxSize()
            )
        },
        web = {
            WatchRoomsLayoutWeb(
                state = state,
                actions = actions,
                onRoomClick = onRoomClick,
                expectedItemsCount = expectedItemsCount,
                modifier = Modifier.fillMaxSize()
            )
        },
        default = {
            WatchRoomsLayoutWeb(
                state = state,
                actions = actions,
                onRoomClick = onRoomClick,
                expectedItemsCount = expectedItemsCount,
                modifier = Modifier.fillMaxSize()
            )
        }
    )
}

@Composable
private fun WatchRoomsModalHost(
    state: WatchRoomsViewState,
    actions: WatchRoomsActions,
    watchPartyViewModel: WatchPartyViewModel,
    onStartPlayback: ((Uuid, Int?, Int?, Long) -> Unit)?,
    onLaunchPlayer: (PlayerInitParams) -> Unit
) {
    val contentFocusRequester = LocalContentFocusRequester.current

    LaunchedEffect(state.selectedRoomIdToJoin) {
        state.selectedRoomIdToJoin?.let { roomId ->
            watchPartyViewModel.actions.onJoinById(roomId)
        }
    }

    WatchPartyScreen(
        isVisible = true,
        initialStep = state.modalInitialStep,
        viewModel = watchPartyViewModel,
        callerFocusRequester = contentFocusRequester,
        onClose = { actions.onCloseModal() },
        onStartPlayback = { roomId, season, episode, startPositionSeconds ->
            actions.onCloseModal()
            if (onStartPlayback != null) {
                onStartPlayback.invoke(roomId, season, episode, startPositionSeconds)
            } else {
                buildActiveRoomPlayerParams(
                    partyState = watchPartyViewModel.viewState.value,
                    roomId = roomId,
                    season = season,
                    episode = episode,
                    startPositionSeconds = startPositionSeconds
                )?.let(onLaunchPlayer)
            }
        }
    )
}

private fun handleRoomClick(
    room: WatchRoomSummaryDto,
    actions: WatchRoomsActions,
    onStartPlayback: ((Uuid, Int?, Int?, Long) -> Unit)?,
    onLaunchPlayer: (PlayerInitParams) -> Unit
) {
    if (room.phase == WatchRoomPhase.LOBBY) {
        actions.onOpenRoom(room.id.value)
        return
    }
    if (onStartPlayback != null) {
        onStartPlayback.invoke(
            room.id.value,
            room.currentSeason,
            room.currentEpisode,
            room.lastPositionSeconds
        )
    } else {
        onLaunchPlayer(buildRoomPlayerParams(room))
    }
}

private fun buildRoomPlayerParams(room: WatchRoomSummaryDto): PlayerInitParams {
    val entityType = if (room.mediaType == MediaType.TV) EntityType.TV else EntityType.MOVIE
    val mediaKey = MediaKey(provider = MediaProvider.Tmdb, type = entityType, id = room.mediaId)
    return PlayerInitParams(
        title = room.title,
        seriesTitle = room.title,
        mediaKey = mediaKey,
        targetSeason = room.currentSeason,
        targetEpisode = room.currentEpisode,
        startPositionSeconds = room.lastPositionSeconds,
        mode = PlayerMode.WATCH_PARTY,
        sourceType = room.sourceType,
        sourceId = room.sourceId,
        watchRoomId = room.id.value,
        isHost = room.isHost
    )
}

private fun buildActiveRoomPlayerParams(
    partyState: WatchPartyViewState,
    roomId: Uuid,
    season: Int?,
    episode: Int?,
    startPositionSeconds: Long
): PlayerInitParams? {
    val mediaKey = partyState.mediaKey ?: return null
    val activeRoom = partyState.activeRoom
    val resolvedStart = if (startPositionSeconds > 0L) {
        startPositionSeconds
    } else {
        activeRoom?.lastPositionSeconds
    }
    return PlayerInitParams(
        title = activeRoom?.title ?: partyState.mediaTitle,
        seriesTitle = partyState.mediaTitle,
        mediaKey = mediaKey,
        targetSeason = season ?: activeRoom?.currentSeason,
        targetEpisode = episode ?: activeRoom?.currentEpisode,
        startPositionSeconds = resolvedStart,
        mode = PlayerMode.WATCH_PARTY,
        sourceType = activeRoom?.sourceType,
        sourceId = activeRoom?.sourceId,
        watchRoomId = roomId,
        isHost = partyState.isHost
    )
}

