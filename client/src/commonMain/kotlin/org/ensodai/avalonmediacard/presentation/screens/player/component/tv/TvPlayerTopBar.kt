package org.ensodai.avalonmediacard.presentation.screens.player.component.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.player_btn_close
import avalonmediacard.client.generated.resources.player_mark_watched
import avalonmediacard.client.generated.resources.player_rate
import avalonmediacard.client.generated.resources.player_rating_val
import avalonmediacard.client.generated.resources.player_settings_title
import avalonmediacard.client.generated.resources.player_watched
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.Star
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantDto
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.player.component.PlayerIslandDynamicButton
import org.ensodai.avalonmediacard.presentation.screens.player.component.PlayerIslandIconButton
import org.ensodai.avalonmediacard.presentation.screens.player.component.PlayerIslandTitle
import org.ensodai.avalonmediacard.presentation.screens.player.component.pc.WatchPartyParticipantsPanel
import org.jetbrains.compose.resources.stringResource

/**
 * Верхний ТВ-бар плеера на независимых парящих островках (Floating Islands).
 */
@Composable
fun TvPlayerTopBar(
    topText: String,
    bottomText: String,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    hasCustomAudioOrSubtitle: Boolean = false,
    currentEpisode: MediaStream? = null,
    onToggleEpisodeWatched: (() -> Unit)? = null,
    onRateEpisode: (() -> Unit)? = null,
    settingsFocusRequester: FocusRequester? = null,
    watchedFocusRequester: FocusRequester? = null,
    ratingFocusRequester: FocusRequester? = null,
    isWatchParty: Boolean = false,
    participants: List<WatchRoomParticipantDto> = emptyList(),
    currentUserId: String? = null,
    isParticipantsExpanded: Boolean = false,
    onToggleParticipantsExpanded: (() -> Unit)? = null,
    isLocalBuffering: Boolean = false,
    participantsFocusRequester: FocusRequester? = null
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        TvTopBarTitleGroup(topText = topText, bottomText = bottomText, onClose = onClose)
        TvTopBarRightActions(
            hasCustomAudioOrSubtitle = hasCustomAudioOrSubtitle,
            currentEpisode = currentEpisode,
            onToggleEpisodeWatched = onToggleEpisodeWatched,
            onRateEpisode = onRateEpisode,
            watchedFocusRequester = watchedFocusRequester,
            ratingFocusRequester = ratingFocusRequester,
            isWatchParty = isWatchParty,
            participants = participants,
            currentUserId = currentUserId,
            isParticipantsExpanded = isParticipantsExpanded,
            onToggleParticipantsExpanded = onToggleParticipantsExpanded,
            isLocalBuffering = isLocalBuffering,
            participantsFocusRequester = participantsFocusRequester,
            settingsFocusRequester = settingsFocusRequester,
            onOpenSettings = onOpenSettings
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun TvTopBarRightActions(
    hasCustomAudioOrSubtitle: Boolean,
    currentEpisode: MediaStream?,
    onToggleEpisodeWatched: (() -> Unit)?,
    onRateEpisode: (() -> Unit)?,
    watchedFocusRequester: FocusRequester?,
    ratingFocusRequester: FocusRequester?,
    isWatchParty: Boolean,
    participants: List<WatchRoomParticipantDto>,
    currentUserId: String?,
    isParticipantsExpanded: Boolean,
    onToggleParticipantsExpanded: (() -> Unit)?,
    isLocalBuffering: Boolean,
    participantsFocusRequester: FocusRequester?,
    settingsFocusRequester: FocusRequester?,
    onOpenSettings: () -> Unit
) {
    val colors = AvalonTheme.colors
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (currentEpisode != null) {
            TvTopBarEpisodeActions(
                currentEpisode, onToggleEpisodeWatched, onRateEpisode, watchedFocusRequester, ratingFocusRequester
            )
        }
        if (isWatchParty) {
            WatchPartyParticipantsPanel(
                participants = participants,
                currentUserId = currentUserId,
                isExpanded = isParticipantsExpanded,
                onToggleExpanded = { onToggleParticipantsExpanded?.invoke() },
                isLocalBuffering = isLocalBuffering,
                headerFocusRequester = participantsFocusRequester
            )
        }
        val requesterMod = settingsFocusRequester?.let { Modifier.focusRequester(it) } ?: Modifier
        PlayerIslandIconButton(
            icon = Lucide.Settings,
            contentDescription = stringResource(Res.string.player_settings_title),
            tint = if (hasCustomAudioOrSubtitle) colors.statusLive else colors.textPrimary,
            onClick = onOpenSettings,
            modifier = requesterMod.focusProperties { right = FocusRequester.Cancel }
        )
    }
}

@Composable
private fun RowScope.TvTopBarTitleGroup(
    topText: String,
    bottomText: String,
    onClose: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier.weight(1f, fill = false)
    ) {
        PlayerIslandIconButton(
            icon = Lucide.ArrowLeft,
            contentDescription = stringResource(Res.string.player_btn_close),
            onClick = onClose,
            modifier = Modifier.focusProperties { left = FocusRequester.Cancel }
        )
        Spacer(modifier = Modifier.width(14.dp))
        PlayerIslandTitle(topText = topText, bottomText = bottomText)
    }
}

@Composable
private fun TvTopBarEpisodeActions(
    currentEpisode: MediaStream,
    onToggleEpisodeWatched: (() -> Unit)?,
    onRateEpisode: (() -> Unit)?,
    watchedFocusRequester: FocusRequester?,
    ratingFocusRequester: FocusRequester?
) {
    if (onToggleEpisodeWatched != null) {
        TvTopBarWatchedButton(
            isWatched = currentEpisode.isWatched,
            focusRequester = watchedFocusRequester,
            onClick = onToggleEpisodeWatched
        )
    }
    TvTopBarRatingButton(
        userRating = currentEpisode.userRating,
        focusRequester = ratingFocusRequester,
        onClick = { onRateEpisode?.invoke() }
    )
}

@Composable
private fun TvTopBarWatchedButton(
    isWatched: Boolean,
    focusRequester: FocusRequester?,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val watchedLabel = stringResource(Res.string.player_watched)
    val markWatchedLabel = stringResource(Res.string.player_mark_watched)
    val tint = if (isWatched) colors.statusLive else colors.textPrimary
    PlayerIslandDynamicButton(
        icon = if (isWatched) Lucide.Check else Lucide.Eye,
        text = if (isWatched) watchedLabel else null,
        contentDescription = if (isWatched) watchedLabel else markWatchedLabel,
        iconTint = tint,
        textColor = tint,
        focusRequester = focusRequester,
        onClick = onClick
    )
}

@Composable
private fun TvTopBarRatingButton(
    userRating: Int?,
    focusRequester: FocusRequester?,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val ratingDescription = if (userRating != null) {
        stringResource(Res.string.player_rating_val, userRating.toString())
    } else {
        stringResource(Res.string.player_rate)
    }
    val tint = if (userRating != null) colors.accentGold else colors.textPrimary
    PlayerIslandDynamicButton(
        icon = Lucide.Star,
        text = userRating?.toString(),
        contentDescription = ratingDescription,
        iconTint = tint,
        textColor = tint,
        focusRequester = focusRequester,
        onClick = onClick
    )
}
