package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.web.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_seasons_header
import avalonmediacard.client.generated.resources.details_seasons_not_available
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.contract.slot.SeasonItem
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.CarouselNavigationZone
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.SlotErrorCard
import org.jetbrains.compose.resources.stringResource

private const val TARGET_VISIBLE_EPISODES = 3.4f
private const val VISIBLE_GAP_COUNT = 3
private const val EPISODE_CARD_SPACING_DP = 18
private const val MIN_EPISODE_CARD_WIDTH_DP = 240
private const val MAX_EPISODE_CARD_WIDTH_DP = 360
private const val CROSSFADE_DURATION_MS = 200
private const val HEADER_TABS_GAP_DP = 12
private const val TABS_SHELF_GAP_DP = 18
private const val SECTION_PADDING_V_DP = 16
private const val EMPTY_STATE_HEIGHT_DP = 140
private const val SCROLL_JUMP_ITEMS = 3

@Composable
fun WebTvSeasonsSection(
    state: SlotUiState<SlotData.TvSeasons>?,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    if (state == null) return
    if (state.hasError && state.error != null) {
        SlotErrorCard(
            message = state.error,
            retryAction = state.retryAction,
            onAction = onAction,
            modifier = modifier
        )
        return
    }
    val component = state.data ?: SlotData.TvSeasons(emptyList(), 1, emptyMap())
    val isLoading = state.isLoading || state.isInitialLoading
    if (component.seasons.isNotEmpty() || isLoading) {
        WebTvSeasonsSectionContent(
            component = component,
            isLoading = isLoading,
            onAction = onAction,
            modifier = modifier
        )
    }
}

@Composable
private fun WebTvSeasonsSectionContent(
    component: SlotData.TvSeasons,
    isLoading: Boolean,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedSeason = component.seasons.find { it.seasonNumber == component.selectedSeasonNumber }
        ?: component.seasons.firstOrNull()
    val activeContent = component.seasonContents[component.selectedSeasonNumber]
    val isEpisodesLoading = isLoading || activeContent?.isLoading == true ||
        (activeContent == null && component.seasons.isNotEmpty())
    val episodes = activeContent?.episodes.orEmpty()
    val seasonsScrollState = rememberLazyListState()
    val episodesScrollState = rememberLazyListState()
    var activeTouchEpisodeId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(component.selectedSeasonNumber) { activeTouchEpisodeId = null }
    SeasonTabAutoScrollEffect(component, seasonsScrollState)
    EpisodesAutoScrollEffect(component.selectedSeasonNumber, episodes, isEpisodesLoading, episodesScrollState)

    val summary = remember(component.seasons) { computeSeasonsSummary(component.seasons) }
    val shelfContent = WebEpisodesShelfContent(isEpisodesLoading, episodes, component.selectedSeasonNumber)
    val shelfState = WebEpisodesShelfState(
        content = shelfContent,
        scrollState = episodesScrollState,
        activeTouchEpisodeId = activeTouchEpisodeId,
        onToggleTouchEpisode = { epId -> activeTouchEpisodeId = if (activeTouchEpisodeId == epId) null else epId },
        onAction = onAction
    )
    Column(modifier = modifier.fillMaxWidth().padding(vertical = SECTION_PADDING_V_DP.dp)) {
        WebTvSeasonsHeader(isLoading, component.seasons.isNotEmpty(), summary, selectedSeason, onAction)
        Spacer(modifier = Modifier.height(HEADER_TABS_GAP_DP.dp))
        val tabState = WebSeasonsTabState(
            component.seasons, component.selectedSeasonNumber, episodes.isNotEmpty(), isLoading
        )
        WebSeasonsTabRow(tabState = tabState, scrollState = seasonsScrollState, onAction = onAction)
        Spacer(modifier = Modifier.height(TABS_SHELF_GAP_DP.dp))
        WebEpisodesShelfPane(shelfState = shelfState)
    }
}

