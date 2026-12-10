package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.targets.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.episodes_notifications_missed_title
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.EpisodesSection
import org.ensodai.avalonmediacard.contract.slot.MissedShowRollupItem
import org.ensodai.avalonmediacard.contract.slot.NewEpisodeCardItem
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.TvEdgeGatedFocusProvider
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component.EpisodesNotificationsEmptyState
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component.SectionGroupItem
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component.ShowGroupCardSkeleton
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component.groupEpisodesByShow
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.targets.tv.components.TvEpisodeActionsDrawer
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.targets.tv.components.TvMissedRollupCard
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.targets.tv.components.TvMovieNotificationCard
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.targets.tv.components.TvNotificationsHeader
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.targets.tv.components.TvShowShelf
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.viewState.EpisodeFilter
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.viewState.EpisodesNotificationsViewState
import org.jetbrains.compose.resources.stringResource

private const val TV_PIVOT_FRACTION = 0.35f
private const val TV_SAFE_VIEWPORT_FRACTION = 0.85f
private const val HEADER_LETTER_SPACING_SP = 1.2f
private const val MISSED_HEADER_ALPHA = 0.5f
private const val DEFAULT_SKELETON_COUNT = 3
private const val SECTION_TODAY = "today"
private const val SECTION_THIS_WEEK = "this_week"

/**
 * ТВ-лейаут экрана уведомлений: горизонтальные полки (TvShowShelf), широкие карточки фильмов,
 * D-Pad навигация, оверскан-отступы и выезжающая шторка действий (TvEpisodeActionsDrawer).
 */
@Composable
fun EpisodesNotificationsLayoutTv(
    modifier: Modifier = Modifier,
    state: EpisodesNotificationsViewState,
    onAction: (Action) -> Unit,
    onFilterSelected: (EpisodeFilter) -> Unit,
    expectedItemsCount: Int? = null,
) {
    var drawerEpisode by remember { mutableStateOf<NewEpisodeCardItem?>(null) }

    TvEdgeGatedFocusProvider(pivotFraction = TV_PIVOT_FRACTION, safeViewportFraction = TV_SAFE_VIEWPORT_FRACTION) {
        Box(modifier = modifier.fillMaxSize().background(AvalonTheme.colors.background)) {
            TvNotificationsMainColumn(
                state = state,
                expectedItemsCount = expectedItemsCount,
                onAction = onAction,
                onFilterSelected = onFilterSelected,
                onEpisodeOptions = { drawerEpisode = it }
            )
            TvEpisodeActionsDrawer(
                isOpen = drawerEpisode != null,
                episode = drawerEpisode,
                onDismiss = { drawerEpisode = null },
                onAction = onAction
            )
        }
    }
}

