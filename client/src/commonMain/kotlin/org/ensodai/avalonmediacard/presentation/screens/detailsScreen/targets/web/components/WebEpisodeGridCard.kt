package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.web.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.episodes_dialog_watched
import avalonmediacard.client.generated.resources.player_duration_mins_single_fmt
import com.composables.icons.lucide.CheckCheck
import com.composables.icons.lucide.Film
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Star
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionPreparePlayer
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.contract.slot.RateEpisodeCommand
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.EpisodeDetailsDialog
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.formatHumanDate
import org.jetbrains.compose.resources.stringResource

private const val ASPECT_16 = 16f
private const val ASPECT_9 = 9f
private const val WATCHED_DIM_ALPHA = 0.65f
private const val RATING_DECIMAL_SCALE = 10.0
private const val OVERVIEW_ALPHA = 0.80f
private const val PLACEHOLDER_ICON_ALPHA = 0.35f
private const val RUNTIME_BADGE_BG_ALPHA = 0.85f
private const val THUMB_BODY_GAP_DP = 10
private const val TITLE_META_GAP_DP = 4
private const val META_OVERVIEW_GAP_DP = 6
private const val BADGE_H_PADDING_DP = 6
private const val BADGE_V_PADDING_DP = 2
private const val BADGE_INSET_DP = 8
private const val PLACEHOLDER_ICON_SIZE_DP = 28
private const val WATCHED_ICON_SIZE_DP = 15
private const val STAR_ICON_SIZE_DP = 12
private const val META_ROW_GAP_DP = 6
private const val RATING_BADGE_GAP_DP = 3
private const val CARD_VERTICAL_PADDING_DP = 4
internal const val EPISODE_CARD_BODY_HEIGHT_DP = 92

private data class EpisodeThumbnailCallbacks(
    val onHoverChange: (Boolean) -> Unit,
    val onClick: () -> Unit,
    val onOpenRatingPopup: () -> Unit,
    val onDismissRatingPopup: () -> Unit,
    val onToggleWatch: () -> Unit,
    val onRate: (Int) -> Unit
)

internal data class EpisodeShelfCardCallbacks(
    val onTouchSelect: () -> Unit,
    val onToggleWatch: () -> Unit,
    val onRate: (Int) -> Unit
)

internal fun dispatchEpisodeRating(
    episode: EpisodeItem,
    seasonNumber: Int,
    rating: Int,
    onAction: (Action) -> Unit
) {
    val playAction = episode.playAction as? ActionPreparePlayer ?: return
    onAction(RateEpisodeCommand(playAction.key, seasonNumber, episode.episodeNumber, rating))
}

@Composable
internal fun WebEpisodeShelfCard(
    episode: EpisodeItem,
    seasonNumber: Int,
    cardWidth: Dp,
    isSelectedOnTouch: Boolean,
    callbacks: EpisodeShelfCardCallbacks,
    modifier: Modifier = Modifier
) {
    val isTouch = LocalDeviceTarget.current.isTouch
    var isHovered by remember { mutableStateOf(false) }
    var isRatingPopupOpen by remember { mutableStateOf(false) }
    var isDetailsDialogOpen by remember { mutableStateOf(false) }
    val isControlsVisible = isRatingPopupOpen || if (isTouch) isSelectedOnTouch else isHovered

    Column(
        modifier = modifier
            .width(cardWidth)
            .padding(vertical = CARD_VERTICAL_PADDING_DP.dp)
    ) {
        val thumbCallbacks = EpisodeThumbnailCallbacks(
            onHoverChange = { if (!isTouch) isHovered = it },
            onClick = { if (isTouch) callbacks.onTouchSelect() else isDetailsDialogOpen = true },
            onOpenRatingPopup = { isRatingPopupOpen = true },
            onDismissRatingPopup = { isRatingPopupOpen = false },
            onToggleWatch = callbacks.onToggleWatch,
            onRate = { rating -> isRatingPopupOpen = false; callbacks.onRate(rating) }
        )
        WebEpisodeThumbnail(
            episode = episode,
            isControlsVisible = isControlsVisible,
            isRatingPopupOpen = isRatingPopupOpen,
            callbacks = thumbCallbacks
        )
        Spacer(modifier = Modifier.height(THUMB_BODY_GAP_DP.dp))
        WebEpisodeCardBody(episode = episode)
    }

    if (isDetailsDialogOpen) {
        EpisodeDetailsDialog(
            episode = episode,
            seasonNumber = seasonNumber,
            onDismiss = { isDetailsDialogOpen = false },
            onPlay = null,
            onToggleWatch = callbacks.onToggleWatch,
            onRate = callbacks.onRate
        )
    }
}

