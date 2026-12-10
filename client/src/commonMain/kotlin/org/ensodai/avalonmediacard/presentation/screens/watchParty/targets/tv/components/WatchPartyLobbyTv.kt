package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.tv.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.watch_party_participants_label
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.WatchParticipantIntent
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.screens.watchParty.action.WatchPartyActions
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.WatchPartyParticipantItem
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.lobby.WatchPartyMediaHeroCard
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.lobby.formatSourceProviderTitle
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyViewState
import org.jetbrains.compose.resources.stringResource

private const val BACKDROP_TOP_ALPHA = 0.70f
private const val BACKDROP_MID_STOP = 0.50f
private const val BACKDROP_MID_ALPHA = 0.85f
private const val BACKDROP_BOTTOM_ALPHA = 0.98f
private val BackdropBottomColor = Color(0xFF0F0F14)
private const val RIGHT_COLUMN_WEIGHT = 1.3f

private data class LobbyTvMediaInfo(
    val mediaTitle: String,
    val roomTitle: String,
    val seasonNum: Int?,
    val episodeNum: Int?,
    val sourceProvider: String?,
    val sourceDetails: String?,
    val backdropUrl: String?
)

@Composable
fun WatchPartyLobbyTv(
    state: WatchPartyViewState,
    actions: WatchPartyActions,
    modifier: Modifier = Modifier
) {
    val mediaInfo = resolveLobbyTvMediaInfo(state)
    val screenPadding = 36.dp

    Box(modifier = modifier.fillMaxSize().background(AvalonTheme.colors.bgCanvas)) {
        LobbyTvBackdrop(backdropUrl = mediaInfo.backdropUrl)
        Column(modifier = Modifier.fillMaxSize()) {
            LobbyTvTopBar(
                roomTitle = mediaInfo.roomTitle,
                joinPin = state.activeRoom?.joinPin,
                screenPadding = screenPadding,
                onClose = actions.onClose
            )
            LobbyTvMainColumns(
                state = state,
                actions = actions,
                mediaInfo = mediaInfo,
                screenPadding = screenPadding,
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
            LobbyTvBottomBar(state = state, actions = actions, screenPadding = screenPadding)
        }
    }
}

private fun resolveLobbyTvMediaInfo(state: WatchPartyViewState): LobbyTvMediaInfo {
    val activeRoom = state.activeRoom
    val mediaTitle = resolveLobbyTvMediaTitle(state)
    val isMovie = activeRoom?.mediaType == MediaType.MOVIE || state.mediaKey?.type == EntityType.MOVIE
    val rawSourceType = activeRoom?.sourceType ?: state.selectedSourceType
    val roomTitle = activeRoom?.title?.takeIf { it.isNotBlank() } ?: mediaTitle
    return LobbyTvMediaInfo(
        mediaTitle = mediaTitle,
        roomTitle = roomTitle,
        seasonNum = resolveLobbyTvEpisodeField(isMovie, activeRoom?.currentSeason, state.selectedSeason),
        episodeNum = resolveLobbyTvEpisodeField(isMovie, activeRoom?.currentEpisode, state.selectedEpisode),
        sourceProvider = formatSourceProviderTitle(rawSourceType),
        sourceDetails = state.selectedSourceName,
        backdropUrl = activeRoom?.backdropUrl
    )
}

private fun resolveLobbyTvMediaTitle(state: WatchPartyViewState): String {
    val activeRoom = state.activeRoom
    val roomMediaTitle = activeRoom?.mediaTitle?.takeIf { it.isNotBlank() }
    val stateMediaTitle = state.mediaTitle.takeIf { it.isNotBlank() && it != activeRoom?.title }
    return roomMediaTitle ?: stateMediaTitle ?: activeRoom?.title.orEmpty()
}

private fun resolveLobbyTvEpisodeField(isMovie: Boolean, roomValue: Int?, selectedValue: Int?): Int? =
    if (isMovie) null else (roomValue ?: selectedValue)

@Composable
private fun LobbyTvBackdrop(backdropUrl: String?) {
    if (backdropUrl.isNullOrBlank()) return
    ShimmerImage(
        model = backdropUrl,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize()
    )
    Box(
        modifier = Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.Black.copy(alpha = BACKDROP_TOP_ALPHA),
                    BACKDROP_MID_STOP to Color.Black.copy(alpha = BACKDROP_MID_ALPHA),
                    1.0f to BackdropBottomColor.copy(alpha = BACKDROP_BOTTOM_ALPHA)
                )
            )
        )
    )
}

@Composable
private fun LobbyTvTopBar(
    roomTitle: String,
    joinPin: String?,
    screenPadding: Dp,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = screenPadding, end = screenPadding, top = 24.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            LobbyTvCloseButton(onClick = onClose)
            AvalonText(
                text = roomTitle,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!joinPin.isNullOrBlank()) {
            LobbyTvPinBadge(joinPin = joinPin)
        }
    }
}

@Composable
private fun LobbyTvMainColumns(
    state: WatchPartyViewState,
    actions: WatchPartyActions,
    mediaInfo: LobbyTvMediaInfo,
    screenPadding: Dp,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.padding(horizontal = screenPadding, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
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
            state.systemNotice?.let { LobbyTvNoticeBanner(notice = it) }
        }
        LobbyTvParticipantsColumn(
            state = state,
            onSelectIntent = actions.onSetMyIntent,
            modifier = Modifier.weight(RIGHT_COLUMN_WEIGHT)
        )
    }
}

@Composable
private fun LobbyTvParticipantsColumn(
    state: WatchPartyViewState,
    onSelectIntent: (WatchParticipantIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        AvalonText(
            text = stringResource(Res.string.watch_party_participants_label, state.participants.size),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.6f),
            letterSpacing = 0.5.sp
        )
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(state.participants, key = { it.userId.toString() }) { participant ->
                WatchPartyParticipantItem(participant = participant)
            }
        }
        WatchPartyIntentSelectorTv(
            selectedIntent = state.myIntent,
            isReady = state.myIsReady,
            onSelectIntent = onSelectIntent
        )
    }
}

