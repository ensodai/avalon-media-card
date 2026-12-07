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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonGradients
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.CarouselNavigationZone
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionNavigate
import org.ensodai.avalonmediacard.contract.slot.MovieCarouselItem
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.TvHorizontalFocusProvider

@Composable
fun ExplorationWidget(
    state: SlotUiState<SlotData.Exploration>,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    if (state.isLoading && state.data == null) {
        Column(modifier = modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 32.dp)
                    .width(180.dp)
                    .height(24.dp)
                    .shimmerPlaceholder(isLoading = true, shape = RoundedCornerShape(4.dp))
                    .padding(bottom = 16.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            LazyHorizontalGrid(
                rows = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(horizontal = 32.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
            ) {
                items(6) {
                    Box(
                        modifier = Modifier
                            .width(220.dp)
                            .fillMaxHeight()
                            .shimmerPlaceholder(isLoading = true, shape = RoundedCornerShape(12.dp))
                    )
                }
            }
        }
        return
    }

    val data = state.data ?: return

    Column(modifier = modifier.fillMaxWidth()) {
        AvalonText(
            text = data.title,
            color = AvalonTheme.colors.textPrimary,
            style = AvalonTheme.typography.sectionTitle,
            modifier = Modifier.padding(horizontal = 32.dp).padding(bottom = 16.dp)
        )

        val gridState = rememberLazyGridState()
        val coroutineScope = rememberCoroutineScope()
        val carouselInteractionSource = remember { MutableInteractionSource() }
        val isCarouselHovered by carouselInteractionSource.collectIsHoveredAsState()

        val canScrollBackward by remember { derivedStateOf { gridState.canScrollBackward } }
        val canScrollForward by remember { derivedStateOf { gridState.canScrollForward } }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .hoverable(carouselInteractionSource)
        ) {
            val targetVisibleItems = 5.5f
            val horizontalPadding = 64.dp // 32.dp * 2
            val spacingTotal = 16.dp * (targetVisibleItems.toInt())
            val calculatedSize = (maxWidth - horizontalPadding - spacingTotal) / targetVisibleItems
            val tileSize = calculatedSize.coerceAtLeast(110.dp)
            val gridHeight = (tileSize * 2) + 16.dp

            val deviceTarget = LocalDeviceTarget.current

            val gridContent: @Composable () -> Unit = {
                LazyHorizontalGrid(
                    state = gridState,
                    rows = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(horizontal = 32.dp, vertical = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(gridHeight)
                ) {
                    itemsIndexed(data.items, key = { index, item -> "${item.key.id}_$index" }) { _, item ->
                        ExplorationCard(
                            item = item,
                            tileSize = tileSize,
                            onAction = onAction
                        )
                    }
                }
            }

            if (deviceTarget.isTv) {
                TvHorizontalFocusProvider(pivotFraction = 0.5f) {
                    gridContent()
                }
            } else {
                gridContent()
            }

            if (canScrollBackward && !deviceTarget.isTv) {
                CarouselNavigationZone(isRight = false, isVisible = isCarouselHovered) {
                    coroutineScope.launch {
                        val visibleCols = (gridState.layoutInfo.visibleItemsInfo.size / 2).coerceAtLeast(1)
                        val step = (visibleCols - 1).coerceAtLeast(1) * 2
                        val targetIndex = (gridState.firstVisibleItemIndex - step).coerceAtLeast(0)
                        gridState.animateScrollToItem(targetIndex)
                    }
                }
            }

            if (canScrollForward && !deviceTarget.isTv) {
                CarouselNavigationZone(isRight = true, isVisible = isCarouselHovered) {
                    coroutineScope.launch {
                        val totalItems = gridState.layoutInfo.totalItemsCount
                        if (totalItems == 0) return@launch
                        val visibleCols = (gridState.layoutInfo.visibleItemsInfo.size / 2).coerceAtLeast(1)
                        val step = (visibleCols - 1).coerceAtLeast(1) * 2
                        val targetIndex = (gridState.firstVisibleItemIndex + step).coerceAtMost(totalItems - 1)
                        gridState.animateScrollToItem(targetIndex)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExplorationCard(
    item: MovieCarouselItem,
    tileSize: androidx.compose.ui.unit.Dp,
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
                onStateChange = { isActive = it },
                onClick = {
                    onAction(ActionNavigate(Screen.Details(item.key)))
                }
            )
    ) {
        ShimmerImage(
            model = item.backdropUrl ?: item.posterUrl,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            shape = shapes.media,
            modifier = Modifier.fillMaxSize()
        )

        // Внутренний волосковый контур
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = AvalonTheme.elevation.borderWidth,
                    color = colors.mediaHairline,
                    shape = shapes.media
                )
        )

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
                    .background(AvalonGradients.larsenVerticalScrim(colors.bgCanvas, maxAlpha = 0.85f))
            )
        }

        AnimatedVisibility(
            visible = isActive,
            enter = slideInVertically { it / 2 } + fadeIn(),
            exit = slideOutVertically { it / 2 } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            AvalonText(
                text = item.title,
                color = colors.textPrimary,
                style = AvalonTheme.typography.cardTitle,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