@Composable
private fun WebEpisodeThumbnail(
    episode: EpisodeItem,
    isControlsVisible: Boolean,
    isRatingPopupOpen: Boolean,
    callbacks: EpisodeThumbnailCallbacks
) {
    val colors = AvalonTheme.colors
    val thumbShape = AvalonTheme.shapes.media

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(ASPECT_16 / ASPECT_9)
            .avalonInteractive(
                role = AvalonInteractiveRole.MediaWide,
                shape = thumbShape,
                baseBorder = BorderStroke(1.dp, colors.borderSubtle),
                onStateChange = callbacks.onHoverChange,
                onClick = callbacks.onClick
            )
            .clip(thumbShape)
            .background(colors.bgCanvas),
        contentAlignment = Alignment.Center
    ) {
        val imageAlpha = if (episode.isWatched && !isControlsVisible) WATCHED_DIM_ALPHA else 1f
        EpisodeThumbnailImage(stillUrl = episode.stillUrl, name = episode.name, alpha = imageAlpha)
        episode.runtime?.takeIf { it > 0 }?.let { runtime ->
            EpisodeRuntimeBadge(
                runtime = runtime,
                modifier = Modifier.align(Alignment.BottomStart).padding(BADGE_INSET_DP.dp)
            )
        }
        WebEpisodeActionPillOverlay(
            episode = episode,
            isControlsVisible = isControlsVisible,
            isRatingPopupOpen = isRatingPopupOpen,
            onOpenRatingPopup = callbacks.onOpenRatingPopup,
            onDismissRatingPopup = callbacks.onDismissRatingPopup,
            onToggleWatch = callbacks.onToggleWatch,
            onRate = callbacks.onRate
        )
        if (episode.isWatched) {
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp).background(colors.statusLive))
        }
    }
}

@Composable
private fun EpisodeThumbnailImage(stillUrl: String?, name: String, alpha: Float) {
    if (!stillUrl.isNullOrEmpty() && stillUrl != "placeholder") {
        ShimmerImage(
            model = stillUrl,
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }
        )
    } else {
        AvalonIcon(
            imageVector = Lucide.Film,
            contentDescription = null,
            tint = AvalonTheme.colors.textSecondary.copy(alpha = PLACEHOLDER_ICON_ALPHA),
            modifier = Modifier.size(PLACEHOLDER_ICON_SIZE_DP.dp)
        )
    }
}

@Composable
private fun EpisodeRuntimeBadge(runtime: Int, modifier: Modifier = Modifier) {
    val colors = AvalonTheme.colors
    Box(
        modifier = modifier
            .clip(AvalonTheme.shapes.micro)
            .background(colors.bgCanvas.copy(alpha = RUNTIME_BADGE_BG_ALPHA))
            .padding(horizontal = BADGE_H_PADDING_DP.dp, vertical = BADGE_V_PADDING_DP.dp)
    ) {
        AvalonText(
            text = stringResource(Res.string.player_duration_mins_single_fmt, runtime),
            style = AvalonTheme.typography.monoTech,
            color = colors.textPrimary
        )
    }
}

@Composable
private fun WebEpisodeCardBody(episode: EpisodeItem) {
    val colors = AvalonTheme.colors
    Column(modifier = Modifier.fillMaxWidth().height(EPISODE_CARD_BODY_HEIGHT_DP.dp).padding(horizontal = 2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(META_ROW_GAP_DP.dp)
        ) {
            if (episode.isWatched) {
                AvalonIcon(
                    Lucide.CheckCheck, stringResource(Res.string.episodes_dialog_watched),
                    Modifier.size(WATCHED_ICON_SIZE_DP.dp), tint = colors.statusLive
                )
            }
            AvalonText(
                text = "${episode.episodeNumber}. ${episode.name}",
                style = AvalonTheme.typography.cardTitle,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
        }
        Spacer(modifier = Modifier.height(TITLE_META_GAP_DP.dp))
        WebEpisodeMetadataRow(episode = episode)
        val overview = episode.overview?.trim().orEmpty()
        if (overview.isNotEmpty()) {
            Spacer(modifier = Modifier.height(META_OVERVIEW_GAP_DP.dp))
            AvalonText(
                text = overview,
                style = AvalonTheme.typography.metadata,
                color = colors.textSecondary.copy(alpha = OVERVIEW_ALPHA),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun WebEpisodeMetadataRow(episode: EpisodeItem) {
    val colors = AvalonTheme.colors
    val airDate = episode.airDate
    val hasAirDate = !airDate.isNullOrEmpty()
    val userRating = episode.userRating
    val tmdbRating = episode.voteAverage

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(META_ROW_GAP_DP.dp)
    ) {
        if (hasAirDate) {
            AvalonText(
                text = formatHumanDate(airDate),
                style = AvalonTheme.typography.metadata.copy(fontFeatureSettings = "tnum"),
                color = colors.textSecondary
            )
        }
        if (userRating != null && userRating > 0) {
            EpisodeRatingBadge("$userRating", colors.accentGold, FontWeight.SemiBold, hasAirDate)
        } else if (tmdbRating != null && tmdbRating > 0.0) {
            val formatted = ((tmdbRating * RATING_DECIMAL_SCALE).toInt() / RATING_DECIMAL_SCALE).toString()
            EpisodeRatingBadge(formatted, colors.textPrimary, FontWeight.Medium, hasAirDate)
        }
    }
}

@Composable
private fun EpisodeRatingBadge(
    ratingText: String,
    textColor: Color,
    fontWeight: FontWeight,
    showLeadingDot: Boolean
) {
    val colors = AvalonTheme.colors
    if (showLeadingDot) {
        AvalonText(text = "·", style = AvalonTheme.typography.metadata, color = colors.textMuted)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RATING_BADGE_GAP_DP.dp)
    ) {
        AvalonIcon(
            imageVector = Lucide.Star,
            contentDescription = null,
            modifier = Modifier.size(STAR_ICON_SIZE_DP.dp),
            tint = colors.accentGold
        )
        AvalonText(
            text = ratingText,
            style = AvalonTheme.typography.metadata.copy(fontFeatureSettings = "tnum"),
            color = textColor,
            fontWeight = fontWeight
        )
    }
}