@Composable
private fun SeasonTabAutoScrollEffect(
    component: SlotData.TvSeasons,
    seasonsScrollState: LazyListState
) {
    val selectedIndex = remember(component.selectedSeasonNumber, component.seasons) {
        component.seasons.indexOfFirst { it.seasonNumber == component.selectedSeasonNumber }
    }
    LaunchedEffect(selectedIndex) {
        if (selectedIndex < 0) return@LaunchedEffect
        val visible = seasonsScrollState.layoutInfo.visibleItemsInfo.map { it.index }
        if (visible.isNotEmpty() && selectedIndex !in visible) {
            seasonsScrollState.animateScrollToItem(selectedIndex)
        }
    }
}

@Composable
private fun EpisodesAutoScrollEffect(
    selectedSeasonNumber: Int,
    episodes: List<EpisodeItem>,
    isEpisodesLoading: Boolean,
    episodesScrollState: LazyListState
) {
    var lastScrolledSeason by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(selectedSeasonNumber, isEpisodesLoading) {
        val shouldScroll = !isEpisodesLoading && episodes.isNotEmpty() && lastScrolledSeason != selectedSeasonNumber
        if (!shouldScroll) return@LaunchedEffect
        lastScrolledSeason = selectedSeasonNumber
        val firstUnwatched = episodes.indexOfFirst { !it.isWatched }
        episodesScrollState.scrollToItem(if (firstUnwatched > 0) firstUnwatched else 0)
    }
}

private data class SeasonsSummary(
    val seasonsCount: Int,
    val totalEpisodes: Int,
    val showSpecialsTag: Boolean
)

private fun computeSeasonsSummary(seasons: List<SeasonItem>): SeasonsSummary {
    val regularSeasons = seasons.filter { it.seasonNumber > 0 }
    val hasSpecials = seasons.any { it.seasonNumber == 0 }
    val seasonsCount = if (regularSeasons.isNotEmpty()) regularSeasons.size else seasons.size
    val totalEpisodes = if (regularSeasons.isNotEmpty()) {
        regularSeasons.sumOf { it.episodeCount }
    } else {
        seasons.sumOf { it.episodeCount }
    }
    return SeasonsSummary(seasonsCount, totalEpisodes, showSpecialsTag = hasSpecials && regularSeasons.isNotEmpty())
}

@Composable
private fun WebTvSeasonsHeader(
    isLoading: Boolean,
    hasSeasons: Boolean,
    summary: SeasonsSummary,
    selectedSeason: SeasonItem?,
    onAction: (Action) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AvalonText(
                text = stringResource(Res.string.details_seasons_header),
                style = AvalonTheme.typography.sectionTitle,
                color = AvalonTheme.colors.textPrimary
            )
            if (!isLoading && hasSeasons) {
                WebSeasonsMetadataBadge(summary.seasonsCount, summary.totalEpisodes, summary.showSpecialsTag)
            }
        }
        selectedSeason?.let { WebMarkSeasonButton(season = it, onAction = onAction) }
    }
}

private data class WebEpisodesShelfContent(
    val isLoading: Boolean,
    val episodes: List<EpisodeItem>,
    val seasonNumber: Int
)

private data class WebEpisodesShelfState(
    val content: WebEpisodesShelfContent,
    val scrollState: LazyListState,
    val activeTouchEpisodeId: String?,
    val onToggleTouchEpisode: (String) -> Unit,
    val onAction: (Action) -> Unit
)

