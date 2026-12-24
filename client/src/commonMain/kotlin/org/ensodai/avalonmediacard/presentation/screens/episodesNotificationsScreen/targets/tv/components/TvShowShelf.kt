package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.targets.tv.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.episodes_notifications_episodes_count_1
import avalonmediacard.client.generated.resources.episodes_notifications_episodes_count_few
import avalonmediacard.client.generated.resources.episodes_notifications_episodes_count_many
import avalonmediacard.client.generated.resources.episodes_notifications_new_count
import avalonmediacard.client.generated.resources.episodes_notifications_season_prefix
import avalonmediacard.client.generated.resources.episodes_notifications_seasons_prefix
import avalonmediacard.client.generated.resources.episodes_notifications_to_show
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.NewEpisodeCardItem
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.TvHorizontalFocusProvider
import org.jetbrains.compose.resources.stringResource

private const val PLURAL_MOD_10 = 10
private const val PLURAL_MOD_100 = 100
private const val PLURAL_TEEN_START = 11
private const val PLURAL_TEEN_END = 19
private const val PLURAL_FEW_MAX = 4
private const val NEW_BADGE_BG_ALPHA = 0.2f
private const val NEW_BADGE_BORDER_ALPHA = 0.5f
private const val BUTTON_BORDER_ALPHA = 0.3f
private const val BUTTON_BG_ALPHA = 0.6f
private const val TV_SHELF_START_PADDING_DP = 16

@Composable
internal fun formatTvEpisodeCount(count: Int): String {
    val mod10 = count % PLURAL_MOD_10
    val mod100 = count % PLURAL_MOD_100
    val res = when {
        mod100 in PLURAL_TEEN_START..PLURAL_TEEN_END -> Res.string.episodes_notifications_episodes_count_many
        mod10 == 1 -> Res.string.episodes_notifications_episodes_count_1
        mod10 in 2..PLURAL_FEW_MAX -> Res.string.episodes_notifications_episodes_count_few
        else -> Res.string.episodes_notifications_episodes_count_many
    }
    return stringResource(res, count)
}

/**
 * ТВ-полка серий сериала с D-Pad центрированием фокуса.
 * Карточка полки выдержана в едином стиле приложения (surfaceVariant + outlineVariant).
 * Мини-постер не забирает фокус пульта.
 */
