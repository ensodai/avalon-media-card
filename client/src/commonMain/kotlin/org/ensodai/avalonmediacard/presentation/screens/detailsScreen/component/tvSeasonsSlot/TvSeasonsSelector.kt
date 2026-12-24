package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.tvSeasonsSlot

import androidx.compose.animation.animateContentSize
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_seasons_completed
import avalonmediacard.client.generated.resources.details_seasons_header
import avalonmediacard.client.generated.resources.details_seasons_mark_season
import avalonmediacard.client.generated.resources.details_seasons_not_available
import avalonmediacard.client.generated.resources.details_seasons_show_all_fmt
import avalonmediacard.client.generated.resources.details_seasons_watching
import avalonmediacard.client.generated.resources.player_watched
import com.composables.icons.lucide.CheckCheck
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.contract.slot.SeasonItem
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonScrollableTabRow
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder
import org.jetbrains.compose.resources.stringResource

private const val WATCHED_GREEN_HEX = 0xFF4CAF50
private const val SEASON_SKELETON_COUNT = 3
private const val EPISODE_SKELETON_COUNT = 4
private const val MAX_VISIBLE_EPISODES = 5
private const val BORDER_WATCHED_ALPHA = 0.3f
private const val BG_WATCHED_ALPHA = 0.2f

@Composable
fun TvSeasonsSlotContent(
    component: SlotData.TvSeasons,
    isLoading: Boolean,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    if (component.seasons.isEmpty() && !isLoading) return

    Column(modifier = modifier.fillMaxWidth()) {
        AvalonText(
            modifier = Modifier
                .shimmerPlaceholder(isLoading, AvalonTheme.shapes.micro)
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            text = stringResource(Res.string.details_seasons_header),
            style = AvalonTheme.typography.sectionTitle,
            fontWeight = FontWeight.Bold,
            color = if (isLoading) Color.Transparent else Color.White
        )
        Spacer(modifier = Modifier.height(16.dp))
        SeasonTabsSection(component = component, isLoading = isLoading, onAction = onAction)
        Spacer(modifier = Modifier.height(16.dp))
        MarkSeasonAsWatchedButton(isLoading = isLoading, component = component, onAction = onAction)
        Spacer(modifier = Modifier.height(24.dp))
        SeasonEpisodesListSection(component = component, isLoading = isLoading, onAction = onAction)
    }
}

@Composable
private fun SeasonTabsSection(
    component: SlotData.TvSeasons,
    isLoading: Boolean,
    onAction: (Action) -> Unit
) {
    if (isLoading) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp)
        ) {
            repeat(SEASON_SKELETON_COUNT) { SeasonTabSkeleton() }
        }
        return
    }
    val selectedSeason = component.seasons
        .firstOrNull { it.seasonNumber == component.selectedSeasonNumber }
        ?: component.seasons.firstOrNull()
        ?: return

    AvalonScrollableTabRow(
        items = component.seasons,
        selectedItem = selectedSeason,
        onItemSelected = { season ->
            if (season != selectedSeason) season.selectAction?.let(onAction)
        },
        modifier = Modifier.padding(horizontal = 32.dp),
        leadingIcon = { season -> SeasonTabLeadingIcon(season) },
        itemLabel = { season ->
            AvalonText(
                text = season.name,
                style = AvalonTheme.typography.uiLabel,
                fontWeight = if (season == selectedSeason) FontWeight.SemiBold else FontWeight.Medium
            )
        },
        trailingBadge = { season ->
            if (season.episodeCount > 0 && season != selectedSeason) {
                AvalonText(
                    text = "${season.episodeCount}",
                    style = AvalonTheme.typography.monoTech,
                    color = AvalonTheme.colors.textSecondary.copy(alpha = 0.6f)
                )
            }
        }
    )
}

@Composable
private fun SeasonTabLeadingIcon(season: SeasonItem) {
    when {
        season.isFullyWatched -> AvalonIcon(
            imageVector = Lucide.CheckCheck,
            contentDescription = stringResource(Res.string.details_seasons_completed),
            tint = AvalonTheme.colors.statusLive,
            modifier = Modifier.size(15.dp)
        )
        season.isWatching -> AvalonIcon(
            imageVector = Lucide.Eye,
            contentDescription = stringResource(Res.string.details_seasons_watching),
            tint = AvalonTheme.colors.accentPrimary,
            modifier = Modifier.size(15.dp)
        )
    }
}

@Composable
private fun SeasonEpisodesListSection(
    component: SlotData.TvSeasons,
    isLoading: Boolean,
    onAction: (Action) -> Unit
) {
    val activeSeasonContent = component.seasonContents[component.selectedSeasonNumber]
    val isEpisodesLoading =
        activeSeasonContent?.isLoading == true || (activeSeasonContent == null && !isLoading)
    var isListExpanded by remember(component.selectedSeasonNumber) { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth().animateContentSize().zIndex(1f),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        when {
            isLoading || isEpisodesLoading -> repeat(EPISODE_SKELETON_COUNT) {
                EpisodeListItemSkeleton(modifier = Modifier.padding(horizontal = 32.dp))
            }
            activeSeasonContent?.episodes.isNullOrEmpty() -> AvalonText(
                text = stringResource(Res.string.details_seasons_not_available),
                color = Color.White.copy(alpha = 0.5f),
                style = AvalonTheme.typography.uiLabel,
                modifier = Modifier.padding(vertical = 16.dp)
            )
            else -> SeasonEpisodesListItems(
                episodes = activeSeasonContent.episodes.orEmpty(),
                isListExpanded = isListExpanded,
                onAction = onAction,
                onExpand = { isListExpanded = true }
            )
        }
    }
}

