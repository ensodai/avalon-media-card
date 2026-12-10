package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.tv.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_sources_watch
import avalonmediacard.client.generated.resources.episodes_dialog_watched
import avalonmediacard.client.generated.resources.player_duration_mins_single_fmt
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Film
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.designsystem.components.AvalonBadge
import org.ensodai.avalonmediacard.designsystem.components.AvalonBadgeVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource

private const val EPISODE_CARD_ASPECT_RATIO = 16f / 9f
private const val EPISODE_CARD_HOVER_SCALE = 1.06f
private const val WATCHED_DIM_ALPHA = 0.65f
private const val SKELETON_TITLE_WIDTH_FRACTION = 0.7f

@Composable
internal fun TvEpisodeCard(
    episode: EpisodeItem,
    isCurrentFocused: Boolean,
    onFocus: () -> Unit,
    onPlay: () -> Unit,
    onOptions: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    Column(
        modifier = modifier
            .width(260.dp)
            .padding(vertical = 4.dp)
            .tvAndWebHoverEffect(
                scaleTarget = EPISODE_CARD_HOVER_SCALE,
                activeBorderWidth = AvalonTheme.elevation.focusBorderWidth,
                activeBorderColor = colors.borderFocus,
                defaultBorderWidth = 1.dp,
                defaultBorderColor = if (isCurrentFocused) colors.borderStrong else colors.borderSubtle,
                shape = shapes.media,
                tiltEnabled = false,
                onClick = onPlay,
                onStateChange = { active ->
                    isFocused = active
                    if (active) onFocus()
                }
            )
            .background(colors.bgSurface, shapes.media)
    ) {
        TvEpisodeThumbnail(episode = episode, isFocused = isFocused)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            AvalonText(
                text = "${episode.episodeNumber}. ${episode.name}",
                style = AvalonTheme.typography.cardTitle,
                color = if (isFocused) colors.textPrimary else colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TvEpisodeThumbnail(episode: EpisodeItem, isFocused: Boolean) {
    val colors = AvalonTheme.colors
    val imageAlpha = if (episode.isWatched && !isFocused) WATCHED_DIM_ALPHA else 1.0f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(EPISODE_CARD_ASPECT_RATIO)
            .clip(AvalonTheme.shapes.media)
            .background(colors.bgCanvas),
        contentAlignment = Alignment.Center
    ) {
        if (!episode.stillUrl.isNullOrEmpty() && episode.stillUrl != "placeholder") {
            ShimmerImage(
                model = episode.stillUrl,
                contentDescription = episode.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = imageAlpha }
            )
        } else {
            AvalonIcon(
                imageVector = Lucide.Film,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.2f),
                modifier = Modifier.size(28.dp)
            )
        }
        TvEpisodePlayOverlay(visible = isFocused)
        TvEpisodeThumbnailBadges(episode = episode)
    }
}

@Composable
private fun TvEpisodePlayOverlay(visible: Boolean) {
    val colors = AvalonTheme.colors
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .shadow(8.dp, CircleShape)
                    .background(colors.accentPrimary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                AvalonIcon(
                    imageVector = Lucide.Play,
                    contentDescription = stringResource(Res.string.details_sources_watch),
                    tint = colors.onAccentPrimary,
                    modifier = Modifier.size(22.dp).offset(x = 1.5.dp)
                )
            }
        }
    }
}

@Composable
private fun BoxScope.TvEpisodeThumbnailBadges(episode: EpisodeItem) {
    val colors = AvalonTheme.colors
    val runtime = episode.runtime
    if (runtime != null && runtime > 0) {
        AvalonBadge(
            text = stringResource(Res.string.player_duration_mins_single_fmt, runtime),
            variant = AvalonBadgeVariant.Glass,
            modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
        )
    }
    if (episode.isWatched) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(24.dp)
                .clip(CircleShape)
                .background(colors.statusLive),
            contentAlignment = Alignment.Center
        ) {
            AvalonIcon(
                imageVector = Lucide.Check,
                contentDescription = stringResource(Res.string.episodes_dialog_watched),
                tint = colors.onAccentPrimary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
internal fun TvEpisodeCardSkeleton(modifier: Modifier = Modifier) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    Column(
        modifier = modifier
            .width(260.dp)
            .padding(vertical = 4.dp)
            .background(colors.bgSurface, shapes.media)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(EPISODE_CARD_ASPECT_RATIO)
                .shimmerPlaceholder(true, shapes.media)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .padding(horizontal = 10.dp)
                .fillMaxWidth(SKELETON_TITLE_WIDTH_FRACTION)
                .height(14.dp)
                .shimmerPlaceholder(true, shapes.micro)
        )
        Spacer(modifier = Modifier.height(10.dp))
    }
}