@Composable
fun TvShowShelf(
    showTitle: String,
    showPosterUrl: String?,
    episodes: List<NewEpisodeCardItem>,
    onAction: (Action) -> Unit,
    onEpisodeOptionsClick: ((NewEpisodeCardItem) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val openDetailsAction = episodes.firstOrNull { it.openDetailsAction != null }?.openDetailsAction

    Column(modifier = modifier.fillMaxWidth()) {
        TvShowShelfHeader(
            showTitle = showTitle,
            showPosterUrl = showPosterUrl,
            episodes = episodes,
            onOpenDetails = openDetailsAction?.let { act -> { onAction(act) } }
        )
        Spacer(modifier = Modifier.height(10.dp))
        TvShowShelfEpisodesRow(
            episodes = episodes,
            onAction = onAction,
            onEpisodeOptionsClick = onEpisodeOptionsClick
        )
    }
}

@Composable
private fun TvShowShelfHeader(
    showTitle: String,
    showPosterUrl: String?,
    episodes: List<NewEpisodeCardItem>,
    onOpenDetails: (() -> Unit)?
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            TvShowShelfPoster(showPosterUrl = showPosterUrl, showTitle = showTitle)
            Spacer(modifier = Modifier.width(12.dp))
            TvShowShelfInfo(
                showTitle = showTitle,
                seasons = episodes.mapNotNull { it.seasonNumber }.distinct().sorted(),
                episodeCount = episodes.size,
                newCount = episodes.count { it.isNew },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        if (onOpenDetails != null) TvShowShelfDetailsButton(onClick = onOpenDetails)
    }
}

@Composable
private fun TvShowShelfPoster(showPosterUrl: String?, showTitle: String) {
    Box(
        modifier = Modifier
            .width(34.dp)
            .height(48.dp)
            .clip(AvalonTheme.shapes.micro)
            .background(AvalonTheme.colors.surfaceVariant)
    ) {
        ShimmerImage(
            model = showPosterUrl,
            contentDescription = showTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
    }
}

@Composable
private fun TvShowShelfInfo(
    showTitle: String,
    seasons: List<Int>,
    episodeCount: Int,
    newCount: Int,
    modifier: Modifier = Modifier
) {
    val seasonLabel = formatTvSeasonLabel(seasons)
    Column(modifier = modifier) {
        AvalonText(
            text = showTitle,
            style = AvalonTheme.typography.cardTitle,
            fontWeight = FontWeight.Bold,
            color = AvalonTheme.colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AvalonText(
                text = "$seasonLabel${formatTvEpisodeCount(episodeCount)}",
                style = AvalonTheme.typography.microCaption,
                color = AvalonTheme.colors.onSurfaceVariant
            )
            if (newCount > 0) TvShowShelfNewBadge(newCount = newCount)
        }
    }
}

@Composable
private fun formatTvSeasonLabel(seasons: List<Int>): String = when {
    seasons.isEmpty() -> ""
    seasons.size == 1 -> stringResource(Res.string.episodes_notifications_season_prefix, seasons.first())
    else -> stringResource(Res.string.episodes_notifications_seasons_prefix, seasons.joinToString(", "))
}

@Composable
private fun TvShowShelfNewBadge(newCount: Int) {
    val badgeShape = AvalonTheme.shapes.micro
    Box(
        modifier = Modifier
            .clip(badgeShape)
            .background(AvalonTheme.colors.primary.copy(alpha = NEW_BADGE_BG_ALPHA))
            .border(1.dp, AvalonTheme.colors.primary.copy(alpha = NEW_BADGE_BORDER_ALPHA), badgeShape)
            .padding(horizontal = 6.dp, vertical = 1.5.dp)
    ) {
        AvalonText(
            text = stringResource(Res.string.episodes_notifications_new_count, newCount),
            color = AvalonTheme.colors.primary,
            style = AvalonTheme.typography.monoTech,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun TvShowShelfDetailsButton(onClick: () -> Unit) {
    val shape = AvalonTheme.shapes.segmentThumb
    Row(
        modifier = Modifier
            .avalonInteractive(
                role = AvalonInteractiveRole.Control,
                shape = shape,
                onClick = onClick,
                baseBorder = BorderStroke(1.dp, AvalonTheme.colors.outlineVariant.copy(alpha = BUTTON_BORDER_ALPHA))
            )
            .clip(shape)
            .background(AvalonTheme.colors.surface.copy(alpha = BUTTON_BG_ALPHA))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = stringResource(Res.string.episodes_notifications_to_show),
            style = AvalonTheme.typography.microCaption,
            fontWeight = FontWeight.Medium,
            color = AvalonTheme.colors.onSurface
        )
        Spacer(modifier = Modifier.width(4.dp))
        AvalonIcon(
            imageVector = Lucide.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = AvalonTheme.colors.onSurfaceVariant
        )
    }
}

@Composable
private fun TvShowShelfEpisodesRow(
    episodes: List<NewEpisodeCardItem>,
    onAction: (Action) -> Unit,
    onEpisodeOptionsClick: ((NewEpisodeCardItem) -> Unit)?
) {
    TvHorizontalFocusProvider(startPadding = TV_SHELF_START_PADDING_DP.dp) {
        LazyRow(
            contentPadding = PaddingValues(
                start = TV_SHELF_START_PADDING_DP.dp,
                end = TV_SHELF_START_PADDING_DP.dp,
                top = 6.dp,
                bottom = 6.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(
                items = episodes,
                key = { it.id }
            ) { episode ->
                TvNotificationEpisodeCard(
                    item = episode,
                    onClick = {
                        val target = episode.playAction ?: episode.openDetailsAction
                        target?.let(onAction)
                    },
                    onOptionsClick = { onEpisodeOptionsClick?.invoke(episode) }
                )
            }
        }
    }
}
