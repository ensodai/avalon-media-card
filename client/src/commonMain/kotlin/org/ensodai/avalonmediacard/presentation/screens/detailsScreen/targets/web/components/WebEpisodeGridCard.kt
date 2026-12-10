package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.web.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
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
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.EpisodeDetailsDialog
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.formatHumanDate
import org.jetbrains.compose.resources.stringResource

private const val GRID_COLUMNS = 3
private const val ASPECT_16 = 16f
private const val ASPECT_9 = 9f
private const val WATCHED_DIM_ALPHA = 0.65f
private const val PRESSED_SCALE = 0.98f
private const val PRESS_ANIM_MS = 50
private const val RATING_DECIMAL_SCALE = 10.0
private const val OVERVIEW_ALPHA = 0.85f

@Composable
internal fun WebEpisodeGridRow(
    episodes: List<EpisodeItem>,
    seasonNumber: Int,
    isTouch: Boolean,
    activeTouchEpisodeId: String?,
    onToggleTouchEpisode: (String) -> Unit,
    onAction: (Action) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        episodes.forEach { episode ->
            val episodeId = episode.id.ifBlank { "${seasonNumber}_${episode.episodeNumber}" }
            Box(modifier = Modifier.weight(1f)) {
                WebEpisodeGridCard(
                    episode = episode,
                    seasonNumber = seasonNumber,
                    isSelectedOnTouch = isTouch && activeTouchEpisodeId == episodeId,
                    onTouchSelect = { onToggleTouchEpisode(episodeId) },
                    onToggleWatch = { episode.toggleWatchedAction?.let(onAction) },
                    onRate = { rating -> dispatchEpisodeRating(episode, seasonNumber, rating, onAction) }
                )
            }
        }
        repeat(GRID_COLUMNS - episodes.size) { Spacer(modifier = Modifier.weight(1f)) }
    }
}

private fun dispatchEpisodeRating(
    episode: EpisodeItem,
    seasonNumber: Int,
    rating: Int,
    onAction: (Action) -> Unit
) {
    val playAction = episode.playAction as? ActionPreparePlayer ?: return
    onAction(RateEpisodeCommand(playAction.key, seasonNumber, episode.episodeNumber, rating))
}

@Composable
private fun WebEpisodeGridCard(
    episode: EpisodeItem,
    seasonNumber: Int,
    isSelectedOnTouch: Boolean,
    onTouchSelect: () -> Unit,
    onToggleWatch: () -> Unit,
    onRate: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isTouch = LocalDeviceTarget.current.isTouch
    var isHovered by remember { mutableStateOf(false) }
    var isRatingPopupOpen by remember { mutableStateOf(false) }
    var isDetailsDialogOpen by remember { mutableStateOf(false) }
    val isControlsVisible = isRatingPopupOpen || if (isTouch) isSelectedOnTouch else isHovered

    Column(
        modifier = modifier.episodeCardModifier(
            isTouch = isTouch,
            isControlsVisible = isControlsVisible,
            onHoverChange = { if (!isTouch) isHovered = it },
            onClick = { if (isTouch) onTouchSelect() else isDetailsDialogOpen = true }
        )
    ) {
        WebEpisodeThumbnail(
            episode = episode,
            isControlsVisible = isControlsVisible,
            isRatingPopupOpen = isRatingPopupOpen,
            onOpenRatingPopup = { isRatingPopupOpen = true },
            onDismissRatingPopup = { isRatingPopupOpen = false },
            onToggleWatch = onToggleWatch,
            onRate = { rating -> isRatingPopupOpen = false; onRate(rating) }
        )
        WebEpisodeCardBody(episode = episode)
    }

    if (isDetailsDialogOpen) {
        EpisodeDetailsDialog(
            episode = episode,
            seasonNumber = seasonNumber,
            onDismiss = { isDetailsDialogOpen = false },
            onPlay = null,
            onToggleWatch = onToggleWatch,
            onRate = onRate
        )
    }
}

