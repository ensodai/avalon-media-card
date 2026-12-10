package org.ensodai.avalonmediacard.presentation.screens.player.component.pc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.player_btn_close
import avalonmediacard.client.generated.resources.player_btn_confirm_source
import avalonmediacard.client.generated.resources.player_mark_watched
import avalonmediacard.client.generated.resources.player_rate
import avalonmediacard.client.generated.resources.player_rating_val
import avalonmediacard.client.generated.resources.player_test_mode_badge
import avalonmediacard.client.generated.resources.player_watched
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Star
import com.composables.icons.lucide.Wrench
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.EpisodeRatingPopup
import org.ensodai.avalonmediacard.presentation.screens.player.action.PlayerActions
import org.ensodai.avalonmediacard.presentation.screens.player.component.PlayerIslandDynamicButton
import org.ensodai.avalonmediacard.presentation.screens.player.component.PlayerIslandIconButton
import org.ensodai.avalonmediacard.presentation.screens.player.component.PlayerIslandTitle
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerMode
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState
import org.jetbrains.compose.resources.stringResource

private const val MAX_EPISODE_RATING = 10

@Composable
fun PlayerTopBar(
    state: PlayerViewState,
    actions: PlayerActions,
    rightPadding: Dp,
    modifier: Modifier = Modifier
) {
    val titleData = state.displayTitleData
    val currentEpisode = state.currentEpisode

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 24.dp, start = 24.dp, end = rightPadding),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        TopBarTitleSection(
            topText = titleData.topText,
            bottomText = titleData.bottomText,
            onClose = { actions.onCloseClicked() }
        )

        if (state.mode == PlayerMode.TEST_PREVIEW) {
            TestPreviewTopBarActions(onConfirmSource = { actions.onConfirmSource?.invoke() })
        } else if (currentEpisode != null || state.mode == PlayerMode.WATCH_PARTY) {
            StandardTopBarActions(
                state = state,
                currentEpisode = currentEpisode,
                actions = actions
            )
        }
    }
}

@Composable
private fun RowScope.TopBarTitleSection(
    topText: String,
    bottomText: String,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.Top
    ) {
        PlayerIslandIconButton(
            icon = Lucide.X,
            contentDescription = stringResource(Res.string.player_btn_close),
            onClick = onClose
        )
        Spacer(modifier = Modifier.width(16.dp))
        PlayerIslandTitle(topText = topText, bottomText = bottomText)
    }
}

@Composable
private fun TestPreviewTopBarActions(onConfirmSource: () -> Unit) {
    val colors = AvalonTheme.colors
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PlayerIslandDynamicButton(
            icon = Lucide.Wrench,
            text = stringResource(Res.string.player_test_mode_badge),
            contentDescription = stringResource(Res.string.player_test_mode_badge),
            iconTint = colors.accentGold,
            textColor = colors.accentGold,
            onClick = {}
        )
        PlayerIslandDynamicButton(
            icon = Lucide.Check,
            text = stringResource(Res.string.player_btn_confirm_source),
            contentDescription = stringResource(Res.string.player_btn_confirm_source),
            iconTint = colors.statusLive,
            textColor = colors.statusLive,
            onClick = onConfirmSource
        )
    }
}

@Composable
private fun StandardTopBarActions(
    state: PlayerViewState,
    currentEpisode: MediaStream?,
    actions: PlayerActions
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (currentEpisode != null) {
            EpisodeWatchedButton(
                isWatched = currentEpisode.isWatched,
                onClick = { actions.onToggleEpisodeWatched(currentEpisode) }
            )
            EpisodeRatingButton(
                userRating = currentEpisode.userRating,
                onRate = { newRating -> actions.onRateEpisode(currentEpisode, newRating) }
            )
        }
        if (state.mode == PlayerMode.WATCH_PARTY) {
            WatchPartyParticipantsPanel(
                participants = state.watchRoomParticipants,
                currentUserId = state.currentUserId,
                isExpanded = state.isParticipantsPanelVisible,
                onToggleExpanded = { actions.onToggleParticipantsPanel() },
                isLocalBuffering = state.isBuffering
            )
        }
    }
}

@Composable
private fun EpisodeWatchedButton(
    isWatched: Boolean,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val watchedLabel = stringResource(Res.string.player_watched)
    val markWatchedLabel = stringResource(Res.string.player_mark_watched)
    PlayerIslandDynamicButton(
        icon = if (isWatched) Lucide.Check else Lucide.Eye,
        text = if (isWatched) watchedLabel else null,
        contentDescription = if (isWatched) watchedLabel else markWatchedLabel,
        iconTint = if (isWatched) colors.statusLive else colors.textPrimary,
        textColor = if (isWatched) colors.statusLive else colors.textPrimary,
        onClick = onClick
    )
}

@Composable
private fun EpisodeRatingButton(
    userRating: Int?,
    onRate: (Int) -> Unit
) {
    val colors = AvalonTheme.colors
    var showRatingPopup by remember { mutableStateOf(false) }
    val description = if (userRating != null) {
        stringResource(Res.string.player_rating_val, userRating.toString())
    } else {
        stringResource(Res.string.player_rate)
    }

    Box {
        PlayerIslandDynamicButton(
            icon = Lucide.Star,
            text = userRating?.toString(),
            contentDescription = description,
            iconTint = if (userRating != null) colors.accentGold else colors.textPrimary,
            textColor = if (userRating != null) colors.accentGold else colors.textPrimary,
            onClick = { showRatingPopup = true }
        )

        if (showRatingPopup) {
            val density = LocalDensity.current
            EpisodeRatingPopup(
                currentRating = userRating ?: 0,
                maxRating = MAX_EPISODE_RATING,
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, with(density) { 44.dp.roundToPx() }),
                onDismiss = { showRatingPopup = false },
                onRate = { newRating ->
                    onRate(newRating)
                    showRatingPopup = false
                }
            )
        }
    }
}
