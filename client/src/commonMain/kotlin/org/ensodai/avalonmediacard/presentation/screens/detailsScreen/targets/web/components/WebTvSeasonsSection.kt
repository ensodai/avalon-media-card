package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.web.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.common_next
import avalonmediacard.client.generated.resources.common_previous
import avalonmediacard.client.generated.resources.details_seasons_header
import avalonmediacard.client.generated.resources.details_seasons_not_available
import com.composables.icons.lucide.ChevronLeft
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Lucide
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.contract.slot.SeasonItem
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonIconButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.SlotErrorCard
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val EPISODES_PAGE_SIZE = 6
private const val GRID_COLUMNS = 3
private const val THUMB_ASPECT_HEIGHT_RATIO = 9f / 16f
private const val CROSSFADE_DURATION_MS = 200

@Composable
fun WebTvSeasonsSection(
    state: SlotUiState<SlotData.TvSeasons>?,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    if (state == null) return
    when {
        state.hasError && state.error != null -> {
            SlotErrorCard(
                message = state.error,
                retryAction = state.retryAction,
                onAction = onAction,
                modifier = modifier
            )
        }
        else -> {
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
    val expectedCount = selectedSeason?.episodeCount ?: episodes.size
    val totalPages = ((if (episodes.isNotEmpty()) episodes.size else expectedCount).let { c ->
        if (c > 0) (c + EPISODES_PAGE_SIZE - 1) / EPISODES_PAGE_SIZE else 1
    })
    val pagerState = rememberPagerState(initialPage = 0) { totalPages }
    val seasonsScrollState = rememberLazyListState()
    var activeTouchEpisodeId by remember { mutableStateOf<String?>(null) }

    SeasonsSectionScrollEffects(
        component, episodes, totalPages, isEpisodesLoading, pagerState, seasonsScrollState,
        onClearTouchSelection = { activeTouchEpisodeId = null }
    )
    val summary = remember(component.seasons) { computeSeasonsSummary(component.seasons) }
    Column(modifier = modifier.fillMaxWidth().padding(vertical = 16.dp)) {
        WebTvSeasonsHeader(
            isLoading, component.seasons.isNotEmpty(), summary, selectedSeason, totalPages,
            episodes.size, isEpisodesLoading, pagerState, onAction
        )
        Spacer(modifier = Modifier.height(20.dp))
        WebTvSeasonsTwoColumnBody(
            component, isLoading, isEpisodesLoading, !activeContent?.episodes.isNullOrEmpty(), episodes,
            seasonsScrollState, pagerState, LocalDeviceTarget.current.isTouch, activeTouchEpisodeId,
            onToggleTouchEpisode = { epId -> activeTouchEpisodeId = if (activeTouchEpisodeId == epId) null else epId },
            onAction = onAction
        )
    }
}

@Composable
private fun SeasonsSectionScrollEffects(
    component: SlotData.TvSeasons,
    episodes: List<EpisodeItem>,
    totalPages: Int,
    isEpisodesLoading: Boolean,
    pagerState: PagerState,
    seasonsScrollState: LazyListState,
    onClearTouchSelection: () -> Unit
) {
    LaunchedEffect(component.selectedSeasonNumber) { if (pagerState.currentPage != 0) pagerState.scrollToPage(0) }
    LaunchedEffect(component.selectedSeasonNumber, pagerState.currentPage) { onClearTouchSelection() }

    val selectedSeasonIndex = remember(component.selectedSeasonNumber, component.seasons) {
        component.seasons.indexOfFirst { it.seasonNumber == component.selectedSeasonNumber }
    }
    LaunchedEffect(selectedSeasonIndex) {
        if (selectedSeasonIndex >= 0) {
            val visible = seasonsScrollState.layoutInfo.visibleItemsInfo.map { it.index }
            if (visible.isNotEmpty() && selectedSeasonIndex !in visible) {
                seasonsScrollState.animateScrollToItem(selectedSeasonIndex)
            }
        }
    }

    var lastScrolledSeasonNumber by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(component.selectedSeasonNumber, isEpisodesLoading) {
        if (!isEpisodesLoading && episodes.isNotEmpty() && lastScrolledSeasonNumber != component.selectedSeasonNumber) {
            lastScrolledSeasonNumber = component.selectedSeasonNumber
            val firstUnwatchedIdx = episodes.indexOfFirst { !it.isWatched }
            val targetPage = if (firstUnwatchedIdx > 0) {
                (firstUnwatchedIdx / EPISODES_PAGE_SIZE).coerceIn(0, totalPages - 1)
            } else 0
            if (pagerState.currentPage != targetPage) pagerState.scrollToPage(targetPage)
        }
    }
}

@Composable
private fun WebTvSeasonsTwoColumnBody(
    component: SlotData.TvSeasons,
    isLoading: Boolean,
    isEpisodesLoading: Boolean,
    hasActiveEpisodes: Boolean,
    episodes: List<EpisodeItem>,
    seasonsScrollState: LazyListState,
    pagerState: PagerState,
    isTouch: Boolean,
    activeTouchEpisodeId: String?,
    onToggleTouchEpisode: (String) -> Unit,
    onAction: (Action) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val cardWidth = ((maxWidth - 337.dp) / GRID_COLUMNS).coerceAtLeast(160.dp)
        val exactGridHeight = ((cardWidth * THUMB_ASPECT_HEIGHT_RATIO + 120.dp) * 2 + 28.dp).coerceAtLeast(460.dp)

        Row(
            modifier = Modifier.fillMaxWidth().height(exactGridHeight),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.Top
        ) {
            WebSeasonSidebarColumn(
                seasons = component.seasons,
                selectedSeasonNumber = component.selectedSeasonNumber,
                hasActiveEpisodes = hasActiveEpisodes,
                isLoading = isLoading,
                scrollState = seasonsScrollState,
                onAction = onAction,
                modifier = Modifier.width(240.dp)
            )
            Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(AvalonTheme.colors.borderSubtle))
            WebEpisodesPagerPane(
                isEpisodesLoading = isEpisodesLoading,
                episodes = episodes,
                selectedSeasonNumber = component.selectedSeasonNumber,
                pagerState = pagerState,
                isTouch = isTouch,
                activeTouchEpisodeId = activeTouchEpisodeId,
                onToggleTouchEpisode = onToggleTouchEpisode,
                onAction = onAction,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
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
    totalPages: Int,
    episodesCount: Int,
    isEpisodesLoading: Boolean,
    pagerState: PagerState,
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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            selectedSeason?.let { WebMarkSeasonButton(season = it, onAction = onAction) }
            if (totalPages > 1 || episodesCount > EPISODES_PAGE_SIZE) {
                WebEpisodesPaginationControls(totalPages, isEpisodesLoading, pagerState)
            }
        }
    }
}

@Composable
private fun WebEpisodesPaginationControls(
    totalPages: Int,
    isEpisodesLoading: Boolean,
    pagerState: PagerState
) {
    val coroutineScope = rememberCoroutineScope()
    if (totalPages > 1) {
        PageIndicatorDots(totalPages = totalPages, currentPage = pagerState.currentPage)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val canGoPrev = !isEpisodesLoading && pagerState.currentPage > 0
        PagerArrowButton(Lucide.ChevronLeft, Res.string.common_previous, canGoPrev) {
            coroutineScope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
        }
        val canGoNext = !isEpisodesLoading && pagerState.currentPage < totalPages - 1
        PagerArrowButton(Lucide.ChevronRight, Res.string.common_next, canGoNext) {
            coroutineScope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
        }
    }
}

@Composable
private fun PageIndicatorDots(totalPages: Int, currentPage: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(horizontal = 4.dp)
    ) {
        repeat(totalPages) { pageIndex ->
            val isCurrent = pageIndex == currentPage
            Box(
                modifier = Modifier
                    .height(3.dp)
                    .width(if (isCurrent) 16.dp else 6.dp)
                    .clip(CircleShape)
                    .background(if (isCurrent) AvalonTheme.colors.accentPrimary else AvalonTheme.colors.chartTrack)
            )
        }
    }
}