@Composable
private fun SeasonEpisodesListItems(
    episodes: List<EpisodeItem>,
    isListExpanded: Boolean,
    onAction: (Action) -> Unit,
    onExpand: () -> Unit
) {
    val visible = if (isListExpanded) episodes else episodes.take(MAX_VISIBLE_EPISODES)
    visible.forEach { episode ->
        key(episode.id) {
            EpisodeListItem(
                modifier = Modifier.padding(horizontal = 32.dp),
                episode = episode,
                isWatched = episode.isWatched,
                userRating = episode.userRating,
                onClick = { episode.playAction?.let(onAction) },
                onToggleWatch = { episode.toggleWatchedAction?.let(onAction) },
                onRate = { _ -> }
            )
        }
    }
    if (episodes.size > MAX_VISIBLE_EPISODES && !isListExpanded) {
        ShowAllEpisodesButton(totalCount = episodes.size, onExpand = onExpand)
    }
}

@Composable
private fun ShowAllEpisodesButton(totalCount: Int, onExpand: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp)
            .avalonInteractive(
                role = AvalonInteractiveRole.Row,
                shape = AvalonTheme.shapes.segmentThumb,
                onClick = onExpand
            )
            .clip(AvalonTheme.shapes.segmentThumb)
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.1f), AvalonTheme.shapes.segmentThumb)
            .padding(vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvalonText(
                text = stringResource(Res.string.details_seasons_show_all_fmt, totalCount),
                color = Color.White,
                style = AvalonTheme.typography.uiLabel,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.width(8.dp))
            AvalonIcon(
                imageVector = Lucide.ChevronDown,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.5f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun EpisodeListItem(
    modifier: Modifier,
    episode: EpisodeItem,
    isWatched: Boolean = false,
    userRating: Int? = null,
    onClick: () -> Unit,
    onToggleWatch: () -> Unit,
    onRate: (Int) -> Unit
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EpisodeWatchAndRateColumn(
            isWatched = isWatched,
            userRating = userRating,
            onToggleWatch = onToggleWatch,
            onRate = onRate
        )
        Spacer(modifier = Modifier.width(16.dp))
        EpisodeCardContent(
            episode = episode,
            onClick = onClick,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MarkSeasonAsWatchedButton(
    isLoading: Boolean,
    component: SlotData.TvSeasons,
    onAction: (Action) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isLoading || component.seasons.isEmpty()) return@Row
        val activeSeason =
            component.seasons.find { it.seasonNumber == component.selectedSeasonNumber }
        MarkSeasonWatchedChip(
            isSeasonWatched = activeSeason?.isFullyWatched ?: false,
            onClick = { activeSeason?.markWatchedAction?.let(onAction) }
        )
    }
}

@Composable
private fun MarkSeasonWatchedChip(
    isSeasonWatched: Boolean,
    onClick: () -> Unit
) {
    val watchedGreen = Color(WATCHED_GREEN_HEX)
    val bgColor =
        if (isSeasonWatched) watchedGreen.copy(alpha = BG_WATCHED_ALPHA) else Color.White.copy(alpha = 0.05f)
    val iconColor = if (isSeasonWatched) watchedGreen else Color.White.copy(alpha = 0.5f)
    val textColor = if (isSeasonWatched) watchedGreen else Color.White.copy(alpha = 0.8f)
    val borderColor =
        if (isSeasonWatched) watchedGreen.copy(alpha = BORDER_WATCHED_ALPHA) else Color.White.copy(alpha = 0.1f)
    val labelRes = if (isSeasonWatched) Res.string.player_watched else Res.string.details_seasons_mark_season

    Row(
        modifier = Modifier
            .avalonInteractive(
                role = AvalonInteractiveRole.Control,
                shape = AvalonTheme.shapes.segmentThumb,
                onClick = onClick
            )
            .clip(AvalonTheme.shapes.segmentThumb)
            .background(bgColor)
            .border(1.dp, borderColor, AvalonTheme.shapes.segmentThumb)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonIcon(
            imageVector = Lucide.CheckCheck,
            contentDescription = stringResource(Res.string.details_seasons_mark_season),
            tint = iconColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        AvalonText(
            text = stringResource(labelRes),
            color = textColor,
            style = AvalonTheme.typography.metadata,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun SeasonTabSkeleton() {
    Box(
        modifier = Modifier
            .width(100.dp)
            .height(40.dp)
            .shimmerPlaceholder(true, AvalonTheme.shapes.segmentThumb)
    )
}
