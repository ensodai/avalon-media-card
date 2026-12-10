package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.tv.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_seasons_completed
import avalonmediacard.client.generated.resources.details_seasons_no_desc
import avalonmediacard.client.generated.resources.details_seasons_not_available
import avalonmediacard.client.generated.resources.player_duration_mins_single_fmt
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Maximize2
import com.composables.icons.lucide.Star
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource

private const val BANNER_HOVER_SCALE = 1.01f
private const val SKELETON_TITLE_WIDTH = 0.4f
private const val SKELETON_META_WIDTH = 0.25f
private const val SKELETON_DESC_WIDTH = 0.85f
private const val RATING_ROUND_FACTOR = 10
private const val BANNER_DESC_MAX_LINES = 3

@Composable
internal fun TvEpisodeInfoBanner(
    focusedEpisode: EpisodeItem?,
    isEpisodesLoading: Boolean,
    bannerFocusRequester: FocusRequester,
    onBannerFocus: (() -> Unit)?,
    onOpenDescriptionDrawer: () -> Unit
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val canOpenDescription = !isEpisodesLoading && focusedEpisode?.overview?.isNotBlank() == true

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp)
            .height(144.dp)
            .focusRequester(bannerFocusRequester)
            .onFocusChanged { if (it.hasFocus) onBannerFocus?.invoke() }
            .tvAndWebHoverEffect(
                scaleTarget = BANNER_HOVER_SCALE,
                activeBorderWidth = 1.5.dp,
                activeBorderColor = if (canOpenDescription) colors.accentPrimary else Color.Transparent,
                defaultBorderWidth = 1.dp,
                defaultBorderColor = colors.borderSubtle,
                shape = shapes.container,
                tiltEnabled = false,
                clickEnabled = canOpenDescription,
                onClick = { if (canOpenDescription) onOpenDescriptionDrawer() }
            )
            .background(colors.bgSurface, shapes.container)
            .padding(18.dp)
    ) {
        when {
            isEpisodesLoading -> BannerLoadingSkeleton()
            focusedEpisode != null -> BannerEpisodeContent(focusedEpisode, canOpenDescription)
            else -> AvalonText(
                text = stringResource(Res.string.details_seasons_not_available),
                style = AvalonTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
private fun BannerLoadingSkeleton() {
    val shapes = AvalonTheme.shapes
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.fillMaxWidth(SKELETON_TITLE_WIDTH).height(20.dp).shimmerPlaceholder(true, shapes.micro))
        Box(modifier = Modifier.fillMaxWidth(SKELETON_META_WIDTH).height(14.dp).shimmerPlaceholder(true, shapes.micro))
        Box(modifier = Modifier.fillMaxWidth(SKELETON_DESC_WIDTH).height(36.dp).shimmerPlaceholder(true, shapes.micro))
    }
}

@Composable
private fun BannerEpisodeContent(
    episode: EpisodeItem,
    canOpenDescription: Boolean
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        BannerEpisodeTitleRow(episode = episode)
        BannerEpisodeMetadataRow(episode = episode)
        BannerEpisodeDescriptionRow(overview = episode.overview, canOpenDescription = canOpenDescription)
    }
}

@Composable
private fun BannerEpisodeTitleRow(episode: EpisodeItem) {
    Row(
        modifier = Modifier.fillMaxWidth().height(28.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        AvalonText(
            text = "${episode.episodeNumber}. ${episode.name}",
            style = AvalonTheme.typography.cardTitle,
            color = AvalonTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (episode.isWatched) {
            Spacer(modifier = Modifier.width(12.dp))
            WatchedEpisodeBadge()
        }
    }
}

@Composable
private fun WatchedEpisodeBadge() {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    Row(
        modifier = Modifier
            .clip(shapes.micro)
            .background(colors.statusLive.copy(alpha = 0.15f))
            .border(1.dp, colors.statusLive.copy(alpha = 0.35f), shapes.micro)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AvalonIcon(
            Lucide.Check,
            contentDescription = null,
            tint = colors.statusLive,
            modifier = Modifier.size(12.dp)
        )
        AvalonText(
            text = stringResource(Res.string.details_seasons_completed),
            style = AvalonTheme.typography.labelSmall,
            color = colors.statusLive
        )
    }
}

@Composable
private fun BannerEpisodeMetadataRow(episode: EpisodeItem) {
    val colors = AvalonTheme.colors
    val typography = AvalonTheme.typography
    val hasDate = !episode.airDate.isNullOrEmpty()
    val runtime = episode.runtime?.takeIf { it > 0 }
    val voteAvg = episode.voteAverage?.takeIf { it > 0.0 }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (hasDate) {
            AvalonText(text = episode.airDate.orEmpty(), style = typography.metadata, color = colors.accentPrimary)
        }
        if (runtime != null) {
            if (hasDate) AvalonText(text = "•", style = typography.metadata, color = colors.textMuted)
            AvalonText(
                text = stringResource(Res.string.player_duration_mins_single_fmt, runtime),
                style = typography.metadata,
                color = colors.textSecondary
            )
        }
        if (voteAvg != null) {
            if (hasDate || runtime != null) {
                AvalonText(text = "•", style = typography.metadata, color = colors.textMuted)
            }
            val formattedRating = ((voteAvg * RATING_ROUND_FACTOR).toInt() / RATING_ROUND_FACTOR.toDouble()).toString()
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                AvalonIcon(
                    Lucide.Star,
                    contentDescription = null,
                    tint = colors.accentGold,
                    modifier = Modifier.size(12.dp)
                )
                AvalonText(text = formattedRating, style = typography.metadata, color = colors.accentGold)
            }
        }
    }
}

@Composable
private fun BannerEpisodeDescriptionRow(overview: String?, canOpenDescription: Boolean) {
    val colors = AvalonTheme.colors
    val descText = overview?.takeIf { it.isNotBlank() } ?: stringResource(Res.string.details_seasons_no_desc)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        AvalonText(
            text = descText,
            style = AvalonTheme.typography.bodyMedium,
            color = colors.textSecondary,
            maxLines = BANNER_DESC_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (canOpenDescription) {
            Spacer(modifier = Modifier.width(8.dp))
            AvalonIcon(
                imageVector = Lucide.Maximize2,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}
