package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.presentation.screens.watchParty.action.WatchPartyActions
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.lobby.WatchPartyIntentSelector
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.lobby.WatchPartyLobbyBottomBar
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.lobby.WatchPartyMediaHeroCard
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.lobby.WatchPartyParticipantsList
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.lobby.formatSourceProviderTitle
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyViewState

private val WideBreakpoint = 660.dp
private val LobbyNoticeColor = Color(0xFFFFB74D)
private const val NOTICE_BG_ALPHA = 0.12f
private const val RIGHT_COLUMN_WEIGHT = 1.05f

private data class WebLobbyMediaInfo(
    val mediaTitle: String,
    val seasonNum: Int?,
    val episodeNum: Int?,
    val sourceProvider: String?,
    val sourceDetails: String?,
    val backdropUrl: String?
)

@Composable
fun WatchPartyLobbyStep(
    state: WatchPartyViewState,
    actions: WatchPartyActions,
    modifier: Modifier = Modifier
) {
    val mediaInfo = resolveWebLobbyMediaInfo(state)
    val totalParticipants = state.participants.size
    val readyParticipants = state.participants.count { it.isReady }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth >= WideBreakpoint) {
                LobbyStepWideColumns(state = state, actions = actions, mediaInfo = mediaInfo)
            } else {
                LobbyStepNarrowColumn(state = state, actions = actions, mediaInfo = mediaInfo)
            }
        }
        WatchPartyLobbyBottomBar(
            isHost = state.isHost,
            isStartingPlayback = state.isStartingPlayback,
            readyCount = readyParticipants,
            totalCount = totalParticipants,
            onStartPlayback = actions.onStartPlayback,
            onLeaveRoom = actions.onLeaveRoom
        )
    }
}

private fun resolveWebLobbyMediaInfo(state: WatchPartyViewState): WebLobbyMediaInfo {
    val activeRoom = state.activeRoom
    val mediaTitle = resolveWebLobbyMediaTitle(state)
    val isMovie = activeRoom?.mediaType == MediaType.MOVIE || state.mediaKey?.type == EntityType.MOVIE
    val rawSourceType = activeRoom?.sourceType ?: state.selectedSourceType
    return WebLobbyMediaInfo(
        mediaTitle = mediaTitle,
        seasonNum = resolveWebLobbyEpisodeField(isMovie, activeRoom?.currentSeason, state.selectedSeason),
        episodeNum = resolveWebLobbyEpisodeField(isMovie, activeRoom?.currentEpisode, state.selectedEpisode),
        sourceProvider = formatSourceProviderTitle(rawSourceType),
        sourceDetails = state.selectedSourceName,
        backdropUrl = activeRoom?.backdropUrl
    )
}

private fun resolveWebLobbyMediaTitle(state: WatchPartyViewState): String {
    val activeRoom = state.activeRoom
    val roomMediaTitle = activeRoom?.mediaTitle?.takeIf { it.isNotBlank() }
    val stateMediaTitle = state.mediaTitle.takeIf { it.isNotBlank() && it != activeRoom?.title }
    return roomMediaTitle ?: stateMediaTitle ?: activeRoom?.title.orEmpty()
}

private fun resolveWebLobbyEpisodeField(isMovie: Boolean, roomValue: Int?, selectedValue: Int?): Int? =
    if (isMovie) null else (roomValue ?: selectedValue)

@Composable
private fun LobbyStepWideColumns(
    state: WatchPartyViewState,
    actions: WatchPartyActions,
    mediaInfo: WebLobbyMediaInfo
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            LobbyStepHeroCard(state = state, actions = actions, mediaInfo = mediaInfo)
            state.systemNotice?.let { LobbyStepNoticeBanner(notice = it) }
        }
        Column(
            modifier = Modifier.weight(RIGHT_COLUMN_WEIGHT),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            WatchPartyParticipantsList(participants = state.participants)
            WatchPartyIntentSelector(
                selectedIntent = state.myIntent,
                isReady = state.myIsReady,
                onSelectIntent = actions.onSetMyIntent
            )
        }
    }
}

@Composable
private fun LobbyStepNarrowColumn(
    state: WatchPartyViewState,
    actions: WatchPartyActions,
    mediaInfo: WebLobbyMediaInfo
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        LobbyStepHeroCard(state = state, actions = actions, mediaInfo = mediaInfo)
        state.systemNotice?.let { notice ->
            AvalonText(
                text = notice,
                fontSize = 12.sp,
                color = LobbyNoticeColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        WatchPartyParticipantsList(participants = state.participants)
        WatchPartyIntentSelector(
            selectedIntent = state.myIntent,
            isReady = state.myIsReady,
            onSelectIntent = actions.onSetMyIntent
        )
    }
}

@Composable
private fun LobbyStepHeroCard(
    state: WatchPartyViewState,
    actions: WatchPartyActions,
    mediaInfo: WebLobbyMediaInfo
) {
    WatchPartyMediaHeroCard(
        mediaTitle = mediaInfo.mediaTitle,
        seasonNum = mediaInfo.seasonNum,
        episodeNum = mediaInfo.episodeNum,
        sourceProvider = mediaInfo.sourceProvider,
        sourceDetails = mediaInfo.sourceDetails,
        backdropUrl = mediaInfo.backdropUrl,
        isHost = state.isHost,
        isSelectingSource = state.isSelectingSource,
        onToggleSelectSource = { actions.onToggleSelectSource(!state.isSelectingSource) }
    )
}

@Composable
private fun LobbyStepNoticeBanner(notice: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(LobbyNoticeColor.copy(alpha = NOTICE_BG_ALPHA))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        AvalonText(
            text = notice,
            fontSize = 12.sp,
            color = LobbyNoticeColor,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