@Composable
private fun PagerArrowButton(
    icon: ImageVector,
    descriptionRes: StringResource,
    enabled: Boolean,
    onClick: () -> Unit
) {
    AvalonIconButton(
        icon = { AvalonIcon(icon, stringResource(descriptionRes), modifier = Modifier.size(16.dp)) },
        onClick = { if (enabled) onClick() },
        variant = AvalonButtonVariant.Secondary,
        size = AvalonButtonSize.Compact,
        enabled = enabled
    )
}

@Composable
private fun WebEpisodesPagerPane(
    isEpisodesLoading: Boolean,
    episodes: List<EpisodeItem>,
    selectedSeasonNumber: Int,
    pagerState: PagerState,
    isTouch: Boolean,
    activeTouchEpisodeId: String?,
    onToggleTouchEpisode: (String) -> Unit,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.TopStart) {
        Crossfade(
            targetState = isEpisodesLoading,
            animationSpec = tween(durationMillis = CROSSFADE_DURATION_MS),
            label = "WebEpisodesCrossfade",
            modifier = Modifier.fillMaxSize()
        ) { loading ->
            when {
                loading -> WebEpisodesGridSkeleton(modifier = Modifier.fillMaxWidth())
                episodes.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    AvalonText(
                        text = stringResource(Res.string.details_seasons_not_available),
                        color = AvalonTheme.colors.textSecondary,
                        fontSize = 14.sp
                    )
                }
                else -> EpisodesGridPager(
                    episodes = episodes,
                    selectedSeasonNumber = selectedSeasonNumber,
                    pagerState = pagerState,
                    isTouch = isTouch,
                    activeTouchEpisodeId = activeTouchEpisodeId,
                    onToggleTouchEpisode = onToggleTouchEpisode,
                    onAction = onAction
                )
            }
        }
    }
}

@Composable
private fun EpisodesGridPager(
    episodes: List<EpisodeItem>,
    selectedSeasonNumber: Int,
    pagerState: PagerState,
    isTouch: Boolean,
    activeTouchEpisodeId: String?,
    onToggleTouchEpisode: (String) -> Unit,
    onAction: (Action) -> Unit
) {
    HorizontalPager(
        state = pagerState,
        beyondViewportPageCount = 1,
        pageSpacing = 16.dp,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.Top
    ) { page ->
        val start = page * EPISODES_PAGE_SIZE
        val end = (start + EPISODES_PAGE_SIZE).coerceAtMost(episodes.size)
        val pageEpisodes = if (start < episodes.size) episodes.subList(start, end) else emptyList()

        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            WebEpisodeGridRow(
                episodes = pageEpisodes.take(GRID_COLUMNS),
                seasonNumber = selectedSeasonNumber,
                isTouch = isTouch,
                activeTouchEpisodeId = activeTouchEpisodeId,
                onToggleTouchEpisode = onToggleTouchEpisode,
                onAction = onAction
            )
            if (pageEpisodes.size > GRID_COLUMNS) {
                WebEpisodeGridRow(
                    episodes = pageEpisodes.drop(GRID_COLUMNS).take(GRID_COLUMNS),
                    seasonNumber = selectedSeasonNumber,
                    isTouch = isTouch,
                    activeTouchEpisodeId = activeTouchEpisodeId,
                    onToggleTouchEpisode = onToggleTouchEpisode,
                    onAction = onAction
                )
            }
        }
    }
}
