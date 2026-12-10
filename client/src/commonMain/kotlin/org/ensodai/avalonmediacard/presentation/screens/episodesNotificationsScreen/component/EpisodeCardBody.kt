package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.episodes_notifications_episode_fallback
import avalonmediacard.client.generated.resources.episodes_notifications_mark_watched
import com.composables.icons.lucide.CheckCheck
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Star
import org.ensodai.avalonmediacard.contract.slot.NewEpisodeCardItem
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

private const val METADATA_DOT_ALPHA = 0.5f
private const val RATING_ROUND_FACTOR = 10

@Composable
internal fun EpisodeCardBody(
    item: NewEpisodeCardItem,
    isControlsVisible: Boolean
) {
    val colors = AvalonTheme.colors
    val formattedDate = formatReleaseDate(item.airDate)
    val overview = item.overview?.trim()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(116.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            EpisodeCardTitleRow(item = item, isControlsVisible = isControlsVisible)
            Spacer(modifier = Modifier.height(4.dp))
            EpisodeCardMetadataRow(
                formattedDate = formattedDate,
                userRating = item.userRating,
                voteAverage = item.voteAverage
            )
        }
        if (!overview.isNullOrBlank()) {
            AvalonText(
                text = overview,
                style = AvalonTheme.typography.metadata,
                color = colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Spacer(modifier = Modifier.height(1.dp))
        }
    }
}

@Composable
private fun EpisodeCardTitleRow(
    item: NewEpisodeCardItem,
    isControlsVisible: Boolean
) {
    val colors = AvalonTheme.colors
    val epTitleColor by animateColorAsState(
        targetValue = if (isControlsVisible) colors.accentPrimary else colors.textPrimary,
        label = "EpTitleColor"
    )
    val epCode = formatEpisodeCode(item.seasonNumber, item.episodeNumber)
    val fallbackTitle = item.episodeNumber?.let {
        stringResource(Res.string.episodes_notifications_episode_fallback, it)
    }.orEmpty()
    val epTitle = item.episodeTitle?.ifBlank { null } ?: fallbackTitle

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (item.isWatched) {
            AvalonIcon(
                imageVector = Lucide.CheckCheck,
                contentDescription = stringResource(Res.string.episodes_notifications_mark_watched),
                tint = colors.statusLive,
                modifier = Modifier.size(15.dp)
            )
        }
        AvalonText(
            text = if (epCode.isNotEmpty()) "$epCode · $epTitle" else epTitle,
            style = AvalonTheme.typography.cardTitle,
            color = epTitleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

private fun formatEpisodeCode(seasonNumber: Int?, episodeNumber: Int?): String {
    val seasonPart = seasonNumber?.let { "S${it.toString().padStart(2, '0')}" }
    val epPart = episodeNumber?.let { "E${it.toString().padStart(2, '0')}" }
    return listOfNotNull(seasonPart, epPart).joinToString(" · ")
}

@Composable
private fun EpisodeCardMetadataRow(
    formattedDate: String?,
    userRating: Int?,
    voteAverage: Double?
) {
    val colors = AvalonTheme.colors
    val effectiveRating = userRating?.toDouble() ?: voteAverage
    val hasRating = effectiveRating != null && effectiveRating > 0.0

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (formattedDate != null) {
            AvalonText(text = formattedDate, style = AvalonTheme.typography.metadata, color = colors.textSecondary)
        }
        if (hasRating && effectiveRating != null) {
            if (formattedDate != null) {
                AvalonText(
                    text = "·",
                    style = AvalonTheme.typography.metadata,
                    color = colors.textSecondary.copy(alpha = METADATA_DOT_ALPHA)
                )
            }
            EpisodeRatingMetaBadge(userRating = userRating, effectiveRating = effectiveRating)
        }
    }
}

@Composable
private fun EpisodeRatingMetaBadge(
    userRating: Int?,
    effectiveRating: Double
) {
    val ratingText = if (userRating != null && userRating > 0) {
        "$userRating"
    } else {
        ((effectiveRating * RATING_ROUND_FACTOR).toInt() / RATING_ROUND_FACTOR.toDouble()).toString()
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        AvalonIcon(
            imageVector = Lucide.Star,
            contentDescription = null,
            tint = AvalonTheme.colors.accentGold,
            modifier = Modifier.size(12.dp)
        )
        AvalonText(
            text = ratingText,
            style = AvalonTheme.typography.metadata,
            fontWeight = FontWeight.SemiBold,
            color = AvalonTheme.colors.accentGold
        )
    }
}
