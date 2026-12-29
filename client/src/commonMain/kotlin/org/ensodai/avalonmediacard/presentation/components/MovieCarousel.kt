package org.ensodai.avalonmediacard.presentation.components

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.model.ClickstreamContext
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.MovieCarouselItem
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.presentation.ambient.AmbientTvFocusSource
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.CarouselNavigationZone
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.SlotErrorCard
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.TvHorizontalFocusProvider
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.logFocus
import org.ensodai.avalonmediacard.presentation.telemetry.TrackCarouselImpressions

private const val DEFAULT_HORIZONTAL_PADDING_DP = 32
private const val ERROR_PADDING_H_DP = 16
private const val ERROR_PADDING_V_DP = 8
private const val CAROUSEL_VERTICAL_PADDING_DP = 24
private const val HEADER_SPACING_DP = 16
private const val CARD_SPACING_DP = 16
private const val TV_CARD_SPACING_DP = 20
private const val TARGET_VISIBLE_ITEMS = 6.25f
private const val VISIBLE_GAP_COUNT = 6
private const val MIN_CARD_WIDTH_DP = 90
private const val SKELETON_COUNT = 10
private const val NAV_OVERLAY_WIDTH_DP = 72
private const val LOAD_MORE_PREFETCH_THRESHOLD = 15

@Composable
fun MovieCarousel(
    state: SlotUiState<SlotData.Carousel>,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = DEFAULT_HORIZONTAL_PADDING_DP.dp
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

    val component = state.data ?: SlotData.Carousel(
        id = "skeleton",
        title = state.placeholderTitle,
        items = emptyList()
    )
    MovieCarouselInternal(
        component = component.copy(title = component.title.ifBlank { state.placeholderTitle }),
        isLoading = state.isInitialLoading,
        onAction = onAction,
        modifier = modifier,
        horizontalPadding = horizontalPadding
    )
}

@Composable
private fun MovieCarouselInternal(
    component: SlotData.Carousel,
    isLoading: Boolean,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = DEFAULT_HORIZONTAL_PADDING_DP.dp
) {
    val scrollState = rememberLazyListState()
    val loadMore = if (isLoading) null else component.loadMoreAction
    val triggeredActions = remember { mutableSetOf<Action>() }
    val context = component.telemetryContext ?: ClickstreamContext.CAROUSEL_DISCOVER
    val isTv = LocalDeviceTarget.current.isTv
    var focusedItem by remember { mutableStateOf<MovieCarouselItem?>(null) }
    val displayedFocusedItem = focusedItem.takeUnless { isLoading }

    AmbientTvFocusSource(
        imageUrl = focusedItem?.posterUrl ?: focusedItem?.backdropUrl,
        isFocused = focusedItem != null
    )
    CarouselLoadMoreEffect(scrollState, loadMore, triggeredActions, onAction)
    TrackCarouselImpressions(scrollState, context)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .focusRestorer()
            .focusGroup()
            .logFocus("MovieCarousel_${component.title}")
            .padding(vertical = CAROUSEL_VERTICAL_PADDING_DP.dp)
    ) {
        CarouselHeader(component.title, isLoading, Modifier.padding(horizontal = horizontalPadding))
        Spacer(modifier = Modifier.height(HEADER_SPACING_DP.dp))
        CarouselRowContainer(
            component, isLoading, context, scrollState,
            horizontalPadding, loadMore, triggeredActions, onAction,
            onFocusItemChange = { item, active ->
                focusedItem = when {
                    active -> item
                    focusedItem?.key == item.key -> null
                    else -> focusedItem
                }
            }
        )
        if (isTv) {
            TvCarouselFocusedCaption(displayedFocusedItem, Modifier.padding(horizontal = horizontalPadding))
        }
    }
}

