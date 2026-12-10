package org.ensodai.avalonmediacard.presentation.screens.mediaScreen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.MovieCarouselItem
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.MediaGridCard
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.initialFocus
import org.ensodai.avalonmediacard.presentation.screens.mediaScreen.viewState.MediaListViewState

private const val PREFETCH_THRESHOLD = 12
private const val SHIMMER_PLACEHOLDER_COUNT = 12
private const val GRID_MIN_CELL_DP = 140
private const val GRID_PADDING_H_DP = 24
private const val GRID_PADDING_TOP_DP = 24
private const val GRID_PADDING_BOTTOM_DP = 48
private const val GRID_SPACING_H_DP = 16
private const val GRID_SPACING_V_DP = 24
private const val TITLE_FONT_SP = 28
private const val TITLE_BOTTOM_DP = 16
private const val TITLE_START_DP = 8

@Composable
fun MediaListContent(
    title: String,
    state: MediaListViewState,
    onAction: (Action) -> Unit
) {
    val grids = state.grids.mapNotNull { it.state.data }
    val gridState = rememberLazyGridState()
    val firstItemFocusRequester = remember { FocusRequester() }
    val isLoading = state.grids.isEmpty() ||
        state.grids.any { it.state.isInitialLoading || it.state.isLoading }
    val loadMoreAction = if (isLoading) null else grids.firstNotNullOfOrNull { it.loadMoreAction }

    if (loadMoreAction != null) {
        MediaListPaginationEffect(gridState, loadMoreAction, onAction)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AvalonTheme.colors.background)
    ) {
        MediaListGrid(
            title = title,
            grids = grids,
            isLoading = isLoading,
            gridState = gridState,
            firstItemFocusRequester = firstItemFocusRequester,
            onAction = onAction
        )
    }
}

@Composable
private fun MediaListPaginationEffect(
    gridState: LazyGridState,
    loadMoreAction: Action,
    onAction: (Action) -> Unit
) {
    val triggeredActions = remember { mutableSetOf<String>() }
    LaunchedEffect(gridState, loadMoreAction) {
        snapshotFlow { gridState.layoutInfo }
            .collect { layoutInfo ->
                val totalItems = layoutInfo.totalItemsCount
                val lastVisibleIndex = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                if (totalItems > 0 && lastVisibleIndex >= totalItems - PREFETCH_THRESHOLD) {
                    val actionKey = "${loadMoreAction}_$totalItems"
                    if (triggeredActions.add(actionKey)) {
                        onAction(loadMoreAction)
                    }
                }
            }
    }
}

@Suppress("LongParameterList")
@Composable
private fun MediaListGrid(
    title: String,
    grids: List<SlotData.Grid>,
    isLoading: Boolean,
    gridState: LazyGridState,
    firstItemFocusRequester: FocusRequester,
    onAction: (Action) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = GRID_MIN_CELL_DP.dp),
        state = gridState,
        contentPadding = PaddingValues(
            start = GRID_PADDING_H_DP.dp,
            end = GRID_PADDING_H_DP.dp,
            top = GRID_PADDING_TOP_DP.dp,
            bottom = GRID_PADDING_BOTTOM_DP.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(GRID_SPACING_H_DP.dp),
        verticalArrangement = Arrangement.spacedBy(GRID_SPACING_V_DP.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            AvalonText(
                text = title,
                fontSize = TITLE_FONT_SP.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(bottom = TITLE_BOTTOM_DP.dp, start = TITLE_START_DP.dp)
            )
        }
        if (isLoading && grids.isEmpty()) {
            renderMediaListPlaceholders(firstItemFocusRequester)
        } else {
            renderMediaListGrids(grids, firstItemFocusRequester, onAction)
        }
    }
}

private fun LazyGridScope.renderMediaListPlaceholders(firstItemFocusRequester: FocusRequester) {
    items(SHIMMER_PLACEHOLDER_COUNT) { index ->
        MediaGridCard(
            item = MovieCarouselItem(
                key = MediaKey(MediaProvider.Tmdb, EntityType.MOVIE, "mock"),
                title = ""
            ),
            isLoading = true,
            onAction = {},
            modifier = Modifier.initialFocus(focusRequester = firstItemFocusRequester, enabled = index == 0)
        )
    }
}

private fun LazyGridScope.renderMediaListGrids(
    grids: List<SlotData.Grid>,
    firstItemFocusRequester: FocusRequester,
    onAction: (Action) -> Unit
) {
    grids.forEachIndexed { gridIndex, grid ->
        itemsIndexed(
            items = grid.items,
            key = { index, item -> "${item.key.type.name.lowercase()}:${item.key.id}_${grid.id}_$index" }
        ) { index, item ->
            MediaGridCard(
                item = item,
                isLoading = false,
                onAction = onAction,
                modifier = Modifier.initialFocus(
                    focusRequester = firstItemFocusRequester,
                    enabled = gridIndex == 0 && index == 0
                )
            )
        }
    }
}
