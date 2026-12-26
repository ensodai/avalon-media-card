package org.ensodai.avalonmediacard.presentation.screens.dashboardScreen.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionNavigate
import org.ensodai.avalonmediacard.contract.slot.MovieCarouselItem
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonGradients
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.ambient.AmbientTvFocusSource
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.components.TvCarouselFocusedCaption
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.CarouselNavigationZone
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.TvHorizontalFocusProvider

private const val SKELETON_ITEMS_COUNT = 4
private const val TARGET_VISIBLE_ITEMS = 3.5f
private const val ASPECT_RATIO_16_9 = 16f / 9f
private const val SCRIM_MAX_ALPHA = 0.85f
private const val HORIZONTAL_PADDING_DP = 32
private const val DOUBLE_HORIZONTAL_PADDING_DP = 64
private const val ITEM_SPACING_DP = 16
private const val TV_ITEM_SPACING_DP = 20
private const val MIN_CARD_WIDTH_DP = 220
private const val OVERLAY_WIDTH_DP = 72
private const val CARD_TITLE_PADDING_DP = 14

@Composable
fun BackdropsCarouselWidget(
    state: SlotUiState<SlotData.CarouselBackdrops>,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    if (state.isLoading && state.data == null) {
        BackdropsCarouselSkeleton(modifier = modifier)
        return
    }
    val data = state.data ?: return
    BackdropsCarouselContent(
        data = data,
        isLoading = state.isLoading,
        onAction = onAction,
        modifier = modifier
    )
}

@Composable
private fun BackdropsCarouselSkeleton(modifier: Modifier = Modifier) {
    val shapes = AvalonTheme.shapes
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .padding(horizontal = HORIZONTAL_PADDING_DP.dp)
                .padding(bottom = ITEM_SPACING_DP.dp)
                .width(160.dp)
                .height(24.dp)
                .shimmerPlaceholder(isLoading = true, shape = shapes.micro)
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(ITEM_SPACING_DP.dp),
            contentPadding = PaddingValues(horizontal = HORIZONTAL_PADDING_DP.dp)
        ) {
            items(SKELETON_ITEMS_COUNT) {
                Box(
                    modifier = Modifier
                        .width(280.dp)
                        .height(158.dp)
                        .shimmerPlaceholder(isLoading = true, shape = shapes.media)
                )
            }
        }
    }
}

@Composable
private fun BackdropsCarouselContent(
    data: SlotData.CarouselBackdrops,
    isLoading: Boolean,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberLazyListState()
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isTv = LocalDeviceTarget.current.isTv
    var focusedItem by remember { mutableStateOf<MovieCarouselItem?>(null) }

    AmbientTvFocusSource(
        imageUrl = focusedItem?.backdropUrl ?: focusedItem?.posterUrl,
        isFocused = focusedItem != null
    )
    Column(modifier = modifier.fillMaxWidth()) {
        AvalonText(
            text = data.title, color = AvalonTheme.colors.textPrimary, style = AvalonTheme.typography.sectionTitle,
            modifier = Modifier.padding(horizontal = HORIZONTAL_PADDING_DP.dp).padding(bottom = ITEM_SPACING_DP.dp)
        )
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().hoverable(interactionSource)) {
            val spacingTotal = ITEM_SPACING_DP.dp * TARGET_VISIBLE_ITEMS.toInt()
            val rawWidth = (maxWidth - DOUBLE_HORIZONTAL_PADDING_DP.dp - spacingTotal) / TARGET_VISIBLE_ITEMS
            val cardWidth = rawWidth.coerceAtLeast(MIN_CARD_WIDTH_DP.dp)
            BackdropsCarouselRow(
                data.items, scrollState, cardWidth, cardWidth / ASPECT_RATIO_16_9, onAction
            ) { item, active ->
                focusedItem = if (active) item else if (focusedItem?.key == item.key) null else focusedItem
            }
            BackdropsNavigationOverlays(scrollState, isLoading, isHovered)
        }
        if (isTv && !isLoading) {
            TvCarouselFocusedCaption(focusedItem, Modifier.padding(horizontal = HORIZONTAL_PADDING_DP.dp))
        }
    }
}

@Composable
private fun BackdropsCarouselRow(
    items: List<MovieCarouselItem>,
    scrollState: LazyListState,
    cardWidth: Dp,
    cardHeight: Dp,
    onAction: (Action) -> Unit,
    onFocusItemChange: (MovieCarouselItem, Boolean) -> Unit
) {
    val isTv = LocalDeviceTarget.current.isTv
    val rowContent: @Composable () -> Unit = {
        LazyRow(
            state = scrollState,
            horizontalArrangement = Arrangement.spacedBy(if (isTv) TV_ITEM_SPACING_DP.dp else ITEM_SPACING_DP.dp),
            contentPadding = PaddingValues(horizontal = HORIZONTAL_PADDING_DP.dp, vertical = 4.dp)
        ) {
            itemsIndexed(items, key = { index, item -> "${item.key.id}_$index" }) { _, item ->
                BackdropCard(
                    item = item,
                    spec = BackdropCardSpec(cardWidth, cardHeight, !isTv),
                    onFocusActiveChange = { active -> onFocusItemChange(item, active) },
                    onAction = onAction
                )
            }
        }
    }

    if (isTv) {
        TvHorizontalFocusProvider(startPadding = HORIZONTAL_PADDING_DP.dp) { rowContent() }
    } else {
        rowContent()
    }
}

