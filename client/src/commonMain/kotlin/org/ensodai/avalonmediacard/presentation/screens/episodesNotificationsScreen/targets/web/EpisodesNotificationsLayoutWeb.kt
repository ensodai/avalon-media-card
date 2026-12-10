package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.targets.web

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.episodes_notifications_missed_title
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.EpisodesSection
import org.ensodai.avalonmediacard.contract.slot.MissedShowRollupItem
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component.EpisodesNotificationsEmptyState
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component.EpisodesNotificationsHeader
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component.MissedShowRollupCard
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component.MovieNotificationCard
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component.SectionGroupItem
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component.ShowGroupCard
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component.ShowGroupCardSkeleton
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component.groupEpisodesByShow
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.viewState.EpisodeFilter
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.viewState.EpisodesNotificationsViewState
import org.jetbrains.compose.resources.stringResource

private const val DEFAULT_SKELETON_COUNT = 3
private const val SECTION_TODAY = "today"
private const val SECTION_THIS_WEEK = "this_week"
private const val BREAKPOINT_4_COL_DP = 1440
private const val BREAKPOINT_3_COL_DP = 1080
private const val BREAKPOINT_2_COL_DP = 720
private const val COLUMNS_4 = 4
private const val COLUMNS_3 = 3

@Composable
fun EpisodesNotificationsLayoutWeb(
    state: EpisodesNotificationsViewState,
    onAction: (Action) -> Unit,
    onFilterSelected: (EpisodeFilter) -> Unit,
    expectedItemsCount: Int? = null,
    modifier: Modifier = Modifier
) {
    val slotData = state.feedSlot?.state?.data
    val isLoading = state.feedSlot?.state?.isLoading == true

    Box(
        modifier = modifier.fillMaxSize().background(AvalonTheme.colors.bgCanvas),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier.widthIn(max = 1240.dp).fillMaxSize().padding(horizontal = 24.dp).padding(top = 20.dp)
        ) {
            EpisodesNotificationsHeader(
                totalUnreadCount = slotData?.totalUnreadCount ?: 0,
                selectedFilter = state.selectedFilter,
                countAll = slotData?.totalUnreadCount ?: 0,
                countRecent = slotData?.recentUnreadCount ?: 0,
                countUnwatched = slotData?.unwatchedCount ?: 0,
                onFilterSelected = onFilterSelected,
                onMarkAllReadClicked = { slotData?.markAllReadAction?.let(onAction) }
            )
            Spacer(modifier = Modifier.height(20.dp))
            WebFeedBody(
                slotData = slotData,
                isLoading = isLoading,
                selectedFilter = state.selectedFilter,
                expectedItemsCount = expectedItemsCount,
                onAction = onAction,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun WebFeedBody(
    slotData: SlotData.EpisodesFeed?,
    isLoading: Boolean,
    selectedFilter: EpisodeFilter,
    expectedItemsCount: Int?,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    val isFeedEmpty = slotData == null || (slotData.sections.isEmpty() && slotData.rollups.isEmpty())
    when {
        isLoading && slotData == null -> {
            WebLoadingSkeleton(expectedItemsCount = expectedItemsCount, modifier = modifier)
        }
        isFeedEmpty -> {
            EpisodesNotificationsEmptyState(onAction = onAction, modifier = modifier)
        }
        else -> {
            val filteredSections = remember(slotData.sections, selectedFilter) {
                filterWebSections(slotData.sections, selectedFilter)
            }
            if (filteredSections.isEmpty() && slotData.rollups.isEmpty()) {
                EpisodesNotificationsEmptyState(onAction = onAction, modifier = modifier)
            } else {
                WebFeedList(
                    filteredSections = filteredSections,
                    rollups = slotData.rollups,
                    showRollups = selectedFilter == EpisodeFilter.ALL,
                    onAction = onAction,
                    modifier = modifier
                )
            }
        }
    }
}

@Composable
private fun WebLoadingSkeleton(
    expectedItemsCount: Int?,
    modifier: Modifier = Modifier
) {
    val count = (expectedItemsCount ?: DEFAULT_SKELETON_COUNT).coerceAtLeast(1)
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(count) {
            ShowGroupCardSkeleton()
        }
    }
}

@Composable
private fun WebFeedList(
    filteredSections: List<EpisodesSection>,
    rollups: List<MissedShowRollupItem>,
    showRollups: Boolean,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        filteredSections.forEach { section ->
            webSectionItems(section = section, onAction = onAction)
        }
        if (rollups.isNotEmpty() && showRollups) {
            webRollupSectionItems(rollups = rollups, onAction = onAction)
        }
        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

private fun LazyListScope.webSectionItems(
    section: EpisodesSection,
    onAction: (Action) -> Unit
) {
    item(key = "header_${section.sectionId}") {
        AvalonText(
            text = section.title,
            style = AvalonTheme.typography.sectionTitle,
            color = AvalonTheme.colors.textPrimary,
            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
        )
    }
    val groupedItems = groupEpisodesByShow(section.episodes)
    items(
        items = groupedItems,
        key = { item ->
            when (item) {
                is SectionGroupItem.Show -> "show_${section.sectionId}_${item.mediaKey}"
                is SectionGroupItem.Movie -> "movie_${section.sectionId}_${item.item.id}"
            }
        }
    ) { groupItem ->
        when (groupItem) {
            is SectionGroupItem.Show -> ShowGroupCard(
                showTitle = groupItem.title,
                showPosterUrl = groupItem.posterUrl,
                episodes = groupItem.episodes,
                onAction = onAction
            )
            is SectionGroupItem.Movie -> MovieNotificationCard(
                item = groupItem.item,
                onAction = onAction
            )
        }
    }
}

private fun LazyListScope.webRollupSectionItems(
    rollups: List<MissedShowRollupItem>,
    onAction: (Action) -> Unit
) {
    item(key = "header_missed_rollups") {
        AvalonText(
            text = stringResource(Res.string.episodes_notifications_missed_title),
            style = AvalonTheme.typography.sectionTitle,
            color = AvalonTheme.colors.textPrimary,
            modifier = Modifier.padding(top = 20.dp, bottom = 4.dp)
        )
    }
    item(key = "missed_rollups_grid") {
        WebRollupsGrid(rollups = rollups, onAction = onAction)
    }
}

@Composable
private fun WebRollupsGrid(
    rollups: List<MissedShowRollupItem>,
    onAction: (Action) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val columns = calculateRollupColumns(maxWidth)
        val rows = rollups.chunked(columns)
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    rowItems.forEach { rollup ->
                        MissedShowRollupCard(
                            rollup = rollup,
                            onAction = onAction,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private fun filterWebSections(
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

private fun calculateRollupColumns(maxWidth: Dp): Int = when {
    maxWidth >= BREAKPOINT_4_COL_DP.dp -> COLUMNS_4
    maxWidth >= BREAKPOINT_3_COL_DP.dp -> COLUMNS_3
    maxWidth >= BREAKPOINT_2_COL_DP.dp -> 2
    else -> 1
}
