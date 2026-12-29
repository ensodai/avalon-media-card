package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.tv.components

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_seasons_not_available
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.contract.slot.SeasonItem
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.AvalonPlaceholderTransition
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.SlotErrorCard
import org.jetbrains.compose.resources.stringResource

private const val EPISODE_SKELETON_COUNT = 6

@Composable
fun TvTvSeasonsSection(
    state: SlotUiState<SlotData.TvSeasons>?,
    onAction: (Action) -> Unit,
    onHeaderFocus: (() -> Unit)? = null,
    onBannerFocus: (() -> Unit)? = null,
    onEpisodesFocus: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (state == null) return
    val errorMsg = state.error
    when {
        state.hasError && errorMsg != null -> SlotErrorCard(
            message = errorMsg,
            retryAction = state.retryAction,
            onAction = onAction,
            modifier = modifier
        )
        else -> {
            val component = state.data ?: SlotData.TvSeasons(emptyList(), 1, emptyMap())
            val isLoading = state.isLoading || state.isInitialLoading
            if (component.seasons.isNotEmpty() || isLoading) {
                TvSeasonsContent(
                    component = component,
                    isLoading = isLoading,
                    onAction = onAction,
                    onHeaderFocus = onHeaderFocus,
                    onBannerFocus = onBannerFocus,
                    onEpisodesFocus = onEpisodesFocus,
                    modifier = modifier
                )
            }
        }
    }
}

private data class TvSeasonsViewData(
    val selectedSeason: SeasonItem?,
    val stats: TvSeasonsStats,
    val isEpisodesLoading: Boolean,
    val episodes: List<EpisodeItem>
)

@Stable
private class TvSeasonsStateHolder(
    val seasonButtonFocusRequester: FocusRequester,
    val bannerFocusRequester: FocusRequester,
    val episodesRowState: LazyListState
) {
    var focusedEpisodeId by mutableStateOf<String?>(null)
    var isSeasonDrawerOpen by mutableStateOf(false)
    var isEpisodeDrawerOpen by mutableStateOf(false)
    var drawerEpisodeId by mutableStateOf<String?>(null)
    var episodeMenuTarget by mutableStateOf<EpisodeItem?>(null)
}

@Composable
private fun rememberTvSeasonsStateHolder(selectedSeasonNumber: Int): TvSeasonsStateHolder {
    val seasonButtonFocusRequester = remember { FocusRequester() }
    val bannerFocusRequester = remember { FocusRequester() }
    val episodesRowState = rememberLazyListState()
    return remember(selectedSeasonNumber) {
        TvSeasonsStateHolder(seasonButtonFocusRequester, bannerFocusRequester, episodesRowState)
    }
}

@Composable
private fun TvSeasonsContent(
    component: SlotData.TvSeasons,
    isLoading: Boolean,
    onAction: (Action) -> Unit,
    onHeaderFocus: (() -> Unit)?,
    onBannerFocus: (() -> Unit)?,
    onEpisodesFocus: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val viewData = resolveTvSeasonsViewData(component, isLoading)
    val ui = rememberTvSeasonsStateHolder(component.selectedSeasonNumber)
    TvSeasonsFocusSyncEffect(
        selectedSeasonNumber = component.selectedSeasonNumber,
        isEpisodesLoading = viewData.isEpisodesLoading,
        episodes = viewData.episodes,
        focusedEpisodeId = ui.focusedEpisodeId,
        episodesRowState = ui.episodesRowState,
        onAutoFocusEpisode = { ui.focusedEpisodeId = it }
    )
    val focusedEpisode = viewData.episodes.find { it.id == ui.focusedEpisodeId } ?: viewData.episodes.firstOrNull()
    val drawerEpisode = ui.drawerEpisodeId?.let { id -> viewData.episodes.find { it.id == id } } ?: focusedEpisode

    TvSeasonsBodyColumn(
        viewData = viewData,
        isLoading = isLoading,
        focusedEpisode = focusedEpisode,
        ui = ui,
        callbacks = buildTvSeasonsCallbacks(
            ui = ui,
            focusedEpisode = focusedEpisode,
            onHeaderFocus = onHeaderFocus,
            onBannerFocus = onBannerFocus,
            onEpisodesFocus = onEpisodesFocus,
            onAction = onAction
        ),
        modifier = modifier
    )
    TvSeasonsSectionModals(
        component = component,
        ui = ui,
        drawerEpisode = drawerEpisode,
        onAction = onAction
    )
}

