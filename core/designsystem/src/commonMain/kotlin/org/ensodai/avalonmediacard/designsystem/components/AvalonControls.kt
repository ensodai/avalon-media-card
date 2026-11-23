package org.ensodai.avalonmediacard.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.ChevronLeft
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Lucide
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonSurfaceColors
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.designsystem.theme.LocalAvalonContentColor

/**
 * 1. Monolithic Capsule Segmented Control (YouTube / Linear style).
 * Outer pill shape with flush edge-to-edge segments, hairline dividers and no inner borders.
 */
@Composable
fun <T> AvalonSegmentedControl(
    items: List<T>,
    selectedItem: T,
    onItemSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isCompact: Boolean = false,
    itemLabel: @Composable (T) -> Unit = { item ->
        BasicText(
            text = item.toString(),
            style = (if (isCompact) AvalonTheme.typography.labelSmall.copy(fontSize = 11.sp) else AvalonTheme.typography.uiLabel).copy(
                color = LocalAvalonContentColor.current,
                fontWeight = if (item == selectedItem) FontWeight.SemiBold else FontWeight.Medium
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    },
    leadingIcon: (@Composable (T) -> Unit)? = null,
    trailingBadge: (@Composable (T) -> Unit)? = null
) {
    val colors = AvalonTheme.colors
    val outerShape = CircleShape
    val pillHeight = if (isCompact) 28.dp else 34.dp
    val horizontalPadding = if (isCompact) 12.dp else 16.dp

    Row(
        modifier = modifier
            .height(pillHeight)
            .clip(outerShape)
            .background(colors.bgSurface)
            .border(AvalonTheme.elevation.borderWidth, colors.borderSubtle, outerShape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEachIndexed { index, item ->
            val isSelected = item == selectedItem
            val isFirst = index == 0
            val isLast = index == items.size - 1

            if (index > 0) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(if (isCompact) 14.dp else 18.dp)
                        .background(colors.borderSubtle.copy(alpha = 0.7f))
                )
            }

            val segmentShape = remember(index, items.size) {
                when {
                    items.size <= 1 -> CircleShape
                    isFirst -> RoundedCornerShape(topStart = 999.dp, bottomStart = 999.dp, topEnd = 0.dp, bottomEnd = 0.dp)
                    isLast -> RoundedCornerShape(topStart = 0.dp, bottomStart = 0.dp, topEnd = 999.dp, bottomEnd = 999.dp)
                    else -> RectangleShape
                }
            }

            val segmentSurface = remember(isSelected, colors) {
                AvalonSurfaceColors(
                    default = if (isSelected) colors.bgElevated else Color.Transparent,
                    hover = if (isSelected) colors.bgElevatedHover else colors.bgElevated,
                    pressed = if (isSelected) colors.bgElevatedPressed else colors.bgElevatedHover
                )
            }

            val contentColor by animateColorAsState(
                targetValue = if (isSelected) colors.textPrimary else colors.textSecondary,
                animationSpec = tween(120),
                label = "SegmentContentColor"
            )

            Row(
                modifier = (if (isCompact) Modifier else Modifier.weight(1f))
                    .fillMaxHeight()
                    .clip(segmentShape)
                    .avalonInteractive(
                        role = AvalonInteractiveRole.Tab,
                        shape = segmentShape,
                        enabled = enabled,
                        semanticRole = Role.Tab,
                        surfaceColors = segmentSurface,
                        onClick = { if (enabled) onItemSelected(item) }
                    )
                    .padding(horizontal = horizontalPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                CompositionLocalProvider(LocalAvalonContentColor provides contentColor) {
                    if (leadingIcon != null) {
                        leadingIcon(item)
                        Spacer(Modifier.width(6.dp))
                    }
                    itemLabel(item)
                    if (trailingBadge != null) {
                        Spacer(Modifier.width(6.dp))
                        trailingBadge(item)
                    }
                }
            }
        }
    }
}

/**
 * 2. Scrollable Tab Row for variable-width or many items (e.g. TV seasons).
 */
@Composable
fun <T> AvalonScrollableTabRow(
    items: List<T>,
    selectedItem: T,
    onItemSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    itemLabel: @Composable (T) -> Unit = { item ->
        BasicText(
            text = item.toString(),
            style = AvalonTheme.typography.uiLabel.copy(
                color = LocalAvalonContentColor.current,
                fontWeight = if (item == selectedItem) FontWeight.SemiBold else FontWeight.Medium
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    },
    leadingIcon: (@Composable (T) -> Unit)? = null,
    trailingBadge: (@Composable (T) -> Unit)? = null
) {
    val colors = AvalonTheme.colors
    val outerShape = AvalonTheme.shapes.media // 12.dp
    val innerShape = AvalonTheme.shapes.segmentThumb // 8.dp (concentric)
    val scrollState = rememberScrollState()

    Row(
        modifier = modifier
            .clip(outerShape)
            .background(colors.bgSurface)
            .border(AvalonTheme.elevation.borderWidth, colors.borderSubtle, outerShape)
            .padding(3.dp)
            .horizontalScroll(scrollState),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEach { item ->
            val isSelected = item == selectedItem

            val segmentSurface = remember(isSelected, colors) {
                AvalonSurfaceColors(
                    default = if (isSelected) colors.bgElevated else Color.Transparent,
                    hover = if (isSelected) colors.bgElevatedHover else colors.stateLayerHover,
                    pressed = if (isSelected) colors.bgElevatedPressed else colors.bgElevatedHover
                )
            }

            val contentColor by animateColorAsState(
                targetValue = if (isSelected) colors.textPrimary else colors.textSecondary,
                animationSpec = tween(120),
                label = "ScrollableTabContentColor"
            )

            Row(
                modifier = Modifier
                    .height(34.dp)
                    .clip(innerShape)
                    .avalonInteractive(
                        role = AvalonInteractiveRole.Tab,
                        shape = innerShape,
                        enabled = enabled,
                        semanticRole = Role.Tab,
                        surfaceColors = segmentSurface,
                        onClick = { if (enabled) onItemSelected(item) }
                    )
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                CompositionLocalProvider(LocalAvalonContentColor provides contentColor) {
                    if (leadingIcon != null) {
                        leadingIcon(item)
                        Spacer(Modifier.width(6.dp))
                    }
                    itemLabel(item)
                    if (trailingBadge != null) {
                        Spacer(Modifier.width(6.dp))
                        trailingBadge(item)
                    }
                }
            }
        }
    }
}

/**
 * 3. Avalon Badge (Micro chip) for 4K, HDR, NEW, timecodes and status indicators.
 */
enum class AvalonBadgeVariant {
    Default,
    Accent,
    Success,
    Warning,
    Glass
}

@Composable
fun AvalonBadge(
    text: String,
    modifier: Modifier = Modifier,
    variant: AvalonBadgeVariant = AvalonBadgeVariant.Default,
    shape: Shape = AvalonTheme.shapes.micro, // 4.dp
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val colors = AvalonTheme.colors

    val (bg, textColor, borderColor) = when (variant) {
        AvalonBadgeVariant.Default -> Triple(
            colors.bgElevated,
            colors.textSecondary,
            colors.borderSubtle
        )
        AvalonBadgeVariant.Accent -> Triple(
            colors.accentPrimary.copy(alpha = 0.15f),
            colors.accentPrimary,
            colors.accentPrimary.copy(alpha = 0.35f)
        )
        AvalonBadgeVariant.Success -> Triple(
            colors.statusLive.copy(alpha = 0.15f),
            colors.statusLive,
            colors.statusLive.copy(alpha = 0.35f)
        )
        AvalonBadgeVariant.Warning -> Triple(
            colors.statusWarn.copy(alpha = 0.15f),
            colors.statusWarn,
            colors.statusWarn.copy(alpha = 0.35f)
        )
        AvalonBadgeVariant.Glass -> Triple(
            colors.bgCanvas.copy(alpha = 0.72f),
            colors.textPrimary,
            Color.White.copy(alpha = 0.10f)
        )
    }

    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(AvalonTheme.elevation.borderWidth, borderColor, shape)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (leadingIcon != null) {
            leadingIcon()
        }
        BasicText(
            text = text,
            style = AvalonTheme.typography.monoTech.copy(color = textColor),
            maxLines = 1
        )
    }
}

/**
 * 4. Avalon Navigation Zone for Carousels (Fitts's Law: 72.dp full-height gradient edge).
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
        listOf(Color.Transparent, canvasColor.copy(alpha = 0.50f), canvasColor.copy(alpha = 0.85f))
    } else {
        listOf(canvasColor.copy(alpha = 0.85f), canvasColor.copy(alpha = 0.50f), Color.Transparent)
    }

    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(150)),
        modifier = Modifier.matchParentSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .align(if (isRight) Alignment.CenterEnd else Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(72.dp)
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
                        .size(44.dp)
                        .padding(
                            start = if (isRight) 14.dp else 0.dp,
                            end = if (isRight) 0.dp else 14.dp
                        )
                )
            }
        }
    }
}

/**
 * 5. Universal Avalon Carousel with Smart TV D-pad focus restoration and Web/Desktop Fitts zones.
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
    val coroutineScope = rememberCoroutineScope()
    val canScrollForward by remember { derivedStateOf { state.canScrollForward } }
    val canScrollBackward by remember { derivedStateOf { state.canScrollBackward } }

    val carouselInteractionSource = remember { MutableInteractionSource() }
    val isCarouselHovered by carouselInteractionSource.collectIsHoveredAsState()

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

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .hoverable(carouselInteractionSource),
            contentAlignment = Alignment.Center
        ) {
            LazyRow(
                state = state,
                horizontalArrangement = horizontalArrangement,
                contentPadding = contentPadding,
                modifier = Modifier.fillMaxWidth(),
                content = content
            )

            // Left scroll zone
            if (canScrollBackward && !isLoading) {
                AvalonNavigationZone(isRight = false, isVisible = isCarouselHovered) {
                    coroutineScope.launch {
                        val visibleCount = state.layoutInfo.visibleItemsInfo.size
                        val step = (visibleCount - 1).coerceAtLeast(1)
                        val target = (state.firstVisibleItemIndex - step).coerceAtLeast(0)
                        state.animateScrollToItem(target)
                    }
                }
            }

            // Right scroll zone
            if (canScrollForward && !isLoading) {
                AvalonNavigationZone(isRight = true, isVisible = isCarouselHovered) {
                    coroutineScope.launch {
                        val visibleCount = state.layoutInfo.visibleItemsInfo.size
                        val total = state.layoutInfo.totalItemsCount
                        val step = (visibleCount - 1).coerceAtLeast(1)
                        val target = (state.firstVisibleItemIndex + step).coerceAtMost(total - 1)
                        state.animateScrollToItem(target)
                    }
                }
            }
        }
    }
}