@Composable
private fun Modifier.episodeCardModifier(
    isTouch: Boolean,
    isControlsVisible: Boolean,
    onHoverChange: (Boolean) -> Unit,
    onClick: () -> Unit
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isCardHovered by interactionSource.collectIsHoveredAsState()
    LaunchedEffect(isCardHovered) { onHoverChange(isCardHovered) }

    val colors = AvalonTheme.colors
    val bgColor by animateColorAsState(if (isControlsVisible) colors.bgElevated else colors.bgSurface, label = "CardBg")
    val border by animateColorAsState(
        if (isControlsVisible) colors.borderStrong else colors.borderSubtle,
        label = "CardBorder"
    )
    val scale by animateFloatAsState(
        targetValue = if (isPressed) PRESSED_SCALE else 1f,
        animationSpec = if (isPressed) tween(PRESS_ANIM_MS) else spring(),
        label = "CardScale"
    )

    return this
        .fillMaxWidth()
        .padding(vertical = 4.dp)
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .border(1.dp, border, AvalonTheme.shapes.media)
        .clip(AvalonTheme.shapes.media)
        .background(bgColor, AvalonTheme.shapes.media)
        .pointerHoverIcon(PointerIcon.Hand)
        .hoverable(interactionSource = interactionSource, enabled = !isTouch)
        .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
}

@Composable
private fun WebEpisodeThumbnail(
    episode: EpisodeItem,
    isControlsVisible: Boolean,
    isRatingPopupOpen: Boolean,
    onOpenRatingPopup: () -> Unit,
    onDismissRatingPopup: () -> Unit,
    onToggleWatch: () -> Unit,
    onRate: (Int) -> Unit
) {
    val colors = AvalonTheme.colors
    val thumbShape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(ASPECT_16 / ASPECT_9)
            .clip(thumbShape)
            .background(colors.bgCanvas),
        contentAlignment = Alignment.Center
    ) {
        val imageAlpha = if (episode.isWatched && !isControlsVisible) WATCHED_DIM_ALPHA else 1f
        EpisodeThumbnailImage(stillUrl = episode.stillUrl, name = episode.name, alpha = imageAlpha)
        episode.runtime?.takeIf { it > 0 }?.let { runtime ->
            EpisodeRuntimeBadge(runtime = runtime, modifier = Modifier.align(Alignment.BottomStart).padding(8.dp))
        }
        WebEpisodeActionPillOverlay(
            episode = episode,
            isControlsVisible = isControlsVisible,
            isRatingPopupOpen = isRatingPopupOpen,
            onOpenRatingPopup = onOpenRatingPopup,
            onDismissRatingPopup = onDismissRatingPopup,
            onToggleWatch = onToggleWatch,
            onRate = onRate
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
            tint = AvalonTheme.colors.textSecondary.copy(alpha = 0.35f),
            modifier = Modifier.size(28.dp)
        )
    }
}

@Composable
private fun EpisodeRuntimeBadge(runtime: Int, modifier: Modifier = Modifier) {
    val colors = AvalonTheme.colors
    Box(
        modifier = modifier
            .clip(AvalonTheme.shapes.micro)
            .background(colors.bgCanvas.copy(alpha = 0.85f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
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
    Column(
        modifier = Modifier.fillMaxWidth().height(112.dp).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (episode.isWatched) {
                    AvalonIcon(Lucide.CheckCheck, "Просмотрено", Modifier.size(15.dp), tint = colors.statusLive)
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
            Spacer(modifier = Modifier.height(4.dp))
            WebEpisodeMetadataRow(episode = episode)
        }
        AvalonText(
            text = episode.overview?.trim().orEmpty(),
            style = AvalonTheme.typography.metadata,
            color = colors.textSecondary.copy(alpha = OVERVIEW_ALPHA),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun WebEpisodeMetadataRow(episode: EpisodeItem) {
    val colors = AvalonTheme.colors
    val airDate = episode.airDate
    val hasAirDate = !airDate.isNullOrEmpty()
    val userRating = episode.userRating
    val tmdbRating = episode.voteAverage

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (hasAirDate && airDate != null) {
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
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        AvalonIcon(Lucide.Star, contentDescription = null, modifier = Modifier.size(12.dp), tint = colors.accentGold)
        AvalonText(
            text = ratingText,
            style = AvalonTheme.typography.metadata.copy(fontFeatureSettings = "tnum"),
            color = textColor,
            fontWeight = fontWeight
        )
    }
}
