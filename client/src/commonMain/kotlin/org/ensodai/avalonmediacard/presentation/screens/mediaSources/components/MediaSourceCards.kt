package org.ensodai.avalonmediacard.presentation.screens.mediaSources.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_sources_found_episodes
import avalonmediacard.client.generated.resources.details_sources_found_episodes_all
import avalonmediacard.client.generated.resources.details_sources_found_episodes_of
import avalonmediacard.client.generated.resources.details_sources_watch
import avalonmediacard.client.generated.resources.player_duration_mins_single_fmt
import avalonmediacard.client.generated.resources.player_episode_fmt
import com.composables.icons.lucide.Clock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Tv
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.MovieSourceUiItem
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.SeasonGroupSourceUiItem
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.SingleEpisodeSourceUiItem
import org.jetbrains.compose.resources.stringResource

private const val DISABLED_CARD_ALPHA = 0.4f
private const val SECONDS_PER_MINUTE = 60

@Composable
internal fun MovieSourceCard(
    item: MovieSourceUiItem,
    isTv: Boolean,
    isLoading: Boolean = false,
    isDisabled: Boolean = false,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val subtitleSize = if (isTv) 14.sp else 13.sp

    SourceCardShell(item.title, item.quality, isTv, isLoading, isDisabled, onClick) {
        val durationFormatted = item.durationFormatted
        if (!durationFormatted.isNullOrBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvalonIcon(
                    imageVector = Lucide.Clock,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(subtitleSize.value.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                AvalonText(
                    text = durationFormatted,
                    color = colors.textSecondary,
                    fontSize = subtitleSize,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        val channel = item.channel
        if (!channel.isNullOrBlank()) {
            AvalonText(text = "·  $channel", color = colors.textSecondary, fontSize = subtitleSize, maxLines = 1)
        }
    }
}

@Composable
internal fun SeasonGroupSourceCard(
    item: SeasonGroupSourceUiItem,
    isTv: Boolean,
    isLoading: Boolean = false,
    isDisabled: Boolean = false,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val subtitleSize = if (isTv) 14.sp else 13.sp

    SourceCardShell(item.title, item.quality, isTv, isLoading, isDisabled, onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvalonIcon(
                imageVector = Lucide.Tv,
                contentDescription = null,
                tint = colors.statusLive,
                modifier = Modifier.size(subtitleSize.value.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            AvalonText(
                text = resolveEpisodesSummaryText(item),
                color = colors.statusLive,
                fontSize = subtitleSize,
                fontWeight = FontWeight.SemiBold
            )
        }
        val channel = item.channel
        if (!channel.isNullOrBlank()) {
            AvalonText(text = "·  $channel", color = colors.textSecondary, fontSize = subtitleSize, maxLines = 1)
        }
    }
}

@Composable
internal fun SingleEpisodeSourceCard(
    item: SingleEpisodeSourceUiItem,
    isTv: Boolean,
    isLoading: Boolean = false,
    isDisabled: Boolean = false,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val subtitleSize = if (isTv) 14.sp else 13.sp

    SourceCardShell(item.title, item.quality, isTv, isLoading, isDisabled, onClick) {
        val channel = item.channel
        if (!channel.isNullOrBlank()) {
            Row(modifier = Modifier.weight(1f, fill = false), verticalAlignment = Alignment.CenterVertically) {
                AvalonIcon(
                    imageVector = Lucide.Tv,
                    contentDescription = null,
                    tint = colors.statusLive,
                    modifier = Modifier.size(subtitleSize.value.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                AvalonText(
                    text = channel,
                    color = colors.statusLive,
                    fontSize = subtitleSize,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        val durationFormatted = item.durationFormatted
        if (!durationFormatted.isNullOrBlank()) {
            AvalonText(
                text = "·  $durationFormatted",
                color = colors.textSecondary,
                fontSize = subtitleSize,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun SourceCardShell(
    title: String,
    quality: String?,
    isTv: Boolean,
    isLoading: Boolean,
    isDisabled: Boolean,
    onClick: () -> Unit,
    subtitleContent: @Composable RowScope.() -> Unit
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    AvalonSurface(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = if (isDisabled) DISABLED_CARD_ALPHA else 1f },
        shape = shapes.media,
        color = colors.bgSurface,
        border = BorderStroke(1.dp, colors.borderSubtle),
        role = AvalonInteractiveRole.Card,
        enabled = !isDisabled && !isLoading,
        onClick = onClick
    ) {
        SourceCardShellRow(
            title = title,
            quality = quality,
            isTv = isTv,
            isLoading = isLoading,
            subtitleContent = subtitleContent
        )
    }
}

@Composable
private fun SourceCardShellRow(
    title: String,
    quality: String?,
    isTv: Boolean,
    isLoading: Boolean,
    subtitleContent: @Composable RowScope.() -> Unit
) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(if (isTv) 20.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvalonText(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = if (isTv) 18.sp else 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isLoading) {
                    Spacer(modifier = Modifier.width(12.dp))
                    AvalonCircularProgressIndicator(
                        color = colors.accentPrimary,
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                content = subtitleContent
            )
        }
        if (!quality.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(16.dp))
            QualityPill(quality = quality, isTv = isTv)
        }
    }
}

@Composable
private fun resolveEpisodesSummaryText(item: SeasonGroupSourceUiItem): String {
    val total = item.episodesTotal
    return when {
        total != null && total > 0 && item.episodesCount >= total ->
            stringResource(Res.string.details_sources_found_episodes_all, item.episodesCount)
        total != null && total > 0 ->
            stringResource(Res.string.details_sources_found_episodes_of, item.episodesCount, total)
        else ->
            stringResource(Res.string.details_sources_found_episodes, item.episodesCount)
    }
}

@Composable
internal fun MappedEpisodeCard(source: MediaStream, isTv: Boolean, onClick: () -> Unit) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvAndWebHoverEffect(scaleTarget = 1.02f, shape = shapes.media, onClick = onClick)
            .background(
                brush = Brush.horizontalGradient(listOf(colors.accentPrimary.copy(alpha = 0.15f), colors.bgElevated)),
                shape = shapes.media
            )
            .border(1.dp, colors.accentPrimary.copy(alpha = 0.3f), shapes.media)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        MappedEpisodePoster(posterUrl = source.episodePosterUrl)
        MappedEpisodeInfo(source = source, isTv = isTv, modifier = Modifier.weight(1f))
        MappedEpisodeWatchPill(isTv = isTv)
    }
}

@Composable
private fun MappedEpisodeInfo(source: MediaStream, isTv: Boolean, modifier: Modifier = Modifier) {
    val colors = AvalonTheme.colors
    Column(modifier = modifier) {
        AvalonText(
            text = resolveMappedEpisodeTitle(source),
            color = colors.textPrimary,
            fontSize = if (isTv) 16.sp else 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val duration = source.durationSeconds
        if (duration != null && duration > 0) {
            val mins = (duration / SECONDS_PER_MINUTE).toInt()
            AvalonText(
                text = stringResource(Res.string.player_duration_mins_single_fmt, mins),
                color = colors.textSecondary,
                fontSize = if (isTv) 14.sp else 12.sp
            )
        }
    }
}

@Composable
private fun MappedEpisodeWatchPill(isTv: Boolean) {
    val colors = AvalonTheme.colors
    val shape = AvalonTheme.shapes.control
    Box(
        modifier = Modifier
            .background(colors.accentPrimary.copy(alpha = 0.2f), shape)
            .border(1.dp, colors.accentPrimary.copy(alpha = 0.5f), shape)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        AvalonText(
            text = stringResource(Res.string.details_sources_watch),
            color = colors.accentPrimary,
            fontSize = if (isTv) 14.sp else 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun MappedEpisodePoster(posterUrl: String?) {
    val colors = AvalonTheme.colors
    val shape = AvalonTheme.shapes.control

    if (!posterUrl.isNullOrBlank()) {
        ShimmerImage(
            model = posterUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.width(100.dp).height(56.dp).clip(shape)
        )
    } else {
        Box(
            modifier = Modifier.size(56.dp).background(colors.accentPrimary.copy(alpha = 0.2f), shape),
            contentAlignment = Alignment.Center
        ) {
            AvalonIcon(
                imageVector = Lucide.Play,
                contentDescription = null,
                tint = colors.accentPrimary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun resolveMappedEpisodeTitle(source: MediaStream): String {
    val epName = source.episodeName
    val epNum = source.episodeNumber
    return when {
        !epName.isNullOrBlank() && epName != source.title -> if (epNum != null) "$epNum. $epName" else epName
        source.seasonNumber != null && epNum != null -> stringResource(Res.string.player_episode_fmt, epNum)
        else -> source.title
    }
}