@Composable
private fun BoxScope.BackdropsNavigationOverlays(
    scrollState: LazyListState,
    isLoading: Boolean,
    isHovered: Boolean
) {
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val canScrollForward by remember { derivedStateOf { scrollState.canScrollForward } }
    val canScrollBackward by remember { derivedStateOf { scrollState.canScrollBackward } }

    if (canScrollBackward && !isLoading) {
        CarouselNavigationZone(isRight = false, isVisible = isHovered) {
            coroutineScope.launch { scrollBackdropsBackward(scrollState, density) }
        }
    }
    if (canScrollForward && !isLoading) {
        CarouselNavigationZone(isRight = true, isVisible = isHovered) {
            coroutineScope.launch { scrollBackdropsForward(scrollState, density) }
        }
    }
}

private suspend fun scrollBackdropsBackward(scrollState: LazyListState, density: Density) {
    val layoutInfo = scrollState.layoutInfo
    val overlayWidthPx = with(density) { OVERLAY_WIDTH_DP.dp.toPx() }
    val visibleRightEdge = layoutInfo.viewportEndOffset - overlayWidthPx
    val visibleItemsCount = layoutInfo.visibleItemsInfo.count { it.offset < visibleRightEdge }
    val itemsToScroll = (visibleItemsCount - 1).coerceAtLeast(1)
    val targetIndex = (scrollState.firstVisibleItemIndex - itemsToScroll).coerceAtLeast(0)
    scrollState.animateScrollToItem(targetIndex)
}

private suspend fun scrollBackdropsForward(scrollState: LazyListState, density: Density) {
    val layoutInfo = scrollState.layoutInfo
    val totalItems = layoutInfo.totalItemsCount
    if (totalItems == 0) return
    val overlayWidthPx = with(density) { OVERLAY_WIDTH_DP.dp.toPx() }
    val visibleRightEdge = layoutInfo.viewportEndOffset - overlayWidthPx
    val targetItem = layoutInfo.visibleItemsInfo.lastOrNull { it.offset < visibleRightEdge }
    val calculatedIndex = targetItem?.index ?: (scrollState.firstVisibleItemIndex + 1)
    val nextIndex = scrollState.firstVisibleItemIndex + 1
    val targetIndex = maxOf(nextIndex, calculatedIndex).coerceAtMost(totalItems - 1)
    scrollState.animateScrollToItem(targetIndex)
}

private data class BackdropCardSpec(
    val cardWidth: Dp,
    val cardHeight: Dp,
    val showTitleOverlay: Boolean
)

@Composable
private fun BackdropCard(
    item: MovieCarouselItem,
    spec: BackdropCardSpec,
    onFocusActiveChange: (Boolean) -> Unit,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    var isActive by remember { mutableStateOf(false) }
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    Box(
        modifier = modifier
            .width(spec.cardWidth)
            .height(spec.cardHeight)
            .avalonInteractive(
                role = AvalonInteractiveRole.MediaWide,
                shape = shapes.media,
                onStateChange = { active ->
                    isActive = active
                    onFocusActiveChange(active)
                },
                onClick = { onAction(ActionNavigate(Screen.Details(item.key))) }
            )
    ) {
        ShimmerImage(
            model = item.backdropUrl ?: item.posterUrl,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            shape = shapes.media,
            modifier = Modifier.fillMaxSize()
        )
        val borderMod = Modifier.fillMaxSize()
            .border(AvalonTheme.elevation.borderWidth, colors.mediaHairline, shapes.media)
        Box(modifier = borderMod)
        if (spec.showTitleOverlay) {
            BackdropTitleOverlay(item.title, isActive, Modifier.align(Alignment.BottomStart))
        }
    }
}

@Composable
private fun BackdropTitleOverlay(
    title: String,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    AnimatedVisibility(
        visible = isActive,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AvalonGradients.larsenVerticalScrim(colors.bgCanvas, maxAlpha = SCRIM_MAX_ALPHA))
        )
    }
    AnimatedVisibility(
        visible = isActive,
        enter = slideInVertically { it / 2 } + fadeIn(),
        exit = slideOutVertically { it / 2 } + fadeOut(),
        modifier = modifier
            .fillMaxWidth()
            .padding(CARD_TITLE_PADDING_DP.dp)
    ) {
        AvalonText(
            text = title,
            color = colors.textPrimary,
            style = AvalonTheme.typography.cardTitle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