@Composable
private fun CarouselLoadMoreEffect(
    scrollState: LazyListState,
    loadMore: Action?,
    triggeredActions: MutableSet<Action>,
    onAction: (Action) -> Unit
) {
    if (loadMore == null) return
    LaunchedEffect(scrollState, loadMore) {
        snapshotFlow { scrollState.layoutInfo }
            .collect { layoutInfo ->
                val totalItems = layoutInfo.totalItemsCount
                val lastVisibleItemIndex = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                if (totalItems > 0 && lastVisibleItemIndex >= totalItems - LOAD_MORE_PREFETCH_THRESHOLD) {
                    if (triggeredActions.add(loadMore)) {
                        onAction(loadMore)
                    }
                }
            }
    }
}

@Composable
private fun CarouselRowContainer(
    component: SlotData.Carousel,
    isLoading: Boolean,
    context: ClickstreamContext,
    scrollState: LazyListState,
    horizontalPadding: Dp,
    loadMore: Action?,
    triggeredActions: MutableSet<Action>,
    onAction: (Action) -> Unit,
    onFocusItemChange: (MovieCarouselItem, Boolean) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val canScrollForward by remember { derivedStateOf { scrollState.canScrollForward } }
    val canScrollBackward by remember { derivedStateOf { scrollState.canScrollBackward } }

    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth().hoverable(interactionSource),
        contentAlignment = Alignment.Center
    ) {
        val cardWidth = calculateCardWidth(horizontalPadding)
        CarouselLazyRowContent(
            component, isLoading, context, scrollState, horizontalPadding, cardWidth, onAction, onFocusItemChange
        )
        CarouselScrollButtons(
            canScrollBackward = canScrollBackward && !isLoading,
            canScrollForward = canScrollForward && !isLoading,
            isHovered = isHovered,
            scrollState = scrollState,
            loadMore = loadMore,
            triggeredActions = triggeredActions,
            onAction = onAction
        )
    }
}

@Composable
private fun BoxScope.CarouselScrollButtons(
    canScrollBackward: Boolean,
    canScrollForward: Boolean,
    isHovered: Boolean,
    scrollState: LazyListState,
    loadMore: Action?,
    triggeredActions: MutableSet<Action>,
    onAction: (Action) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    if (canScrollBackward) {
        CarouselNavigationZone(isRight = false, isVisible = isHovered) {
            scrollCarouselBackward(coroutineScope, scrollState, density)
        }
    }
    if (canScrollForward) {
        CarouselNavigationZone(isRight = true, isVisible = isHovered) {
            scrollCarouselForward(
                coroutineScope, scrollState, density, loadMore, triggeredActions, onAction
            )
        }
    }
}

private fun BoxWithConstraintsScope.calculateCardWidth(horizontalPadding: Dp): Dp {
    val horizontalPaddingTotal = horizontalPadding * 2
    val spacingTotal = CARD_SPACING_DP.dp * VISIBLE_GAP_COUNT
    val calculatedWidth = (maxWidth - horizontalPaddingTotal - spacingTotal) / TARGET_VISIBLE_ITEMS
    return calculatedWidth.coerceAtLeast(MIN_CARD_WIDTH_DP.dp)
}

@Composable
private fun CarouselLazyRowContent(
    component: SlotData.Carousel,
    isLoading: Boolean,
    context: ClickstreamContext,
    scrollState: LazyListState,
    horizontalPadding: Dp,
    cardWidth: Dp,
    onAction: (Action) -> Unit,
    onFocusItemChange: (MovieCarouselItem, Boolean) -> Unit
) {
    val isTv = LocalDeviceTarget.current.isTv
    val itemSpacing = if (isTv) TV_CARD_SPACING_DP.dp else CARD_SPACING_DP.dp
    val row: @Composable () -> Unit = {
        AvalonPlaceholderTransition(
            isLoading = isLoading,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(itemSpacing),
                    contentPadding = PaddingValues(horizontal = horizontalPadding),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(SKELETON_COUNT) { MovieSkeletonCard(cardWidth = cardWidth) }
                }
            }
        ) {
            LazyRow(
                state = scrollState,
                horizontalArrangement = Arrangement.spacedBy(itemSpacing),
                contentPadding = PaddingValues(horizontal = horizontalPadding),
                modifier = Modifier.fillMaxWidth()
            ) {
                renderCarouselItems(
                    component = component,
                    config = CarouselRenderConfig(false, context, cardWidth, !isTv),
                    onAction = onAction,
                    onFocusItemChange = onFocusItemChange
                )
            }
        }
    }

    if (isTv) {
        TvHorizontalFocusProvider(startPadding = horizontalPadding) { row() }
    } else {
        row()
    }
}

