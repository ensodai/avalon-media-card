package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.episodes_notifications_badge_movie
import avalonmediacard.client.generated.resources.episodes_notifications_badge_movie_new
import avalonmediacard.client.generated.resources.player_duration_mins_single_fmt
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.NewEpisodeCardItem
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource

private const val THUMB_ASPECT_RATIO = 16f / 9f
private const val PREVIEW_BG_HEX = 0xFF0D0D10
private const val HOVER_SCALE_TARGET = 1.02f
private const val HOVER_BORDER_ALPHA = 0.4f
private const val BADGE_DARK_BG_ALPHA = 0.75f
private const val PLAY_OVERLAY_BG_ALPHA = 0.45f

@Composable
internal fun MoviePreviewThumbnail(
    item: NewEpisodeCardItem,
    formattedDate: String?,
    isTv: Boolean,
    playOverlayAlpha: Float,
    onHoverChange: (Boolean) -> Unit,
    onAction: (Action) -> Unit
) {
    val clickAction = item.playAction ?: item.openDetailsAction
    val shape = AvalonTheme.shapes.control
    Box(
        modifier = Modifier
            .width(if (isTv) 280.dp else 240.dp)
            .aspectRatio(THUMB_ASPECT_RATIO)
            .clip(shape)
            .background(Color(PREVIEW_BG_HEX))
            .tvAndWebHoverEffect(
                scaleTarget = HOVER_SCALE_TARGET,
                activeBorderWidth = 1.5.dp,
                activeBorderColor = Color.White.copy(alpha = HOVER_BORDER_ALPHA),
                defaultBorderWidth = 0.dp,
                shape = shape,
                tiltEnabled = false,
                onStateChange = onHoverChange,
                onClick = { clickAction?.let(onAction) }
            )
    ) {
        ShimmerImage(
            model = item.stillUrl ?: item.showPosterUrl,
            contentDescription = item.showTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        MoviePreviewBadges(item.isNew, formattedDate, item.durationMinutes)
        if (playOverlayAlpha > 0f) MoviePlayOverlay(alpha = playOverlayAlpha)
    }
}

@Composable
private fun BoxScope.MoviePreviewBadges(
    isNew: Boolean,
    formattedDate: String?,
    durationMinutes: Int?
) {
    val badgeTextRes = if (isNew) {
        Res.string.episodes_notifications_badge_movie_new
    } else {
        Res.string.episodes_notifications_badge_movie
    }
    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(8.dp)
            .clip(AvalonTheme.shapes.micro)
            .background(AvalonTheme.colors.primary)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        AvalonText(
            text = stringResource(badgeTextRes),
            color = AvalonTheme.colors.onPrimary,
            style = AvalonTheme.typography.monoTech,
            fontWeight = FontWeight.Bold
        )
    }
    if (formattedDate != null) MovieDarkBadge(formattedDate, Modifier.align(Alignment.TopEnd))
    if (durationMinutes != null && durationMinutes > 0) {
        MovieDarkBadge(
            text = stringResource(Res.string.player_duration_mins_single_fmt, durationMinutes),
            modifier = Modifier.align(Alignment.BottomEnd)
        )
    }
}

@Composable
private fun MovieDarkBadge(
    text: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .padding(8.dp)
            .clip(AvalonTheme.shapes.micro)
            .background(Color.Black.copy(alpha = BADGE_DARK_BG_ALPHA))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        AvalonText(
            text = text,
            color = Color.White,
            style = AvalonTheme.typography.monoTech,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun MoviePlayOverlay(alpha: Float) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha }
            .background(Color.Black.copy(alpha = PLAY_OVERLAY_BG_ALPHA)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(AvalonTheme.shapes.circle)
                .background(AvalonTheme.colors.primary),
            contentAlignment = Alignment.Center
        ) {
            AvalonIcon(
                imageVector = Lucide.Play,
                contentDescription = null,
                tint = AvalonTheme.colors.onPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