@Composable
private fun TvNotificationsMainColumn(
    state: EpisodesNotificationsViewState,
    expectedItemsCount: Int?,
    onAction: (Action) -> Unit,
    onFilterSelected: (EpisodeFilter) -> Unit,
    onEpisodeOptions: (NewEpisodeCardItem) -> Unit
) {
    val slotData = state.feedSlot?.state?.data
    val isLoading = state.feedSlot?.state?.isLoading == true
    val headerFocusRequester = remember { FocusRequester() }

    Column(modifier = Modifier.fillMaxSize().padding(top = 16.dp)) {
        TvNotificationsHeader(
            totalUnreadCount = slotData?.totalUnreadCount ?: 0,
            selectedFilter = state.selectedFilter,
            countAll = slotData?.totalUnreadCount ?: 0,
            countRecent = slotData?.recentUnreadCount ?: 0,
            countUnwatched = slotData?.unwatchedCount ?: 0,
            onFilterSelected = onFilterSelected,
            onMarkAllReadClicked = { slotData?.markAllReadAction?.let(onAction) },
            firstTabFocusRequester = headerFocusRequester,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        TvFeedBody(
            slotData = slotData,
            isLoading = isLoading,
            selectedFilter = state.selectedFilter,
            expectedItemsCount = expectedItemsCount,
            onAction = onAction,
            onEpisodeOptions = onEpisodeOptions,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun TvFeedBody(
    slotData: SlotData.EpisodesFeed?,
    isLoading: Boolean,
    selectedFilter: EpisodeFilter,
    expectedItemsCount: Int?,
    onAction: (Action) -> Unit,
    onEpisodeOptions: (NewEpisodeCardItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val isFeedEmpty = slotData == null || (slotData.sections.isEmpty() && slotData.rollups.isEmpty())
    val filteredSections = remember(slotData?.sections, selectedFilter) {
        slotData?.sections?.let { filterTvSections(it, selectedFilter) }.orEmpty()
    }
    when {
        isLoading && slotData == null -> TvLoadingSkeleton(expectedItemsCount, modifier)
        isFeedEmpty || (filteredSections.isEmpty() && slotData?.rollups.isNullOrEmpty()) -> {
            EpisodesNotificationsEmptyState(onAction = onAction, modifier = modifier.padding(horizontal = 16.dp))
        }
        else -> TvFeedList(
            filteredSections = filteredSections,
            rollups = slotData?.rollups.orEmpty(),
            showRollups = selectedFilter == EpisodeFilter.ALL,
            onAction = onAction,
            onEpisodeOptions = onEpisodeOptions,
            modifier = modifier
        )
    }
}

@Composable
private fun TvLoadingSkeleton(
    expectedItemsCount: Int?,
    modifier: Modifier = Modifier
) {
    val lazyListState = rememberLazyListState()
    val count = (expectedItemsCount ?: DEFAULT_SKELETON_COUNT).coerceAtLeast(1)
    LazyColumn(
        state = lazyListState,
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 36.dp)
    ) {
        items(count) {
            ShowGroupCardSkeleton()
        }
    }
}

@Composable
private fun TvFeedList(
    filteredSections: List<EpisodesSection>,
    rollups: List<MissedShowRollupItem>,
    showRollups: Boolean,
    onAction: (Action) -> Unit,
    onEpisodeOptions: (NewEpisodeCardItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val lazyListState = rememberLazyListState()
    LazyColumn(
        state = lazyListState,
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 40.dp)
    ) {
        filteredSections.forEach { section ->
            tvSectionItems(
                section = section,
                onAction = onAction,
                onEpisodeOptions = onEpisodeOptions
            )
        }
        if (rollups.isNotEmpty() && showRollups) {
            tvRollupSectionItems(rollups = rollups, onAction = onAction)
        }
        item(key = "tv_bottom_spacer") {
            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

private fun LazyListScope.tvSectionItems(
    section: EpisodesSection,
    onAction: (Action) -> Unit,
    onEpisodeOptions: (NewEpisodeCardItem) -> Unit
) {
    item(key = "header_${section.sectionId}") {
        AvalonText(
            text = section.title.uppercase(),
            style = AvalonTheme.typography.metadata,
            fontWeight = FontWeight.Bold,
            color = AvalonTheme.colors.primary,
            letterSpacing = TextUnit(HEADER_LETTER_SPACING_SP, TextUnitType.Sp),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 2.dp)
        )
    }
    val groupedItems = groupEpisodesByShow(section.episodes)
    items(items = groupedItems, key = { tvSectionItemKey(section.sectionId, it) }) { groupItem ->
        when (groupItem) {
            is SectionGroupItem.Show -> TvShowShelf(
                showTitle = groupItem.title,
                showPosterUrl = groupItem.posterUrl,
                episodes = groupItem.episodes,
                onAction = onAction,
                onEpisodeOptionsClick = onEpisodeOptions
            )
            is SectionGroupItem.Movie -> TvMovieNotificationCard(
                item = groupItem.item,
                onAction = onAction,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

private fun tvSectionItemKey(sectionId: String, item: SectionGroupItem): String = when (item) {
    is SectionGroupItem.Show -> "tv_show_${sectionId}_${item.mediaKey}"
    is SectionGroupItem.Movie -> "tv_movie_${sectionId}_${item.item.id}"
}

private fun LazyListScope.tvRollupSectionItems(
    rollups: List<MissedShowRollupItem>,
    onAction: (Action) -> Unit
) {
    item(key = "header_tv_missed_rollups") {
        AvalonText(
            text = stringResource(Res.string.episodes_notifications_missed_title).uppercase(),
            style = AvalonTheme.typography.metadata,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = MISSED_HEADER_ALPHA),
            letterSpacing = TextUnit(HEADER_LETTER_SPACING_SP, TextUnitType.Sp),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 2.dp)
        )
    }
    items(
        items = rollups,
        key = { "tv_rollup_${it.mediaKey}" }
    ) { rollup ->
        TvMissedRollupCard(
            rollup = rollup,
            onAction = onAction,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

private fun filterTvSections(
    sections: List<EpisodesSection>,
    filter: EpisodeFilter
): List<EpisodesSection> = when (filter) {
    EpisodeFilter.ALL -> sections
    EpisodeFilter.RECENT_7_DAYS -> sections.filter {
        it.sectionId == SECTION_TODAY || it.sectionId == SECTION_THIS_WEEK
    }
    EpisodeFilter.UNWATCHED -> sections.map { sec ->
        sec.copy(episodes = sec.episodes.filter { !it.isWatched })
    }.filter { it.episodes.isNotEmpty() }
}
