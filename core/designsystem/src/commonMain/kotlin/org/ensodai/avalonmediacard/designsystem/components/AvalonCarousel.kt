package org.ensodai.avalonmediacard.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.ChevronLeft
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Lucide
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

private const val NAV_ZONE_WIDTH_DP = 72
private const val NAV_ICON_SIZE_DP = 44
private const val NAV_ICON_INSET_DP = 14
private const val NAV_FADE_DURATION_MS = 150
private const val NAV_SCRIM_MID_ALPHA = 0.50f
private const val NAV_SCRIM_EDGE_ALPHA = 0.85f

/**
 * Navigation Zone for Carousels (Fitts's Law: 72.dp full-height gradient edge).
 */
@Composable
fun BoxScope.AvalonNavigationZone(
    isRight: Boolean,
    isVisible: Boolean = true,
    onClick: () -> Unit
) {
    if (AvalonTheme.isTv) return

    val canvasColor = AvalonTheme.colors.bgCanvas
    val gradientColors = if (isRight) {
        listOf(
            Color.Transparent,
            canvasColor.copy(alpha = NAV_SCRIM_MID_ALPHA),
            canvasColor.copy(alpha = NAV_SCRIM_EDGE_ALPHA)
        )
    } else {
        listOf(
            canvasColor.copy(alpha = NAV_SCRIM_EDGE_ALPHA),
            canvasColor.copy(alpha = NAV_SCRIM_MID_ALPHA),
            Color.Transparent
        )
    }

    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(tween(NAV_FADE_DURATION_MS)),
        exit = fadeOut(tween(NAV_FADE_DURATION_MS)),
        modifier = Modifier.matchParentSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            NavigationZoneEdgeButton(
                isRight = isRight,
                gradientColors = gradientColors,
                onClick = onClick,
                modifier = Modifier.align(if (isRight) Alignment.CenterEnd else Alignment.CenterStart)
            )
        }
    }
}

@Composable
private fun NavigationZoneEdgeButton(
    isRight: Boolean,
    gradientColors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(NAV_ZONE_WIDTH_DP.dp)
            .background(Brush.horizontalGradient(colors = gradientColors))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .pointerHoverIcon(PointerIcon.Hand),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = if (isRight) Lucide.ChevronRight else Lucide.ChevronLeft,
            contentDescription = if (isRight) "Forward" else "Back",
            tint = AvalonTheme.colors.textPrimary,
            modifier = Modifier
                .size(NAV_ICON_SIZE_DP.dp)
                .padding(
                    start = if (isRight) NAV_ICON_INSET_DP.dp else 0.dp,
                    end = if (isRight) 0.dp else NAV_ICON_INSET_DP.dp
                )
        )
    }
}

/**
 * Universal Avalon Carousel with Smart TV D-pad focus restoration and Web/Desktop Fitts zones.
 */
@Composable
fun AvalonCarousel(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    header: (@Composable () -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = AvalonTheme.spacing.space32),
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(AvalonTheme.spacing.space16),
    isLoading: Boolean = false,
    content: LazyListScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .focusRestorer()
            .focusGroup()
            .padding(vertical = AvalonTheme.spacing.space24)
    ) {
        if (header != null) {
            header()
            Spacer(modifier = Modifier.height(AvalonTheme.spacing.space16))
        }

        CarouselRowWithZones(
            state = state,
            horizontalArrangement = horizontalArrangement,
            contentPadding = contentPadding,
            isLoading = isLoading,
            content = content
        )
    }
}

@Composable
private fun CarouselRowWithZones(
    state: LazyListState,
    horizontalArrangement: Arrangement.Horizontal,
    contentPadding: PaddingValues,
    isLoading: Boolean,
    content: LazyListScope.() -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val canScrollForward by remember { derivedStateOf { state.canScrollForward } }
    val canScrollBackward by remember { derivedStateOf { state.canScrollBackward } }
    val interactionSource = remember { MutableInteractionSource() }
    val isCarouselHovered by interactionSource.collectIsHoveredAsState()

    Box(
        modifier = Modifier.fillMaxWidth().hoverable(interactionSource),
        contentAlignment = Alignment.Center
    ) {
        LazyRow(
            state = state,
            horizontalArrangement = horizontalArrangement,
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxWidth(),
            content = content
        )
        if (canScrollBackward && !isLoading) {
            AvalonNavigationZone(isRight = false, isVisible = isCarouselHovered) {
                scrollCarouselPage(coroutineScope, state, forward = false)
            }
        }
        if (canScrollForward && !isLoading) {
            AvalonNavigationZone(isRight = true, isVisible = isCarouselHovered) {
                scrollCarouselPage(coroutineScope, state, forward = true)
            }
        }
    }
}

private fun scrollCarouselPage(
    scope: CoroutineScope,
    state: LazyListState,
    forward: Boolean
) {
    scope.launch {
        val visibleCount = state.layoutInfo.visibleItemsInfo.size
        val step = (visibleCount - 1).coerceAtLeast(1)
        val total = state.layoutInfo.totalItemsCount
        val target = if (forward) {
            (state.firstVisibleItemIndex + step).coerceAtMost((total - 1).coerceAtLeast(0))
        } else {
            (state.firstVisibleItemIndex - step).coerceAtLeast(0)
        }
        state.animateScrollToItem(target)
    }
}
