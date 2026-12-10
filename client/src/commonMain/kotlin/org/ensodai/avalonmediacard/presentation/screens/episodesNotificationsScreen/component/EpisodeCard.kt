package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component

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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.episodes_notifications_badge_new
import avalonmediacard.client.generated.resources.player_duration_mins_single_fmt
import com.composables.icons.lucide.Film
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.NewEpisodeCardItem
import org.ensodai.avalonmediacard.contract.slot.RateEpisodeCommand
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.jetbrains.compose.resources.stringResource

private const val CARD_PRESS_SCALE = 0.98f
private const val CARD_PRESS_ANIM_MS = 50
private const val THUMB_ASPECT_RATIO = 16f / 9f
private const val WATCHED_IMAGE_ALPHA = 0.65f
private const val PLACEHOLDER_ICON_ALPHA = 0.35f
private const val NEW_BADGE_BG_ALPHA = 0.20f
private const val NEW_BADGE_BORDER_ALPHA = 0.45f
private const val DURATION_BADGE_BG_ALPHA = 0.85f

@Composable
fun EpisodeCard(
    item: NewEpisodeCardItem,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    val isTouch = LocalDeviceTarget.current.isTouch
    var isHovered by remember { mutableStateOf(false) }
    var isSelectedOnTouch by remember { mutableStateOf(false) }
    var isRatingPopupOpen by remember { mutableStateOf(false) }
    var isDetailsDialogOpen by remember { mutableStateOf(false) }

    val seasonNum = item.seasonNumber ?: 1
    val epNum = item.episodeNumber ?: 1
    val onToggleWatched: () -> Unit = { onAction(buildToggleWatchedAction(item, seasonNum, epNum)) }
    val isControlsVisible = if (isTouch) isSelectedOnTouch || isRatingPopupOpen else isHovered || isRatingPopupOpen
    val uiState = EpisodeSurfaceUiState(isTouch, isControlsVisible, isRatingPopupOpen)
    val callbacks = EpisodeActionCallbacks(
        onRatingPopupChange = { isRatingPopupOpen = it },
        onToggleWatched = onToggleWatched,
        onRate = { r -> isRatingPopupOpen = false; onAction(RateEpisodeCommand(item.mediaKey, seasonNum, epNum, r)) }
    )

    EpisodeCardSurface(
        item = item,
        uiState = uiState,
        callbacks = callbacks,
        onHoverChange = { isHovered = it },
        onCardClick = {
            if (isTouch) isSelectedOnTouch = !isSelectedOnTouch
            else openEpisodeOrDetails(item, onAction) { isDetailsDialogOpen = true }
        },
        modifier = modifier
    )
    if (isDetailsDialogOpen) {
        EpisodeCardDetailsModal(item, seasonNum, epNum, onAction, onToggleWatched) { isDetailsDialogOpen = false }
    }
}

private class EpisodeSurfaceUiState(
    val isTouch: Boolean,
    val isControlsVisible: Boolean,
    val isRatingPopupOpen: Boolean
)

@Composable
private fun EpisodeCardSurface(
    item: NewEpisodeCardItem,
    uiState: EpisodeSurfaceUiState,
    callbacks: EpisodeActionCallbacks,
    onHoverChange: (Boolean) -> Unit,
    onCardClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isCardHovered by interactionSource.collectIsHoveredAsState()
    LaunchedEffect(isCardHovered) { if (!uiState.isTouch) onHoverChange(isCardHovered) }

    Column(
        modifier = modifier.episodeSurfaceStyle(
            isControlsVisible = uiState.isControlsVisible,
            isPressed = isPressed,
            isTouch = uiState.isTouch,
            interactionSource = interactionSource,
            onCardClick = onCardClick
        )
    ) {
        EpisodePreviewBox(item = item, uiState = uiState, callbacks = callbacks)
        EpisodeCardBody(item = item, isControlsVisible = uiState.isControlsVisible)
    }
}

