package org.ensodai.avalonmediacard.presentation.screens.player.component.pc

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.player_duration_mins_fmt
import avalonmediacard.client.generated.resources.player_duration_mins_single_fmt
import avalonmediacard.client.generated.resources.player_episode_fmt
import avalonmediacard.client.generated.resources.player_now_playing
import avalonmediacard.client.generated.resources.player_rate
import avalonmediacard.client.generated.resources.player_watched
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Star
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.jetbrains.compose.resources.stringResource

private const val WATCHED_GREEN_HEX = 0xFF4CAF50
private const val RATING_AMBER_HEX = 0xFFFFC107
private const val SECONDS_PER_MINUTE = 60
private const val SHIMMER_ITEM_COUNT = 6
private const val SHIMMER_TITLE_WIDTH_FRACTION = 0.8f
private const val SHIMMER_SUBTITLE_WIDTH_FRACTION = 0.5f

@Composable
fun PlayerEpisodeCard(
    source: MediaStream,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    var isHovered by remember { mutableStateOf(false) }
    val bgColor by animateColorAsState(
        targetValue = if (isHovered) Color.White.copy(alpha = 0.08f) else Color.Transparent,
        label = "episode_bg_color"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp)
            .padding(vertical = 2.dp)
            .avalonInteractive(
                role = AvalonInteractiveRole.Row,
                shape = RoundedCornerShape(8.dp),
                onStateChange = { isHovered = it },
                onClick = onClick
            )
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EpisodePosterBox(posterUrl = source.episodePosterUrl, isPlaying = isPlaying)
        Column(modifier = Modifier.weight(1f).padding(start = 12.dp, end = 4.dp)) {
            AvalonText(
                text = resolveEpisodePrimaryText(source),
                color = if (isPlaying) AvalonTheme.colors.primary else Color.White.copy(alpha = 0.9f),
                fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Medium,
                fontSize = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.weight(1f))
            EpisodeMetadataRow(source = source)
            EpisodeProgressBar(source.watchedProgressSeconds?.toDouble(), source.durationSeconds, source.isWatched)
        }
    }
}

@Composable
private fun EpisodePosterBox(
    posterUrl: String?,
    isPlaying: Boolean
) {
    Box(
        modifier = Modifier
            .width(114.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = 0.05f)),
        contentAlignment = Alignment.Center
    ) {
        if (!posterUrl.isNullOrBlank()) {
            ShimmerImage(
                model = posterUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (isPlaying) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)))
            AvalonIcon(
                imageVector = Lucide.Play,
                contentDescription = stringResource(Res.string.player_now_playing),
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        } else if (posterUrl.isNullOrBlank()) {
            AvalonIcon(
                imageVector = Lucide.Play,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.2f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun resolveEpisodePrimaryText(source: MediaStream): String {
    val epNum = source.episodeNumber
    val epName = source.episodeName
    return when {
        !epName.isNullOrBlank() && epName != source.title -> formatEpisodeTitle(epNum, epName)
        epNum != null -> stringResource(Res.string.player_episode_fmt, epNum)
        else -> source.title
    }
}

private fun formatEpisodeTitle(epNum: Int?, epName: String): String =
    if (epNum == null) {
        epName
    } else {
        val prefix = "$epNum. "
        val cleanName = if (epName.startsWith(prefix)) epName.removePrefix(prefix).trim() else epName
        "$epNum. $cleanName"
    }

@Composable
private fun EpisodeMetadataRow(source: MediaStream) {
    val duration = source.durationSeconds
    val progress = source.watchedProgressSeconds?.toDouble()
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (duration != null && duration > 0) {
            val mins = (duration / SECONDS_PER_MINUTE).toInt()
            val hasProgress = progress != null && progress > 0 && !source.isWatched
            val text = if (hasProgress) {
                val pMins = (progress / SECONDS_PER_MINUTE).toInt()
                stringResource(Res.string.player_duration_mins_fmt, pMins, mins)
            } else {
                stringResource(Res.string.player_duration_mins_single_fmt, mins)
            }
            AvalonText(text = text, color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
        }
        if (source.isWatched) {
            EpisodeWatchedBadge()
        }
        source.userRating?.let { rating ->
            EpisodeRatingBadge(rating = rating)
        }
    }
}

@Composable
private fun EpisodeWatchedBadge() {
    Spacer(modifier = Modifier.width(8.dp))
    Box(
        modifier = Modifier
            .size(16.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(WATCHED_GREEN_HEX)),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = Lucide.Check,
            contentDescription = stringResource(Res.string.player_watched),
            tint = Color.White,
            modifier = Modifier.size(10.dp)
        )
    }
}

@Composable
private fun EpisodeRatingBadge(rating: Int) {
    val amber = Color(RATING_AMBER_HEX)
    Spacer(modifier = Modifier.width(8.dp))
    AvalonIcon(
        imageVector = Lucide.Star,
        contentDescription = stringResource(Res.string.player_rate),
        tint = amber,
        modifier = Modifier.size(12.dp)
    )
    Spacer(modifier = Modifier.width(2.dp))
    AvalonText(
        text = rating.toString(),
        color = amber,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun EpisodeProgressBar(
    progress: Double?,
    duration: Double?,
    isWatched: Boolean
) {
    val hasValidRange = (progress ?: 0.0) > 0.0 && (duration ?: 0.0) > 0.0
    if (!hasValidRange || isWatched) return
    val fraction = ((progress ?: 0.0) / (duration ?: 1.0)).toFloat().coerceIn(0f, 1f)
    Spacer(modifier = Modifier.height(4.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.dp)
            .background(Color.White.copy(alpha = 0.2f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction = fraction)
                .fillMaxHeight()
                .background(AvalonTheme.colors.primary)
        )
    }
}

@Composable
fun EpisodesShimmer(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxSize().padding(top = 24.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp)
                .height(40.dp)
                .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp))
        )
        repeat(SHIMMER_ITEM_COUNT) {
            EpisodesShimmerRow()
        }
    }
}

@Composable
private fun EpisodesShimmerRow() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(140.dp)
                .height(80.dp)
                .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(8.dp))
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f).align(Alignment.CenterVertically)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(SHIMMER_TITLE_WIDTH_FRACTION)
                    .height(16.dp)
                    .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(4.dp))
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(SHIMMER_SUBTITLE_WIDTH_FRACTION)
                    .height(12.dp)
                    .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(4.dp))
            )
        }
    }
}
