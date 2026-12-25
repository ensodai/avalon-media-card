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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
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

private const val GRID_ROWS = 2
private const val SKELETON_ITEMS_COUNT = 6
private const val TARGET_VISIBLE_ITEMS = 5.5f
private const val SCRIM_MAX_ALPHA = 0.85f
private const val HORIZONTAL_PADDING_DP = 32
private const val DOUBLE_HORIZONTAL_PADDING_DP = 64
private const val ITEM_SPACING_DP = 16
private const val TV_ITEM_SPACING_DP = 20
private const val MIN_TILE_SIZE_DP = 110
private const val CARD_TITLE_PADDING_DP = 12

@Composable
fun ExplorationWidget(
    state: SlotUiState<SlotData.Exploration>,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    if (state.isLoading && state.data == null) {
        ExplorationSkeleton(modifier = modifier)
        return
    }
    val data = state.data ?: return
    ExplorationContent(
        data = data,
        onAction = onAction,
        modifier = modifier
    )
}

@Composable
private fun ExplorationSkeleton(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .padding(horizontal = HORIZONTAL_PADDING_DP.dp)
                .width(180.dp)
                .height(24.dp)
                .shimmerPlaceholder(isLoading = true, shape = AvalonTheme.shapes.micro)
                .padding(bottom = ITEM_SPACING_DP.dp)
        )
        Spacer(modifier = Modifier.height(ITEM_SPACING_DP.dp))
        LazyHorizontalGrid(
            rows = GridCells.Fixed(GRID_ROWS),
            horizontalArrangement = Arrangement.spacedBy(ITEM_SPACING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(ITEM_SPACING_DP.dp),
            contentPadding = PaddingValues(horizontal = HORIZONTAL_PADDING_DP.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
        ) {
            items(SKELETON_ITEMS_COUNT) {
                Box(
                    modifier = Modifier
                        .width(220.dp)
                        .fillMaxHeight()
                        .shimmerPlaceholder(isLoading = true, shape = AvalonTheme.shapes.media)
                )
            }
        }
    }
}

@Composable
private fun ExplorationContent(
    data: SlotData.Exploration,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    val gridState = rememberLazyGridState()
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isTv = LocalDeviceTarget.current.isTv
    var focusedItem by remember { mutableStateOf<MovieCarouselItem?>(null) }

    AmbientTvFocusSource(
        imageUrl = focusedItem?.posterUrl ?: focusedItem?.backdropUrl,
        isFocused = focusedItem != null
    )
    Column(modifier = modifier.fillMaxWidth()) {
        AvalonText(
            text = data.title, color = AvalonTheme.colors.textPrimary, style = AvalonTheme.typography.sectionTitle,
            modifier = Modifier.padding(horizontal = HORIZONTAL_PADDING_DP.dp).padding(bottom = ITEM_SPACING_DP.dp)
        )
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().hoverable(interactionSource)) {
            val spacingTotal = ITEM_SPACING_DP.dp * TARGET_VISIBLE_ITEMS.toInt()
            val rawSize = (maxWidth - DOUBLE_HORIZONTAL_PADDING_DP.dp - spacingTotal) / TARGET_VISIBLE_ITEMS
            val tileSize = rawSize.coerceAtLeast(MIN_TILE_SIZE_DP.dp)
            ExplorationGridRow(
                data.items, gridState, tileSize, (tileSize * GRID_ROWS) + ITEM_SPACING_DP.dp, onAction
            ) { item, active ->
                focusedItem = if (active) item else if (focusedItem?.key == item.key) null else focusedItem
            }
            ExplorationNavigationOverlays(gridState, isHovered)
        }
        if (isTv) {
            TvCarouselFocusedCaption(focusedItem, Modifier.padding(horizontal = HORIZONTAL_PADDING_DP.dp))
        }
    }
}

@Composable
private fun ExplorationGridRow(
    items: List<MovieCarouselItem>,
    gridState: LazyGridState,
    tileSize: Dp,
    gridHeight: Dp,
    onAction: (Action) -> Unit,
    onFocusItemChange: (MovieCarouselItem, Boolean) -> Unit
) {
    val isTv = LocalDeviceTarget.current.isTv
    val gridContent: @Composable () -> Unit = {
        LazyHorizontalGrid(
            state = gridState,
            rows = GridCells.Fixed(GRID_ROWS),
            horizontalArrangement = Arrangement.spacedBy(if (isTv) TV_ITEM_SPACING_DP.dp else ITEM_SPACING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(ITEM_SPACING_DP.dp),
            contentPadding = PaddingValues(horizontal = HORIZONTAL_PADDING_DP.dp, vertical = 4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(gridHeight)
        ) {
            itemsIndexed(items, key = { index, item -> "${item.key.id}_$index" }) { _, item ->
                ExplorationCard(
                    item = item,
                    tileSize = tileSize,
                    showTitleOverlay = !isTv,
                    onFocusActiveChange = { active -> onFocusItemChange(item, active) },
                    onAction = onAction
                )
            }
        }
    }

    if (isTv) {
        TvHorizontalFocusProvider(startPadding = HORIZONTAL_PADDING_DP.dp) { gridContent() }
    } else {
        gridContent()
    }
}

@Composable
private fun BoxScope.ExplorationNavigationOverlays(
    gridState: LazyGridState,
    isHovered: Boolean
) {
    val isTv = LocalDeviceTarget.current.isTv
    if (isTv) return

    val coroutineScope = rememberCoroutineScope()
    val canScrollBackward by remember { derivedStateOf { gridState.canScrollBackward } }
    val canScrollForward by remember { derivedStateOf { gridState.canScrollForward } }

    if (canScrollBackward) {
        CarouselNavigationZone(isRight = false, isVisible = isHovered) {
            coroutineScope.launch { scrollExplorationGrid(gridState, isForward = false) }
        }
    }
    if (canScrollForward) {
        CarouselNavigationZone(isRight = true, isVisible = isHovered) {
            coroutineScope.launch { scrollExplorationGrid(gridState, isForward = true) }
        }
    }
}

private suspend fun scrollExplorationGrid(gridState: LazyGridState, isForward: Boolean) {
    val totalItems = gridState.layoutInfo.totalItemsCount
    if (totalItems == 0) return
    val visibleCols = (gridState.layoutInfo.visibleItemsInfo.size / GRID_ROWS).coerceAtLeast(1)
    val step = (visibleCols - 1).coerceAtLeast(1) * GRID_ROWS
    val targetIndex = if (isForward) {
        (gridState.firstVisibleItemIndex + step).coerceAtMost(totalItems - 1)
    } else {
        (gridState.firstVisibleItemIndex - step).coerceAtLeast(0)
    }
    gridState.animateScrollToItem(targetIndex)
}

@Composable
private fun ExplorationCard(
    item: MovieCarouselItem,
    tileSize: Dp,
    showTitleOverlay: Boolean,
    onFocusActiveChange: (Boolean) -> Unit,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    var isActive by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .size(tileSize)
            .avalonInteractive(
                role = AvalonInteractiveRole.MediaPoster,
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
        if (showTitleOverlay) {
            ExplorationTitleOverlay(item.title, isActive, Modifier.align(Alignment.BottomStart))
        }
    }
}

@Composable
private fun ExplorationTitleOverlay(
    title: String,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    AnimatedVisibility(
        visible = isActive,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
            .fillMaxSize()
            .clip(shapes.media)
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
