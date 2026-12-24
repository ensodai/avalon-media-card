package org.ensodai.avalonmediacard.presentation.screens.player.component.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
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
import avalonmediacard.client.generated.resources.player_playing_now
import avalonmediacard.client.generated.resources.player_rating_btn
import avalonmediacard.client.generated.resources.player_season_uppercase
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

/**
 * Карточка-разделитель сезонов в сквозном горизонтальном списке.
 */
@Composable
internal fun SeasonDividerCard(seasonNumber: Int) {
    Box(
        modifier = Modifier
            .width(76.dp)
            .height(170.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
            .padding(vertical = 20.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            AvalonText(
                text = stringResource(Res.string.player_season_uppercase),
                color = Color.White.copy(alpha = 0.5f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            AvalonText(
                text = "$seasonNumber",
                color = AvalonTheme.colors.primary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}

/**
 * ТВ-карточка серии под D-Pad фокус.
 */
@Composable
internal fun TvEpisodeCard(
    episode: MediaStream,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val cardBorder = if (isPlaying) {
        Modifier.border(1.5.dp, AvalonTheme.colors.primary, RoundedCornerShape(12.dp))
    } else {
        Modifier.border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
    }
    Column(
        modifier = Modifier
            .width(235.dp)
            .avalonInteractive(
                role = AvalonInteractiveRole.Card,
                shape = RoundedCornerShape(12.dp),
                onClick = onClick
            )
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .then(cardBorder)
            .padding(5.dp)
    ) {
        TvEpisodePosterBox(episode = episode, isPlaying = isPlaying)
        Spacer(modifier = Modifier.height(6.dp))
        TvEpisodeCardFooter(episode = episode, isPlaying = isPlaying)
    }
}

@Composable
private fun TvEpisodePosterBox(
    episode: MediaStream,
    isPlaying: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(100.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.05f)),
        contentAlignment = Alignment.Center
    ) {
        val posterUrl = episode.episodePosterUrl
        if (!posterUrl.isNullOrBlank()) {
            ShimmerImage(
                model = posterUrl,
                contentDescription = episode.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            AvalonIcon(
                imageVector = Lucide.Play,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.25f),
                modifier = Modifier.size(30.dp)
            )
        }
        if (isPlaying) {
            TvEpisodePlayingOverlay()
        }
        if (episode.isWatched) {
            TvEpisodeWatchedBadge()
        }
        TvEpisodeProgressBar(
            duration = episode.durationSeconds ?: 0.0,
            progress = episode.watchedProgressSeconds ?: 0L
        )
    }
}

@Composable
private fun TvEpisodePlayingOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(AvalonTheme.colors.primary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            AvalonIcon(
                imageVector = Lucide.Play,
                contentDescription = stringResource(Res.string.player_playing_now),
                tint = Color.Black,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun BoxScope.TvEpisodeWatchedBadge() {
    Box(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(5.dp)
            .size(20.dp)
            .clip(CircleShape)
            .background(Color(WATCHED_GREEN_HEX)),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = Lucide.Check,
            contentDescription = stringResource(Res.string.player_watched),
            tint = Color.White,
            modifier = Modifier.size(12.dp)
        )
    }
}

@Composable
private fun BoxScope.TvEpisodeProgressBar(duration: Double, progress: Long) {
    if (duration <= 0.0 || progress <= 0L) return
    val fraction = (progress / duration).toFloat().coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .align(Alignment.BottomStart)
            .background(Color.Black.copy(alpha = 0.6f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction)
                .background(AvalonTheme.colors.primary)
        )
    }
}

@Composable
private fun TvEpisodeCardFooter(episode: MediaStream, isPlaying: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        val epNumStr = episode.episodeNumber?.let { stringResource(Res.string.player_episode_fmt, it) }.orEmpty()
        val epTitle = episode.episodeName ?: episode.title
        val primaryText = if (epNumStr.isNotEmpty()) "$epNumStr: $epTitle" else epTitle

        AvalonText(
            text = primaryText,
            color = if (isPlaying) AvalonTheme.colors.primary else Color.White.copy(alpha = 0.95f),
            fontSize = 12.5.sp,
            fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Medium,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 16.5.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        TvEpisodeCardMetadataRow(episode = episode)
    }
}

@Composable
private fun TvEpisodeCardMetadataRow(episode: MediaStream) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val duration = episode.durationSeconds
        val progress = episode.watchedProgressSeconds?.toDouble()
        if (duration != null && duration > 0) {
            val mins = (duration / SECONDS_PER_MINUTE).toInt()
            val hasProgress = progress != null && progress > 0 && !episode.isWatched
            val text = if (hasProgress) {
                val pMins = (progress / SECONDS_PER_MINUTE).toInt()
                stringResource(Res.string.player_duration_mins_fmt, pMins, mins)
            } else {
                stringResource(Res.string.player_duration_mins_single_fmt, mins)
            }
            AvalonText(text = text, color = Color.White.copy(alpha = 0.5f), fontSize = 11.sp)
        }
        val rating = episode.userRating
        if (rating != null) {
            val amber = Color(RATING_AMBER_HEX)
            Spacer(modifier = Modifier.width(6.dp))
            AvalonIcon(
                imageVector = Lucide.Star,
                contentDescription = stringResource(Res.string.player_rating_btn),
                tint = amber,
                modifier = Modifier.size(11.dp)
            )
            Spacer(modifier = Modifier.width(2.dp))
            AvalonText(
                text = rating.toString(),
                color = amber,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
