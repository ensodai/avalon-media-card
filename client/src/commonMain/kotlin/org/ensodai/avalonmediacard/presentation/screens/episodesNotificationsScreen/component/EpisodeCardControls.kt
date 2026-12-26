package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.episodes_dialog_mark_watched
import avalonmediacard.client.generated.resources.episodes_notifications_mark_watched
import com.composables.icons.lucide.CheckCheck
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Star
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.NewEpisodeCardItem
import org.ensodai.avalonmediacard.contract.slot.RateEpisodeCommand
import org.ensodai.avalonmediacard.contract.slot.ToggleEpisodeWatchedCommand
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.EpisodeDetailsDialog
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.EpisodeRatingPopup
import org.jetbrains.compose.resources.stringResource

private const val ACTION_PILL_BG_ALPHA = 0.88f
private const val WATCH_HOVER_BG_ALPHA = 0.20f
private const val RATING_HOVER_BG_ALPHA = 0.16f

internal class EpisodeActionCallbacks(
    val onRatingPopupChange: (Boolean) -> Unit,
    val onToggleWatched: () -> Unit,
    val onRate: (Int) -> Unit
)

internal fun buildToggleWatchedAction(
    item: NewEpisodeCardItem,
    seasonNum: Int,
    epNum: Int
): Action = item.markWatchedAction ?: ToggleEpisodeWatchedCommand(
    key = item.mediaKey,
    seasonNumber = seasonNum,
    episodeNumber = epNum,
    isWatched = !item.isWatched
)

internal fun openEpisodeOrDetails(
    item: NewEpisodeCardItem,
    onAction: (Action) -> Unit,
    onOpenDetails: () -> Unit
) {
    val fallbackAction = item.playAction ?: item.openDetailsAction
    if (fallbackAction != null) onAction(fallbackAction) else onOpenDetails()
}

@Composable
internal fun EpisodeCardDetailsModal(
    item: NewEpisodeCardItem,
    seasonNum: Int,
    epNum: Int,
    onAction: (Action) -> Unit,
    onToggleWatched: () -> Unit,
    onDismiss: () -> Unit
) {
    EpisodeDetailsDialog(
        title = item.episodeTitle ?: item.showTitle,
        seasonNumber = item.seasonNumber,
        episodeNumber = item.episodeNumber,
        stillUrl = item.stillUrl ?: item.showPosterUrl,
        airDate = item.airDate,
        durationMinutes = item.durationMinutes,
        voteAverage = item.voteAverage,
        overview = item.overview,
        isWatched = item.isWatched,
        userRating = item.userRating,
        onPlay = item.playAction?.let { act -> { onDismiss(); onAction(act) } },
        onToggleWatch = onToggleWatched,
        onRate = { rating -> onAction(RateEpisodeCommand(item.mediaKey, seasonNum, epNum, rating)) },
        onDismiss = onDismiss
    )
}

@Composable
internal fun EpisodeActionPill(
    visible: Boolean,
    isWatched: Boolean,
    userRating: Int?,
    isRatingPopupOpen: Boolean,
    callbacks: EpisodeActionCallbacks,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 },
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .shadow(8.dp, CircleShape)
                .background(colors.bgOverlay.copy(alpha = ACTION_PILL_BG_ALPHA), CircleShape)
                .border(1.dp, colors.borderOverlay, CircleShape)
                .padding(horizontal = 4.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            EpisodeWatchToggleButton(isWatched = isWatched, onClick = callbacks.onToggleWatched)
            Box(modifier = Modifier.width(1.dp).height(14.dp).background(colors.borderSubtle))
            EpisodeRatingButton(
                userRating = userRating,
                isRatingPopupOpen = isRatingPopupOpen,
                onRatingPopupChange = callbacks.onRatingPopupChange,
                onRate = callbacks.onRate
            )
        }
    }
}

@Composable
private fun EpisodeWatchToggleButton(
    isWatched: Boolean,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    var isWatchHovered by remember { mutableStateOf(false) }
    val watchIconTint = when {
        isWatched -> colors.statusLive
        isWatchHovered -> colors.textPrimary
        else -> colors.textSecondary
    }
    val watchHoverBg by animateColorAsState(
        targetValue = when {
            !isWatchHovered -> Color.Transparent
            isWatched -> colors.statusLive.copy(alpha = WATCH_HOVER_BG_ALPHA)
            else -> colors.stateLayerHover
        },
        label = "WatchHoverBg"
    )
    Box(
        modifier = Modifier
            .size(28.dp)
            .pillCircleAction(watchHoverBg, onHoverChange = { isWatchHovered = it }, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        val descRes = if (isWatched) {
            Res.string.episodes_notifications_mark_watched
        } else {
            Res.string.episodes_dialog_mark_watched
        }
        AvalonIcon(
            imageVector = if (isWatched) Lucide.CheckCheck else Lucide.Eye,
            contentDescription = stringResource(descRes),
            tint = watchIconTint,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun EpisodeRatingButton(
    userRating: Int?,
    isRatingPopupOpen: Boolean,
    onRatingPopupChange: (Boolean) -> Unit,
    onRate: (Int) -> Unit
) {
    Box(contentAlignment = Alignment.Center) {
        EpisodeRatingChip(userRating = userRating, onOpen = { onRatingPopupChange(true) })
        if (isRatingPopupOpen) {
            EpisodeRatingPopup(
                currentRating = userRating,
                onDismiss = { onRatingPopupChange(false) },
                onRate = onRate
            )
        }
    }
}

@Composable
private fun EpisodeRatingChip(
    userRating: Int?,
    onOpen: () -> Unit
) {
    val colors = AvalonTheme.colors
    var isRatingHovered by remember { mutableStateOf(false) }
    val hasRating = userRating != null && userRating > 0
    val ratingHoverBg by animateColorAsState(
        targetValue = if (isRatingHovered) colors.accentGold.copy(alpha = RATING_HOVER_BG_ALPHA) else Color.Transparent,
        label = "RatingHoverBg"
    )
    val sizeModifier = if (hasRating) Modifier.padding(horizontal = 7.dp) else Modifier.size(28.dp)
    Row(
        modifier = Modifier
            .height(28.dp)
            .then(sizeModifier)
            .pillCircleAction(ratingHoverBg, { isRatingHovered = it }, onOpen),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        EpisodeRatingChipContent(userRating = userRating, isHighlighted = hasRating || isRatingHovered)
    }
}

@Composable
private fun EpisodeRatingChipContent(userRating: Int?, isHighlighted: Boolean) {
    val colors = AvalonTheme.colors
    val hasRating = userRating != null && userRating > 0
    AvalonIcon(
        imageVector = Lucide.Star,
        contentDescription = userRating?.takeIf { it > 0 }?.toString(),
        tint = if (isHighlighted) colors.accentGold else colors.textSecondary,
        modifier = Modifier.size(15.dp)
    )
    if (hasRating) {
        Spacer(modifier = Modifier.width(3.dp))
        AvalonText(
            text = "$userRating",
            style = AvalonTheme.typography.microCaption,
            fontWeight = FontWeight.Bold,
            color = colors.accentGold
        )
    }
}

private fun Modifier.pillCircleAction(
    backgroundColor: Color,
    onHoverChange: (Boolean) -> Unit,
    onClick: () -> Unit
): Modifier = this
    .clip(CircleShape)
    .background(backgroundColor)
    .pointerHoverIcon(PointerIcon.Hand)
    .avalonInteractive(
        role = AvalonInteractiveRole.Control,
        shape = CircleShape,
        onClick = onClick,
        onStateChange = onHoverChange
    )