private fun buildTvSeasonsCallbacks(
    ui: TvSeasonsStateHolder,
    focusedEpisode: EpisodeItem?,
    onHeaderFocus: (() -> Unit)?,
    onBannerFocus: (() -> Unit)?,
    onEpisodesFocus: (() -> Unit)?,
    onAction: (Action) -> Unit
): TvSeasonsBodyCallbacks = TvSeasonsBodyCallbacks(
    onHeaderFocus = onHeaderFocus,
    onBannerFocus = onBannerFocus,
    onEpisodesFocus = onEpisodesFocus,
    onOpenSeasonDrawer = { ui.isSeasonDrawerOpen = true },
    onOpenDescriptionDrawer = {
        ui.drawerEpisodeId = focusedEpisode?.id
        focusedEpisode?.id?.let { ui.focusedEpisodeId = it }
        ui.isEpisodeDrawerOpen = true
    },
    onFocusEpisode = { ui.focusedEpisodeId = it },
    onOpenEpisodeMenu = { ui.episodeMenuTarget = it },
    onAction = onAction
)

private data class TvSeasonsBodyCallbacks(
    val onHeaderFocus: (() -> Unit)?,
    val onBannerFocus: (() -> Unit)?,
    val onEpisodesFocus: (() -> Unit)?,
    val onOpenSeasonDrawer: () -> Unit,
    val onOpenDescriptionDrawer: () -> Unit,
    val onFocusEpisode: (String) -> Unit,
    val onOpenEpisodeMenu: (EpisodeItem) -> Unit,
    val onAction: (Action) -> Unit
)

@Composable
private fun TvSeasonsFocusSyncEffect(
    selectedSeasonNumber: Int,
    isEpisodesLoading: Boolean,
    episodes: List<EpisodeItem>,
    focusedEpisodeId: String?,
    episodesRowState: LazyListState,
    onAutoFocusEpisode: (String) -> Unit
) {
    LaunchedEffect(selectedSeasonNumber, isEpisodesLoading) {
        if (!isEpisodesLoading && episodes.isNotEmpty() && focusedEpisodeId == null) {
            val firstUnwatchedIdx = episodes.indexOfFirst { !it.isWatched }
            val targetIdx = if (firstUnwatchedIdx >= 0) firstUnwatchedIdx else 0
            onAutoFocusEpisode(episodes[targetIdx].id)
            episodesRowState.animateScrollToItem(targetIdx)
        }
    }
}

@Composable
private fun TvSeasonsBodyColumn(
    viewData: TvSeasonsViewData,
    isLoading: Boolean,
    focusedEpisode: EpisodeItem?,
    ui: TvSeasonsStateHolder,
    callbacks: TvSeasonsBodyCallbacks,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth().focusGroup()) {
        TvSeasonsHeader(
            isLoading = isLoading,
            stats = viewData.stats,
            selectedSeason = viewData.selectedSeason,
            seasonButtonFocusRequester = ui.seasonButtonFocusRequester,
            callbacks = TvSeasonsHeaderCallbacks(
                onHeaderFocus = callbacks.onHeaderFocus,
                onOpenSeasonDrawer = callbacks.onOpenSeasonDrawer,
                onAction = callbacks.onAction
            )
        )
        Spacer(modifier = Modifier.height(16.dp))
        TvEpisodeInfoBanner(
            focusedEpisode = focusedEpisode,
            isEpisodesLoading = viewData.isEpisodesLoading,
            bannerFocusRequester = ui.bannerFocusRequester,
            onBannerFocus = callbacks.onBannerFocus,
            onOpenDescriptionDrawer = callbacks.onOpenDescriptionDrawer
        )
        Spacer(modifier = Modifier.height(18.dp))
        TvEpisodesCarouselRow(
            episodes = viewData.episodes,
            isEpisodesLoading = viewData.isEpisodesLoading,
            focusedEpisodeId = focusedEpisode?.id,
            episodesRowState = ui.episodesRowState,
            callbacks = TvEpisodesRowCallbacks(
                onEpisodesFocus = callbacks.onEpisodesFocus,
                onFocusEpisode = callbacks.onFocusEpisode,
                onAction = callbacks.onAction,
                onOpenEpisodeMenu = callbacks.onOpenEpisodeMenu
            )
        )
    }
}

private fun resolveTvSeasonsViewData(
    component: SlotData.TvSeasons,
    isLoading: Boolean
): TvSeasonsViewData {
    val selectedSeason = component.seasons.find { it.seasonNumber == component.selectedSeasonNumber }
        ?: component.seasons.firstOrNull()
    val activeSeasonContent = component.seasonContents[component.selectedSeasonNumber]
    val isEpisodesLoading = isLoading ||
        activeSeasonContent?.isLoading == true ||
        (activeSeasonContent == null && component.seasons.isNotEmpty())
    return TvSeasonsViewData(
        selectedSeason = selectedSeason,
        stats = buildSeasonStats(component),
        isEpisodesLoading = isEpisodesLoading,
        episodes = activeSeasonContent?.episodes.orEmpty()
    )
}

