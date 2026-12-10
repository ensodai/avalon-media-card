package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.targets.tv.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.episodes_notifications_badge_new
import avalonmediacard.client.generated.resources.episodes_notifications_hold_for_options
import avalonmediacard.client.generated.resources.episodes_notifications_watch_episode
import avalonmediacard.client.generated.resources.player_duration_mins_single_fmt
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Film
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import org.ensodai.avalonmediacard.contract.slot.NewEpisodeCardItem
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.jetbrains.compose.resources.stringResource

private const val THUMB_ASPECT_RATIO = 16f / 9f
private const val THUMB_BG_HEX = 0xFF0D0D10
private const val WATCHED_IMAGE_ALPHA = 0.60f
private const val PLACEHOLDER_ICON_ALPHA = 0.2f
private const val PLAY_OVERLAY_ALPHA = 0.45f
private const val HINT_BG_ALPHA = 0.75f
private const val HINT_TEXT_ALPHA = 0.85f
private const val DURATION_BG_ALPHA = 0.85f
private const val DURATION_TEXT_ALPHA = 0.9f
private const val WATCHED_GREEN_HEX = 0xFF4CAF50
private const val WATCHED_BG_ALPHA = 0.95f

@Composable
internal fun TvEpisodePreview(
    item: NewEpisodeCardItem,
    isFocused: Boolean,
    formattedDate: String?,
    hasOptions: Boolean
) {
    val imageAlpha = if (item.isWatched && !isFocused) WATCHED_IMAGE_ALPHA else 1.0f
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(THUMB_ASPECT_RATIO)
            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
            .background(Color(THUMB_BG_HEX)),
        contentAlignment = Alignment.Center
    ) {
        TvEpisodePreviewImage(item = item, imageAlpha = imageAlpha)
        TvEpisodeFocusOverlay(visible = isFocused, hasOptions = hasOptions)
        TvEpisodePreviewBadges(item = item, isFocused = isFocused, formattedDate = formattedDate)
    }
}

@Composable
private fun TvEpisodePreviewImage(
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
            tint = Color.White.copy(alpha = PLACEHOLDER_ICON_ALPHA),
            modifier = Modifier.size(28.dp)
        )
    }
}

@Composable
private fun TvEpisodeFocusOverlay(
    visible: Boolean,
    hasOptions: Boolean
) {
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = PLAY_OVERLAY_ALPHA)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier.size(44.dp).shadow(8.dp, CircleShape).background(Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                AvalonIcon(
                    imageVector = Lucide.Play,
                    contentDescription = stringResource(Res.string.episodes_notifications_watch_episode),
                    tint = Color.Black,
                    modifier = Modifier.size(20.dp).offset(x = 1.5.dp)
                )
            }
            if (hasOptions) {
                TvEpisodeOptionsHint(modifier = Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

@Composable
private fun TvEpisodeOptionsHint(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(bottom = 6.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = HINT_BG_ALPHA))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        AvalonText(
            text = stringResource(Res.string.episodes_notifications_hold_for_options),
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = HINT_TEXT_ALPHA)
        )
    }
}

@Composable
private fun BoxScope.TvEpisodePreviewBadges(
    item: NewEpisodeCardItem,
    isFocused: Boolean,
    formattedDate: String?
) {
    if (item.isNew && !item.isWatched) {
        TvEpisodeNewBadge(modifier = Modifier.align(Alignment.TopStart))
    }
    if (!isFocused && formattedDate != null) {
        TvEpisodeDateBadge(formattedDate = formattedDate, modifier = Modifier.align(Alignment.TopEnd))
    }
    val duration = item.durationMinutes
    if (duration != null && duration > 0) {
        TvEpisodeDurationBadge(duration = duration, modifier = Modifier.align(Alignment.BottomStart))
    }
    if (item.isWatched) {
        TvEpisodeWatchedBadge(modifier = Modifier.align(Alignment.TopEnd))
    }
}

@Composable
private fun TvEpisodeNewBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(6.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(AvalonTheme.colors.primary)
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        AvalonText(
            text = stringResource(Res.string.episodes_notifications_badge_new),
            color = AvalonTheme.colors.onPrimary,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun TvEpisodeDateBadge(formattedDate: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(6.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = HINT_BG_ALPHA))
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        AvalonText(formattedDate, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun TvEpisodeDurationBadge(duration: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(6.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = DURATION_BG_ALPHA))
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        AvalonText(
            text = stringResource(Res.string.player_duration_mins_single_fmt, duration),
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = DURATION_TEXT_ALPHA)
        )
    }
}

@Composable
private fun TvEpisodeWatchedBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(6.dp)
            .size(22.dp)
            .clip(CircleShape)
            .background(Color(WATCHED_GREEN_HEX).copy(alpha = WATCHED_BG_ALPHA)),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(Lucide.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
    }
}
