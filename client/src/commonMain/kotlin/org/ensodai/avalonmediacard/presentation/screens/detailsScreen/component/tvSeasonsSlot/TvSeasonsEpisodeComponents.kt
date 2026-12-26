package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.tvSeasonsSlot

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_seasons_no_desc
import avalonmediacard.client.generated.resources.player_duration_mins_single_fmt
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.Image
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Star
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.EpisodeRatingPopup
import org.jetbrains.compose.resources.stringResource

private const val WATCHED_GREEN_HEX = 0xFF4CAF50
private const val RATING_STAR_HEX = 0xFFFFC107
private const val THUMBNAIL_BG_HEX = 0xFF1E1E1E
private const val EPISODE_THUMB_ASPECT_RATIO = 16f / 9f
private const val RATING_ROUND_FACTOR = 10
private const val OVERVIEW_MAX_LINES = 3
private const val SKELETON_TITLE_WIDTH = 0.5f
private const val SKELETON_META_WIDTH = 0.3f
private const val SKELETON_DESC_LAST_WIDTH = 0.8f
private const val BORDER_WATCHED_ALPHA = 0.3f
private const val BG_WATCHED_ALPHA = 0.2f

@Composable
internal fun EpisodeWatchAndRateColumn(
    isWatched: Boolean,
    userRating: Int?,
    onToggleWatch: () -> Unit,
    onRate: (Int) -> Unit
) {
    val watchedGreen = Color(WATCHED_GREEN_HEX)
    val checkBgColor =
        if (isWatched) watchedGreen.copy(alpha = BG_WATCHED_ALPHA) else Color.White.copy(alpha = 0.05f)
    val checkIconColor = if (isWatched) watchedGreen else Color.White.copy(alpha = 0.4f)
    val borderColor =
        if (isWatched) watchedGreen.copy(alpha = BORDER_WATCHED_ALPHA) else Color.White.copy(alpha = 0.1f)
    val checkIcon = if (isWatched) Lucide.Check else Lucide.Eye

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.width(56.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .avalonInteractive(
                    role = AvalonInteractiveRole.Control,
                    shape = CircleShape,
                    onClick = onToggleWatch
                )
                .background(checkBgColor, CircleShape)
                .border(1.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            AvalonIcon(checkIcon, null, tint = checkIconColor, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.height(12.dp))
        EpisodeRatingTrigger(userRating = userRating, onRate = onRate)
    }
}

@Composable
private fun EpisodeRatingTrigger(userRating: Int?, onRate: (Int) -> Unit) {
    var isRatingPopupExpanded by remember { mutableStateOf(false) }
    val ratingStarColor = Color(RATING_STAR_HEX)
    val starColor = if (userRating != null) ratingStarColor else Color.White.copy(alpha = 0.2f)

    Box(contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .avalonInteractive(
                    role = AvalonInteractiveRole.Control,
                    shape = AvalonTheme.shapes.segmentThumb,
                    onClick = { isRatingPopupExpanded = true }
                )
                .clip(AvalonTheme.shapes.segmentThumb)
                .padding(4.dp)
        ) {
            AvalonIcon(Lucide.Star, null, tint = starColor, modifier = Modifier.size(20.dp))
            if (userRating != null) {
                Spacer(modifier = Modifier.height(2.dp))
                AvalonText(
                    text = userRating.toString(),
                    color = ratingStarColor,
                    style = AvalonTheme.typography.microCaption,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (isRatingPopupExpanded) {
            EpisodeRatingPopup(
                currentRating = userRating,
                onDismiss = { isRatingPopupExpanded = false },
                onRate = { rating ->
                    onRate(rating)
                    isRatingPopupExpanded = false
                }
            )
        }
    }
}

@Composable
internal fun EpisodeCardContent(
    episode: EpisodeItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isActive by remember { mutableStateOf(false) }
    val titleColor by animateColorAsState(
        if (isActive) Color.White else Color.White.copy(alpha = 0.9f)
    )
    val descColor by animateColorAsState(
        if (isActive) Color.White.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.6f)
    )

    Row(
        modifier = modifier
            .avalonInteractive(
                role = AvalonInteractiveRole.Row,
                shape = AvalonTheme.shapes.media,
                onClick = onClick,
                onStateChange = { isActive = it }
            )
            .background(
                if (isActive) Color.White.copy(alpha = 0.05f) else Color.Transparent,
                AvalonTheme.shapes.media
            )
            .padding(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        EpisodeStillThumbnail(stillUrl = episode.stillUrl, isActive = isActive)
        Spacer(modifier = Modifier.width(16.dp))
        EpisodeCardDetailsColumn(
            episode = episode,
            titleColor = titleColor,
            descColor = descColor,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun EpisodeCardDetailsColumn(
    episode: EpisodeItem,
    titleColor: Color,
    descColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        AvalonText(
            text = "${episode.episodeNumber}. ${episode.name}",
            style = AvalonTheme.typography.cardTitle,
            fontWeight = FontWeight.Bold,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(6.dp))
        EpisodeMetadataRow(episode)
        Spacer(modifier = Modifier.height(8.dp))
        val overviewText = episode.overview.takeIf { !it.isNullOrEmpty() }
            ?: stringResource(Res.string.details_seasons_no_desc)
        AvalonText(
            text = overviewText,
            style = AvalonTheme.typography.metadata,
            color = descColor,
            maxLines = OVERVIEW_MAX_LINES,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EpisodeStillThumbnail(stillUrl: String?, isActive: Boolean) {
    Box(
        modifier = Modifier
            .width(160.dp)
            .aspectRatio(EPISODE_THUMB_ASPECT_RATIO)
            .clip(AvalonTheme.shapes.segmentThumb)
            .background(Color(THUMBNAIL_BG_HEX)),
        contentAlignment = Alignment.Center
    ) {
        if (!stillUrl.isNullOrEmpty() && stillUrl != "placeholder") {
            ShimmerImage(
                model = stillUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            AvalonIcon(
                imageVector = Lucide.Image,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.2f),
                modifier = Modifier.size(24.dp)
            )
        }
        AnimatedVisibility(visible = isActive, enter = fadeIn(), exit = fadeOut()) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                AvalonIcon(
                    imageVector = Lucide.Play,
                    contentDescription = "Play",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}

@Composable
private fun EpisodeMetadataRow(episode: EpisodeItem) {
    val segments = buildList<@Composable () -> Unit> {
        if (!episode.airDate.isNullOrEmpty()) {
            add {
                AvalonText(
                    text = episode.airDate.orEmpty(),
                    style = AvalonTheme.typography.microCaption,
                    color = AvalonTheme.colors.primary
                )
            }
        }
        val runtimeMins = episode.runtime?.takeIf { it > 0 }
        if (runtimeMins != null) {
            add {
                AvalonText(
                    text = stringResource(Res.string.player_duration_mins_single_fmt, runtimeMins),
                    style = AvalonTheme.typography.microCaption,
                    color = Color.White.copy(alpha = 0.5f)
                )
            }
        }
        val rating = episode.voteAverage?.takeIf { it > 0.0 }
        if (rating != null) {
            add { EpisodeInlineRatingBadge(rating = rating) }
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        segments.forEachIndexed { index, segment ->
            if (index > 0) MetadataBulletDivider()
            segment()
        }
    }
}

@Composable
private fun EpisodeInlineRatingBadge(rating: Double) {
    val formattedRating = ((rating * RATING_ROUND_FACTOR).toInt() / RATING_ROUND_FACTOR.toDouble()).toString()
    AvalonIcon(Lucide.Star, null, tint = Color(RATING_STAR_HEX), modifier = Modifier.size(12.dp))
    Spacer(modifier = Modifier.width(4.dp))
    AvalonText(
        text = formattedRating,
        color = Color.White.copy(alpha = 0.7f),
        style = AvalonTheme.typography.microCaption,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun MetadataBulletDivider() {
    AvalonText(
        text = " • ",
        color = Color.White.copy(alpha = 0.3f),
        style = AvalonTheme.typography.microCaption,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
internal fun EpisodeListItemSkeleton(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.width(56.dp)
        ) {
            Box(modifier = Modifier.size(42.dp).shimmerPlaceholder(true, CircleShape))
            Spacer(modifier = Modifier.height(12.dp))
            Box(modifier = Modifier.size(24.dp).shimmerPlaceholder(true, AvalonTheme.shapes.micro))
        }
        Spacer(modifier = Modifier.width(16.dp))
        Row(modifier = Modifier.weight(1f).padding(12.dp), verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .width(160.dp)
                    .aspectRatio(EPISODE_THUMB_ASPECT_RATIO)
                    .shimmerPlaceholder(true, AvalonTheme.shapes.segmentThumb)
            )
            Spacer(modifier = Modifier.width(16.dp))
            EpisodeTextSkeletonBlock(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun EpisodeTextSkeletonBlock(modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth(SKELETON_TITLE_WIDTH)
                .height(18.dp)
                .shimmerPlaceholder(true, AvalonTheme.shapes.micro)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth(SKELETON_META_WIDTH)
                .height(12.dp)
                .shimmerPlaceholder(true, AvalonTheme.shapes.micro)
        )
        Spacer(modifier = Modifier.height(16.dp))
        repeat(2) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .shimmerPlaceholder(true, AvalonTheme.shapes.micro)
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth(SKELETON_DESC_LAST_WIDTH)
                .height(12.dp)
                .shimmerPlaceholder(true, AvalonTheme.shapes.micro)
        )
    }
}