@Composable
private fun WebEpisodesShelfPane(shelfState: WebEpisodesShelfState) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isTouch = LocalDeviceTarget.current.isTouch

    BoxWithConstraints(modifier = Modifier.fillMaxWidth().hoverable(interactionSource)) {
        val rawWidth = (maxWidth - EPISODE_CARD_SPACING_DP.dp * VISIBLE_GAP_COUNT) / TARGET_VISIBLE_EPISODES
        val cardWidth = rawWidth.coerceIn(MIN_EPISODE_CARD_WIDTH_DP.dp, MAX_EPISODE_CARD_WIDTH_DP.dp)

        Crossfade(
            targetState = shelfState.content.isLoading,
            animationSpec = tween(durationMillis = CROSSFADE_DURATION_MS),
            label = "WebEpisodesShelfCrossfade",
            modifier = Modifier.fillMaxWidth()
        ) { loading ->
            when {
                loading -> WebEpisodesShelfSkeleton(cardWidth = cardWidth)
                shelfState.content.episodes.isEmpty() -> WebEpisodesEmptyState()
                else -> WebEpisodesShelfRow(shelfState = shelfState, cardWidth = cardWidth, isTouch = isTouch)
            }
        }
        if (!shelfState.content.isLoading && shelfState.content.episodes.isNotEmpty()) {
            WebEpisodesShelfNavOverlays(scrollState = shelfState.scrollState, isHovered = isHovered)
        }
    }
}

@Composable
private fun WebEpisodesEmptyState() {
    Box(
        modifier = Modifier.fillMaxWidth().height(EMPTY_STATE_HEIGHT_DP.dp),
        contentAlignment = Alignment.Center
    ) {
        AvalonText(
            text = stringResource(Res.string.details_seasons_not_available),
            style = AvalonTheme.typography.metadata,
            color = AvalonTheme.colors.textSecondary
        )
    }
}

@Composable
private fun WebEpisodesShelfRow(
    shelfState: WebEpisodesShelfState,
    cardWidth: Dp,
    isTouch: Boolean
) {
    LazyRow(
        state = shelfState.scrollState,
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(EPISODE_CARD_SPACING_DP.dp)
    ) {
        items(
            items = shelfState.content.episodes,
            key = { ep -> ep.id.ifBlank { "${shelfState.content.seasonNumber}_${ep.episodeNumber}" } }
        ) { episode ->
            val episodeId = episode.id.ifBlank { "${shelfState.content.seasonNumber}_${episode.episodeNumber}" }
            val callbacks = EpisodeShelfCardCallbacks(
                onTouchSelect = { shelfState.onToggleTouchEpisode(episodeId) },
                onToggleWatch = { episode.toggleWatchedAction?.let(shelfState.onAction) },
                onRate = { rating ->
                    dispatchEpisodeRating(episode, shelfState.content.seasonNumber, rating, shelfState.onAction)
                }
            )
            WebEpisodeShelfCard(
                episode = episode,
                seasonNumber = shelfState.content.seasonNumber,
                cardWidth = cardWidth,
                isSelectedOnTouch = isTouch && shelfState.activeTouchEpisodeId == episodeId,
                callbacks = callbacks
            )
        }
    }
}

@Composable
private fun BoxScope.WebEpisodesShelfNavOverlays(
    scrollState: LazyListState,
    isHovered: Boolean
) {
    val scope = rememberCoroutineScope()
    val canScrollBackward by remember(scrollState) { derivedStateOf { scrollState.canScrollBackward } }
    val canScrollForward by remember(scrollState) { derivedStateOf { scrollState.canScrollForward } }

    if (canScrollBackward) {
        CarouselNavigationZone(isRight = false, isVisible = isHovered) {
            scope.launch {
                val target = (scrollState.firstVisibleItemIndex - SCROLL_JUMP_ITEMS).coerceAtLeast(0)
                scrollState.animateScrollToItem(target)
            }
        }
    }
    if (canScrollForward) {
        CarouselNavigationZone(isRight = true, isVisible = isHovered) {
            scope.launch {
                val total = scrollState.layoutInfo.totalItemsCount
                val target = (scrollState.firstVisibleItemIndex + SCROLL_JUMP_ITEMS).coerceAtMost(
                    (total - 1).coerceAtLeast(0)
                )
                scrollState.animateScrollToItem(target)
            }
        }
    }
}