private data class CarouselRenderConfig(
    val isLoading: Boolean,
    val context: ClickstreamContext,
    val cardWidth: Dp,
    val showTitleOverlay: Boolean
)

private fun LazyListScope.renderCarouselItems(
    component: SlotData.Carousel,
    config: CarouselRenderConfig,
    onAction: (Action) -> Unit,
    onFocusItemChange: (MovieCarouselItem, Boolean) -> Unit
) {
    if (config.isLoading) {
        items(SKELETON_COUNT) { MovieSkeletonCard(cardWidth = config.cardWidth) }
    } else {
        itemsIndexed(
            items = component.items,
            key = { index, item ->
                "${item.key.type.name.lowercase()}:${item.key.id}_$index"
            }
        ) { index, item ->
            MovieCard(
                item = item,
                config = MovieCardConfig(
                    carouselContext = config.context,
                    positionIndex = index,
                    cardWidth = config.cardWidth,
                    showTitleOverlay = config.showTitleOverlay
                ),
                onAction = onAction,
                onFocusActiveChange = { active -> onFocusItemChange(item, active) }
            )
        }
    }
}

private fun scrollCarouselBackward(
    coroutineScope: CoroutineScope,
    scrollState: LazyListState,
    density: Density
) {
    coroutineScope.launch {
        val layoutInfo = scrollState.layoutInfo
        val rightOverlayWidthPx = with(density) { NAV_OVERLAY_WIDTH_DP.dp.toPx() }
        val visibleRightEdge = layoutInfo.viewportEndOffset - rightOverlayWidthPx
        val visibleItemsCount = layoutInfo.visibleItemsInfo.count { it.offset < visibleRightEdge }
        val itemsToScroll = (visibleItemsCount - 1).coerceAtLeast(1)
        val targetIndex = (scrollState.firstVisibleItemIndex - itemsToScroll).coerceAtLeast(0)
        scrollState.animateScrollToItem(targetIndex)
    }
}

private fun scrollCarouselForward(
    coroutineScope: CoroutineScope,
    scrollState: LazyListState,
    density: Density,
    loadMore: Action?,
    triggeredActions: MutableSet<Action>,
    onAction: (Action) -> Unit
) {
    coroutineScope.launch {
        val layoutInfo = scrollState.layoutInfo
        val totalItems = layoutInfo.totalItemsCount
        if (totalItems == 0) return@launch

        val rightOverlayWidthPx = with(density) { NAV_OVERLAY_WIDTH_DP.dp.toPx() }
        val visibleRightEdge = layoutInfo.viewportEndOffset - rightOverlayWidthPx
        val targetItem = layoutInfo.visibleItemsInfo.lastOrNull { it.offset < visibleRightEdge }
        val calculatedIndex = targetItem?.index ?: (scrollState.firstVisibleItemIndex + 1)
        val targetIndex = maxOf(scrollState.firstVisibleItemIndex + 1, calculatedIndex)
            .coerceAtMost(totalItems - 1)

        if (loadMore != null && targetIndex >= totalItems - LOAD_MORE_PREFETCH_THRESHOLD) {
            if (triggeredActions.add(loadMore)) {
                onAction(loadMore)
            }
        }
        scrollState.animateScrollToItem(targetIndex)
    }
}