@Composable
private fun Modifier.episodeSurfaceStyle(
    isControlsVisible: Boolean,
    isPressed: Boolean,
    isTouch: Boolean,
    interactionSource: MutableInteractionSource,
    onCardClick: () -> Unit
): Modifier {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val bgColor by animateColorAsState(if (isControlsVisible) colors.bgElevated else colors.bgSurface, label = "Bg")
    val borderColor by animateColorAsState(
        if (isControlsVisible) colors.borderStrong else colors.borderSubtle,
        label = "Border"
    )
    val scale by animateFloatAsState(
        targetValue = if (isPressed) CARD_PRESS_SCALE else 1.0f,
        animationSpec = if (isPressed) tween(CARD_PRESS_ANIM_MS) else spring(),
        label = "Scale"
    )
    return this
        .fillMaxWidth()
        .padding(vertical = 4.dp)
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .border(1.dp, borderColor, shapes.media)
        .clip(shapes.media)
        .background(bgColor, shapes.media)
        .pointerHoverIcon(PointerIcon.Hand)
        .hoverable(interactionSource = interactionSource, enabled = !isTouch)
        .clickable(interactionSource = interactionSource, indication = null, onClick = onCardClick)
}

@Composable
private fun EpisodePreviewBox(
    item: NewEpisodeCardItem,
    uiState: EpisodeSurfaceUiState,
    callbacks: EpisodeActionCallbacks
) {
    val colors = AvalonTheme.colors
    val imageAlpha = if (item.isWatched && !uiState.isControlsVisible) WATCHED_IMAGE_ALPHA else 1.0f
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(THUMB_ASPECT_RATIO)
            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
            .background(colors.bgCanvas),
        contentAlignment = Alignment.Center
    ) {
        EpisodePreviewImage(item = item, imageAlpha = imageAlpha)
        EpisodePreviewBadges(item = item)
        EpisodeActionPill(
            visible = uiState.isControlsVisible,
            isWatched = item.isWatched,
            userRating = item.userRating,
            isRatingPopupOpen = uiState.isRatingPopupOpen,
            callbacks = callbacks,
            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
        )
        if (item.isWatched) {
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp).background(colors.statusLive))
        }
    }
}

@Composable
private fun EpisodePreviewImage(
    item: NewEpisodeCardItem,
    imageAlpha: Float
) {
    val still = item.stillUrl ?: item.showPosterUrl
    if (!still.isNullOrEmpty() && still != "placeholder") {
        ShimmerImage(
            model = still,
            contentDescription = item.episodeTitle ?: item.showTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = imageAlpha }
        )
    } else {
        AvalonIcon(
            imageVector = Lucide.Film,
            contentDescription = null,
            tint = AvalonTheme.colors.textSecondary.copy(alpha = PLACEHOLDER_ICON_ALPHA),
            modifier = Modifier.size(28.dp)
        )
    }
}

@Composable
private fun BoxScope.EpisodePreviewBadges(item: NewEpisodeCardItem) {
    if (item.isNew && !item.isWatched) {
        EpisodeNewBadge(modifier = Modifier.align(Alignment.TopStart))
    }
    val durationMinutes = item.durationMinutes
    if (durationMinutes != null && durationMinutes > 0) {
        EpisodeDurationBadge(durationMinutes = durationMinutes, modifier = Modifier.align(Alignment.BottomStart))
    }
}

@Composable
private fun EpisodeNewBadge(modifier: Modifier = Modifier) {
    val colors = AvalonTheme.colors
    val micro = AvalonTheme.shapes.micro
    Box(
        modifier = modifier
            .padding(8.dp)
            .clip(micro)
            .background(colors.statusLive.copy(alpha = NEW_BADGE_BG_ALPHA))
            .border(1.dp, colors.statusLive.copy(alpha = NEW_BADGE_BORDER_ALPHA), micro)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        AvalonText(
            text = stringResource(Res.string.episodes_notifications_badge_new),
            style = AvalonTheme.typography.monoTech,
            fontWeight = FontWeight.Bold,
            color = colors.statusLive
        )
    }
}

@Composable
private fun EpisodeDurationBadge(
    durationMinutes: Int,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    Box(
        modifier = modifier
            .padding(8.dp)
            .clip(AvalonTheme.shapes.micro)
            .background(colors.bgCanvas.copy(alpha = DURATION_BADGE_BG_ALPHA))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        AvalonText(
            text = stringResource(Res.string.player_duration_mins_single_fmt, durationMinutes),
            style = AvalonTheme.typography.monoTech,
            color = colors.textPrimary
        )
    }
}