private data class TvEpisodesRowCallbacks(
    val onEpisodesFocus: (() -> Unit)?,
    val onFocusEpisode: (String) -> Unit,
    val onAction: (Action) -> Unit,
    val onOpenEpisodeMenu: (EpisodeItem) -> Unit
)

@Composable
private fun TvEpisodesCarouselRow(
    episodes: List<EpisodeItem>,
    isEpisodesLoading: Boolean,
    focusedEpisodeId: String?,
    episodesRowState: LazyListState,
    callbacks: TvEpisodesRowCallbacks
) {
    AvalonPlaceholderTransition(
        isLoading = isEpisodesLoading,
        modifier = Modifier.fillMaxWidth(),
        placeholder = {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(EPISODE_SKELETON_COUNT) { TvEpisodeCardSkeleton() }
            }
        }
    ) {
        if (episodes.isEmpty()) {
            TvEpisodesEmptyRow()
        } else {
            TvEpisodesLoadedRow(episodes, focusedEpisodeId, episodesRowState, callbacks)
        }
    }
}

@Composable
private fun TvEpisodesEmptyRow() {
    Box(
        modifier = Modifier.fillMaxWidth().height(180.dp),
        contentAlignment = Alignment.Center
    ) {
        AvalonText(
            text = stringResource(Res.string.details_seasons_not_available),
            color = AvalonTheme.colors.textSecondary,
            style = AvalonTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun TvEpisodesLoadedRow(
    episodes: List<EpisodeItem>,
    focusedEpisodeId: String?,
    episodesRowState: LazyListState,
    callbacks: TvEpisodesRowCallbacks
) {
    LazyRow(
        state = episodesRowState,
        contentPadding = PaddingValues(horizontal = 32.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { if (it.hasFocus) callbacks.onEpisodesFocus?.invoke() }
    ) {
        items(items = episodes, key = { it.id.ifBlank { "ep_${it.episodeNumber}" } }) { episode ->
            TvEpisodeCard(
                episode = episode,
                isCurrentFocused = focusedEpisodeId == episode.id,
                onFocus = { callbacks.onFocusEpisode(episode.id) },
                onPlay = { episode.playAction?.let(callbacks.onAction) }
            )
        }
    }
}

@Composable
private fun TvSeasonsSectionModals(
    component: SlotData.TvSeasons,
    ui: TvSeasonsStateHolder,
    drawerEpisode: EpisodeItem?,
    onAction: (Action) -> Unit
) {
    TvSeasonPickerDrawer(
        isOpen = ui.isSeasonDrawerOpen,
        seasons = component.seasons,
        selectedSeasonNumber = component.selectedSeasonNumber,
        callerFocusRequester = ui.seasonButtonFocusRequester,
        onDismiss = { ui.isSeasonDrawerOpen = false },
        onAction = onAction
    )
    TvEpisodeActionsDialog(
        targetEpisode = ui.episodeMenuTarget,
        onDismiss = { ui.episodeMenuTarget = null },
        onAction = onAction
    )
    TvEpisodeDetailsDrawer(
        isOpen = ui.isEpisodeDrawerOpen,
        episode = drawerEpisode,
        selectedSeasonNumber = component.selectedSeasonNumber,
        callerFocusRequester = ui.bannerFocusRequester,
        onDismiss = { ui.isEpisodeDrawerOpen = false; ui.drawerEpisodeId = null },
        onAction = onAction
    )
}

private fun buildSeasonStats(component: SlotData.TvSeasons): TvSeasonsStats {
    val regularSeasons = component.seasons.filter { it.seasonNumber > 0 }
    val hasSpecials = component.seasons.any { it.seasonNumber == 0 }
    val seasonsCount = if (regularSeasons.isNotEmpty()) regularSeasons.size else component.seasons.size
    val totalEpisodes = if (regularSeasons.isNotEmpty()) {
        regularSeasons.sumOf { it.episodeCount }
    } else {
        component.seasons.sumOf { it.episodeCount }
    }
    return TvSeasonsStats(
        hasSeasons = component.seasons.isNotEmpty(),
        seasonsCount = seasonsCount,
        totalEpisodes = totalEpisodes,
        showSpecialsSuffix = hasSpecials && regularSeasons.isNotEmpty()
    )
}
