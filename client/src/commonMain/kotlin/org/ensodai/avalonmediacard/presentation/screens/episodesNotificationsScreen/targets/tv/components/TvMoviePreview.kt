package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.targets.tv.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.episodes_notifications_badge_movie
import avalonmediacard.client.generated.resources.episodes_notifications_badge_movie_new
import avalonmediacard.client.generated.resources.player_duration_mins_single_fmt
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Film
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
private const val THUMB_BG_HEX = 0xFF0D0D10
private const val THUMB_BORDER_ALPHA = 0.25f
private const val PLACEHOLDER_ICON_ALPHA = 0.2f
private const val DURATION_BG_ALPHA = 0.85f
private const val DURATION_TEXT_ALPHA = 0.9f
private const val WATCHED_GREEN_HEX = 0xFF4CAF50
private const val WATCHED_BG_ALPHA = 0.95f
private const val PLAY_OVERLAY_ALPHA = 0.45f
private const val TV_HOVER_SCALE = 1.04f

@Composable
internal fun TvMoviePreviewBox(
    item: NewEpisodeCardItem,
    isPosterFocused: Boolean,
    onFocusChange: (Boolean) -> Unit,
    onAction: (Action) -> Unit
) {
    val clickAction = item.playAction ?: item.openDetailsAction
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .width(270.dp)
            .aspectRatio(THUMB_ASPECT_RATIO)
            .tvAndWebHoverEffect(
                scaleTarget = TV_HOVER_SCALE,
                activeBorderWidth = 2.dp,
                activeBorderColor = Color.White,
                defaultBorderWidth = 1.dp,
                defaultBorderColor = AvalonTheme.colors.outlineVariant.copy(alpha = THUMB_BORDER_ALPHA),
                shape = shape,
                tiltEnabled = false,
                onStateChange = onFocusChange,
                onClick = { clickAction?.let(onAction) }
            )
            .clip(shape)
            .background(Color(THUMB_BG_HEX))
    ) {
        TvMoviePreviewImage(item = item)
        TvMoviePreviewBadges(item.isNew, item.isWatched, item.durationMinutes)
        TvMoviePlayOverlay(visible = isPosterFocused)
    }
}

@Composable
private fun BoxScope.TvMoviePreviewImage(item: NewEpisodeCardItem) {
    val still = item.stillUrl ?: item.showPosterUrl
    if (!still.isNullOrEmpty() && still != "placeholder") {
        ShimmerImage(
            model = still,
            contentDescription = item.showTitle,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
    } else {
        AvalonIcon(
            imageVector = Lucide.Film,
            contentDescription = null,
            tint = Color.White.copy(alpha = PLACEHOLDER_ICON_ALPHA),
            modifier = Modifier.size(36.dp).align(Alignment.Center)
        )
    }
}

@Composable
private fun BoxScope.TvMoviePreviewBadges(
    isNew: Boolean,
    isWatched: Boolean,
    durationMinutes: Int?
) {
    TvMoviePremiereBadge(isNew = isNew, modifier = Modifier.align(Alignment.TopStart))
    if (durationMinutes != null && durationMinutes > 0) {
        TvMovieDurationBadge(durationMinutes = durationMinutes, modifier = Modifier.align(Alignment.BottomStart))
    }
    if (isWatched) {
        TvMovieWatchedBadge(modifier = Modifier.align(Alignment.TopEnd))
    }
}

@Composable
private fun TvMoviePremiereBadge(isNew: Boolean, modifier: Modifier = Modifier) {
    val badgeRes = if (isNew) {
        Res.string.episodes_notifications_badge_movie_new
    } else {
        Res.string.episodes_notifications_badge_movie
    }
    Box(
        modifier = modifier
            .padding(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(AvalonTheme.colors.primary)
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        AvalonText(
            text = stringResource(badgeRes),
            color = AvalonTheme.colors.onPrimary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun TvMovieDurationBadge(durationMinutes: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = DURATION_BG_ALPHA))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        AvalonText(
            text = stringResource(Res.string.player_duration_mins_single_fmt, durationMinutes),
            color = Color.White.copy(alpha = DURATION_TEXT_ALPHA),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun TvMovieWatchedBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(8.dp)
            .size(24.dp)
            .clip(CircleShape)
            .background(Color(WATCHED_GREEN_HEX).copy(alpha = WATCHED_BG_ALPHA)),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(Lucide.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun TvMoviePlayOverlay(visible: Boolean) {
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = PLAY_OVERLAY_ALPHA)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier.size(46.dp).shadow(8.dp, CircleShape).background(Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                AvalonIcon(
                    imageVector = Lucide.Play,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(22.dp).offset(x = 1.5.dp)
                )
            }
        }
    }
}
