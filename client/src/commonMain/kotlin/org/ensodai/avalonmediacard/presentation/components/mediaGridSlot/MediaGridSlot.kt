package org.ensodai.avalonmediacard.presentation.components.mediaGridSlot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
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
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.MovieCarouselItem
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.presentation.components.MediaGridCard
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.SlotErrorCard
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.initialFocus

private const val ERROR_PADDING_H_DP = 16
private const val ERROR_PADDING_V_DP = 8
private const val PREFETCH_THRESHOLD = 12
private const val DEFAULT_PLACEHOLDER_COUNT = 12
private const val GRID_MIN_CELL_DP = 140
private const val GRID_PADDING_H_DP = 24
private const val GRID_PADDING_V_DP = 16
private const val GRID_SPACING_DP = 16

@Composable
fun MediaGridSlot(
    state: SlotUiState<SlotData.Grid>,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier,
    expectedItemsCount: Int? = null,
    autoFocusFirstItem: Boolean = true
) {
    if (state.hasError && state.error != null) {
        SlotErrorCard(
            message = state.error,
            retryAction = state.retryAction,
            onAction = onAction,
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = ERROR_PADDING_H_DP.dp, vertical = ERROR_PADDING_V_DP.dp)
        )
        return
    }

    val component = state.data ?: SlotData.Grid(id = "skeleton", title = "", items = emptyList())
    MediaGridSlotInternal(
        component = component,
        isLoading = state.isInitialLoading,
        onAction = onAction,
        modifier = modifier,
        expectedItemsCount = expectedItemsCount,
        autoFocusFirstItem = autoFocusFirstItem
    )
}

@Suppress("LongParameterList")
@Composable
private fun MediaGridSlotInternal(
    component: SlotData.Grid,
    isLoading: Boolean,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier,
    expectedItemsCount: Int? = null,
    autoFocusFirstItem: Boolean = true
) {
    val gridState = rememberLazyGridState()
    val firstItemRequester = remember { FocusRequester() }
    val loadMoreAction = if (isLoading) null else component.loadMoreAction

    if (loadMoreAction != null) {
        MediaGridSlotPaginationEffect(gridState, loadMoreAction, onAction)
    }

    MediaGridSlotGrid(
        component = component,
        isLoading = isLoading,
        gridState = gridState,
        firstItemRequester = firstItemRequester,
        expectedItemsCount = expectedItemsCount,
        autoFocusFirstItem = autoFocusFirstItem,
        onAction = onAction,
        modifier = modifier
    )
}

@Suppress("LongParameterList")
@Composable
private fun MediaGridSlotGrid(
    component: SlotData.Grid,
    isLoading: Boolean,
    gridState: LazyGridState,
    firstItemRequester: FocusRequester,
    expectedItemsCount: Int?,
    autoFocusFirstItem: Boolean,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = GRID_MIN_CELL_DP.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = GRID_PADDING_H_DP.dp,
            end = GRID_PADDING_H_DP.dp,
            top = GRID_PADDING_V_DP.dp,
            bottom = GRID_PADDING_V_DP.dp
        ),
        state = gridState,
        horizontalArrangement = Arrangement.spacedBy(GRID_SPACING_DP.dp),
        verticalArrangement = Arrangement.spacedBy(GRID_SPACING_DP.dp)
    ) {
        if (isLoading && component.items.isEmpty()) {
            renderMediaGridPlaceholders(expectedItemsCount ?: DEFAULT_PLACEHOLDER_COUNT)
        } else {
            renderMediaGridItems(
                component = component,
                firstItemRequester = firstItemRequester,
                autoFocusFirstItem = autoFocusFirstItem,
                onAction = onAction
            )
        }
    }
}

private fun LazyGridScope.renderMediaGridPlaceholders(count: Int) {
    items(count) {
        MediaGridCard(
            item = MovieCarouselItem(
                key = MediaKey(MediaProvider.Tmdb, EntityType.MOVIE, "mock"),
                title = ""
            ),
            isLoading = true,
            onAction = {}
        )
    }
}

private fun LazyGridScope.renderMediaGridItems(
    component: SlotData.Grid,
    firstItemRequester: FocusRequester,
    autoFocusFirstItem: Boolean,
    onAction: (Action) -> Unit
) {
    itemsIndexed(
        items = component.items,
        key = { index, item ->
            "${item.key.type.name.lowercase()}:${item.key.id}_${component.id}_$index"
        }
    ) { index, item ->
        val focusModifier = if (index == 0 && autoFocusFirstItem) {
            Modifier.initialFocus(focusRequester = firstItemRequester, enabled = true)
        } else {
            Modifier
        }
        MediaGridCard(
            item = item,
            isLoading = false,
            index = index,
            onAction = onAction,
            modifier = focusModifier
        )
    }
}

@Composable
private fun MediaGridSlotPaginationEffect(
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
