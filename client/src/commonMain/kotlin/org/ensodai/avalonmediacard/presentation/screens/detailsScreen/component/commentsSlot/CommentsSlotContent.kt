package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.commentsSlot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.AvalonPlaceholderTransition
import org.ensodai.avalonmediacard.presentation.components.AvalonSectionHeader
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.CarouselNavigationZone

private const val MIN_ITEMS_FOR_LOAD_MORE = 5
private const val LOAD_MORE_PREFETCH_OFFSET = 3
private const val COMMENT_SKELETON_COUNT = 4
private const val DEFAULT_COMMENTS_PADDING_DP = 40
private const val COMMENT_CARD_WIDTH_DP = 300
private const val COMMENT_CARD_HEIGHT_DP = 200

@Composable
fun CommentsSlotContent(
    component: SlotData.Comments,
    isLoading: Boolean,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = DEFAULT_COMMENTS_PADDING_DP.dp
) {
    if (component.comments.isEmpty() && !isLoading) return

    val scrollState = rememberLazyListState()
    val loadMore = component.loadMoreAction
    ObserveCommentsLoadMore(scrollState = scrollState, loadMore = loadMore, onAction = onAction)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp)
    ) {
        AvalonSectionHeader(
            title = component.title,
            isLoading = isLoading,
            modifier = Modifier.padding(horizontal = horizontalPadding)
        )
        Spacer(modifier = Modifier.height(16.dp))
        CommentsCarouselSection(
            component = component,
            isLoading = isLoading,
            scrollState = scrollState,
            horizontalPadding = horizontalPadding,
            loadMore = loadMore,
            onAction = onAction
        )
    }
}

@Composable
private fun ObserveCommentsLoadMore(
    scrollState: LazyListState,
    loadMore: Action?,
    onAction: (Action) -> Unit
) {
    if (loadMore == null) return
    val triggeredActions = remember { mutableSetOf<Action>() }
    LaunchedEffect(scrollState, loadMore) {
        snapshotFlow { scrollState.layoutInfo }
            .collect { layoutInfo ->
                val totalItems = layoutInfo.totalItemsCount
                val lastVisibleItemIndex = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                val nearEnd = totalItems >= MIN_ITEMS_FOR_LOAD_MORE &&
                    lastVisibleItemIndex >= totalItems - LOAD_MORE_PREFETCH_OFFSET
                if (nearEnd && triggeredActions.add(loadMore)) {
                    onAction(loadMore)
                }
            }
    }
}

@Composable
private fun CommentsCarouselSection(
    component: SlotData.Comments,
    isLoading: Boolean,
    scrollState: LazyListState,
    horizontalPadding: Dp,
    loadMore: Action?,
    onAction: (Action) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val canScrollForward by remember { derivedStateOf { scrollState.canScrollForward } }
    val canScrollBackward by remember { derivedStateOf { scrollState.canScrollBackward } }

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        AvalonPlaceholderTransition(
            isLoading = isLoading,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { CommentsSkeletonRow(horizontalPadding = horizontalPadding) }
        ) {
            LazyRow(
                state = scrollState,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(horizontal = horizontalPadding),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(component.comments, key = { it.id }) { comment ->
                    CommentCard(comment = comment)
                }
            }
        }
        if (!isLoading) {
            CommentsCarouselNavArrows(
                canScrollBackward = canScrollBackward,
                showForwardButton = canScrollForward || loadMore != null,
                scrollState = scrollState,
                coroutineScope = coroutineScope,
                loadMore = loadMore,
                onAction = onAction
            )
        }
    }
}

@Composable
private fun CommentsSkeletonRow(horizontalPadding: Dp) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(horizontal = horizontalPadding),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(COMMENT_SKELETON_COUNT) { CommentSkeletonCard() }
    }
}

@Composable
private fun BoxScope.CommentsCarouselNavArrows(
    canScrollBackward: Boolean,
    showForwardButton: Boolean,
    scrollState: LazyListState,
    coroutineScope: CoroutineScope,
    loadMore: Action?,
    onAction: (Action) -> Unit
) {
    val rightOverlayWidthPx = with(LocalDensity.current) { 80.dp.toPx() }
    if (canScrollBackward) {
        CarouselNavigationZone(isRight = false) {
            coroutineScope.launch { scrollCommentsBackward(scrollState, rightOverlayWidthPx) }
        }
    }
    if (showForwardButton) {
        CarouselNavigationZone(isRight = true) {
            coroutineScope.launch {
                scrollCommentsForward(scrollState, rightOverlayWidthPx, loadMore, onAction)
            }
        }
    }
}

private suspend fun scrollCommentsBackward(scrollState: LazyListState, overlayWidthPx: Float) {
    val layoutInfo = scrollState.layoutInfo
    val visibleRightEdge = layoutInfo.viewportEndOffset - overlayWidthPx
    val visibleItemsCount = layoutInfo.visibleItemsInfo.count { it.offset < visibleRightEdge }
    val itemsToScroll = (visibleItemsCount - 1).coerceAtLeast(1)
    val targetIndex = (scrollState.firstVisibleItemIndex - itemsToScroll).coerceAtLeast(0)
    scrollState.animateScrollToItem(targetIndex)
}

private suspend fun scrollCommentsForward(
    scrollState: LazyListState,
    overlayWidthPx: Float,
    loadMore: Action?,
    onAction: (Action) -> Unit
) {
    val layoutInfo = scrollState.layoutInfo
    val totalItems = layoutInfo.totalItemsCount
    if (totalItems == 0) return

    val visibleRightEdge = layoutInfo.viewportEndOffset - overlayWidthPx
    val targetItem = layoutInfo.visibleItemsInfo.lastOrNull { it.offset < visibleRightEdge }
    val calculatedIndex = targetItem?.index ?: (scrollState.firstVisibleItemIndex + 1)
    val targetIndex = maxOf(scrollState.firstVisibleItemIndex + 1, calculatedIndex)
        .coerceAtMost(totalItems - 1)

    if (loadMore != null && targetIndex >= totalItems - LOAD_MORE_PREFETCH_OFFSET) {
        onAction(loadMore)
    }
    scrollState.animateScrollToItem(targetIndex)
}

@Composable
private fun CommentSkeletonCard() {
    Box(
        modifier = Modifier
            .width(COMMENT_CARD_WIDTH_DP.dp)
            .height(COMMENT_CARD_HEIGHT_DP.dp)
            .shimmerPlaceholder(true, AvalonTheme.shapes.media)
    )
}
