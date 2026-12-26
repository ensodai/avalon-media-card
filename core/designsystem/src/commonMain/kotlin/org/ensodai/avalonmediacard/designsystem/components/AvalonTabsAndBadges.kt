package org.ensodai.avalonmediacard.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonSurfaceColors
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.designsystem.theme.LocalAvalonContentColor

private const val PILL_CORNER_DP = 999
private const val SEGMENT_COLOR_ANIM_MS = 120
private const val COMPACT_LABEL_SP = 11
private const val COMPACT_HEIGHT_DP = 28
private const val STANDARD_HEIGHT_DP = 34
private const val COMPACT_DIVIDER_DP = 14
private const val STANDARD_DIVIDER_DP = 18
private const val DIVIDER_ALPHA = 0.7f
private const val BADGE_TINT_ALPHA = 0.15f
private const val BADGE_BORDER_ALPHA = 0.35f
private const val GLASS_BG_ALPHA = 0.72f
private const val GLASS_BORDER_ALPHA = 0.10f

/**
 * Monolithic Capsule Segmented Control (YouTube / Linear style).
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
        DefaultTabLabel(text = item?.toString().orEmpty(), isSelected = item == selectedItem, isCompact = isCompact)
    },
    leadingIcon: (@Composable (T) -> Unit)? = null,
    trailingBadge: (@Composable (T) -> Unit)? = null
) {
    val colors = AvalonTheme.colors
    val pillHeight = if (isCompact) COMPACT_HEIGHT_DP.dp else STANDARD_HEIGHT_DP.dp
    val horizontalPad = if (isCompact) 12.dp else 16.dp
    val dividerHeight = if (isCompact) COMPACT_DIVIDER_DP.dp else STANDARD_DIVIDER_DP.dp

    val layout = SegmentedLayoutConfig(
        totalCount = items.size,
        enabled = enabled,
        isCompact = isCompact,
        horizontalPad = horizontalPad,
        dividerHeight = dividerHeight
    )
    val slots = SegmentedSlotRenderers(leadingIcon, itemLabel, trailingBadge)

    Row(
        modifier = modifier
            .height(pillHeight)
            .clip(CircleShape)
            .background(colors.bgSurface)
            .border(AvalonTheme.elevation.borderWidth, colors.borderSubtle, CircleShape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEachIndexed { index, item ->
            SegmentedItemSlot(
                index = index,
                item = item,
                isSelected = item == selectedItem,
                layout = layout,
                slots = slots,
                onSelect = { onItemSelected(item) }
            )
        }
    }
}

private data class SegmentedLayoutConfig(
    val totalCount: Int,
    val enabled: Boolean,
    val isCompact: Boolean,
    val horizontalPad: androidx.compose.ui.unit.Dp,
    val dividerHeight: androidx.compose.ui.unit.Dp
)

private data class SegmentedSlotRenderers<T>(
    val leadingIcon: (@Composable (T) -> Unit)?,
    val itemLabel: @Composable (T) -> Unit,
    val trailingBadge: (@Composable (T) -> Unit)?
)

@Composable
private fun <T> androidx.compose.foundation.layout.RowScope.SegmentedItemSlot(
    index: Int,
    item: T,
    isSelected: Boolean,
    layout: SegmentedLayoutConfig,
    slots: SegmentedSlotRenderers<T>,
    onSelect: () -> Unit
) {
    if (index > 0) SegmentDivider(layout.dividerHeight)
    val shape = remember(index, layout.totalCount) { resolveSegmentShape(index, layout.totalCount) }
    val itemModifier = if (layout.isCompact) Modifier.fillMaxHeight() else Modifier.weight(1f).fillMaxHeight()
    AvalonTabItem(
        item = item,
        isSelected = isSelected,
        enabled = layout.enabled,
        shape = shape,
        restingHover = AvalonTheme.colors.bgElevated,
        contentPadding = PaddingValues(horizontal = layout.horizontalPad),
        modifier = itemModifier,
        onSelect = onSelect,
        leadingIcon = slots.leadingIcon,
        itemLabel = slots.itemLabel,
        trailingBadge = slots.trailingBadge
    )
}

@Composable
private fun SegmentDivider(dividerHeight: androidx.compose.ui.unit.Dp) {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(dividerHeight)
            .background(AvalonTheme.colors.borderSubtle.copy(alpha = DIVIDER_ALPHA))
    )
}

/**
 * Scrollable Tab Row for variable-width or many items (e.g. TV seasons).
 */
@Composable
fun <T> AvalonScrollableTabRow(
    items: List<T>,
    selectedItem: T,
    onItemSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    itemLabel: @Composable (T) -> Unit = { item ->
        DefaultTabLabel(text = item?.toString().orEmpty(), isSelected = item == selectedItem, isCompact = false)
    },
    leadingIcon: (@Composable (T) -> Unit)? = null,
    trailingBadge: (@Composable (T) -> Unit)? = null
) {
    val colors = AvalonTheme.colors
    val outerShape = AvalonTheme.shapes.media
    val innerShape = AvalonTheme.shapes.segmentThumb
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
            AvalonTabItem(
                item = item,
                isSelected = item == selectedItem,
                enabled = enabled,
                shape = innerShape,
                restingHover = colors.stateLayerHover,
                contentPadding = PaddingValues(horizontal = 14.dp),
                modifier = Modifier.height(STANDARD_HEIGHT_DP.dp),
                onSelect = { onItemSelected(item) },
                leadingIcon = leadingIcon,
                itemLabel = itemLabel,
                trailingBadge = trailingBadge
            )
        }
    }
}

@Composable
private fun <T> AvalonTabItem(
    item: T,
    isSelected: Boolean,
    enabled: Boolean,
    shape: Shape,
    restingHover: Color,
    contentPadding: PaddingValues,
    modifier: Modifier,
    onSelect: () -> Unit,
    leadingIcon: (@Composable (T) -> Unit)?,
    itemLabel: @Composable (T) -> Unit,
    trailingBadge: (@Composable (T) -> Unit)?
) {
    val colors = AvalonTheme.colors
    val surface = remember(isSelected, colors, restingHover) {
        resolveTabSurfaceColors(isSelected, colors, restingHover)
    }
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) colors.textPrimary else colors.textSecondary,
        animationSpec = tween(SEGMENT_COLOR_ANIM_MS),
        label = "TabContentColor"
    )

    Row(
        modifier = modifier
            .clip(shape)
            .avalonInteractive(
                role = AvalonInteractiveRole.Tab,
                shape = shape,
                enabled = enabled,
                semanticRole = Role.Tab,
                surfaceColors = surface,
                onClick = { if (enabled) onSelect() }
            )
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        TabItemContent(item, contentColor, leadingIcon, itemLabel, trailingBadge)
    }
}

private fun resolveTabSurfaceColors(
    isSelected: Boolean,
    colors: org.ensodai.avalonmediacard.designsystem.theme.AvalonColors,
    restingHover: Color
): AvalonSurfaceColors = AvalonSurfaceColors(
    default = if (isSelected) colors.bgElevated else Color.Transparent,
    hover = if (isSelected) colors.bgElevatedHover else restingHover,
    pressed = if (isSelected) colors.bgElevatedPressed else colors.bgElevatedHover
)

@Composable
private fun <T> TabItemContent(
    item: T,
    contentColor: Color,
    leadingIcon: (@Composable (T) -> Unit)?,
    itemLabel: @Composable (T) -> Unit,
    trailingBadge: (@Composable (T) -> Unit)?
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

@Composable
private fun DefaultTabLabel(text: String, isSelected: Boolean, isCompact: Boolean) {
    val baseStyle = if (isCompact) {
        AvalonTheme.typography.labelSmall.copy(fontSize = COMPACT_LABEL_SP.sp)
    } else {
        AvalonTheme.typography.uiLabel
    }
    BasicText(
        text = text,
        style = baseStyle.copy(
            color = LocalAvalonContentColor.current,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

private fun resolveSegmentShape(index: Int, totalCount: Int): Shape = when {
    totalCount <= 1 -> CircleShape
    index == 0 -> RoundedCornerShape(
        topStart = PILL_CORNER_DP.dp,
        bottomStart = PILL_CORNER_DP.dp,
        topEnd = 0.dp,
        bottomEnd = 0.dp
    )
    index == totalCount - 1 -> RoundedCornerShape(
        topStart = 0.dp,
        bottomStart = 0.dp,
        topEnd = PILL_CORNER_DP.dp,
        bottomEnd = PILL_CORNER_DP.dp
    )
    else -> RectangleShape
}

enum class AvalonBadgeVariant {
    Default,
    Accent,
    Success,
    Warning,
    Glass
}

private data class BadgePalette(val bg: Color, val text: Color, val border: Color)

/**
 * Avalon Badge (Micro chip) for 4K, HDR, NEW, timecodes and status indicators.
 */
@Composable
fun AvalonBadge(
    text: String,
    modifier: Modifier = Modifier,
    variant: AvalonBadgeVariant = AvalonBadgeVariant.Default,
    shape: Shape = AvalonTheme.shapes.micro,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val palette = resolveBadgePalette(variant)
    Row(
        modifier = modifier
            .clip(shape)
            .background(palette.bg)
            .border(AvalonTheme.elevation.borderWidth, palette.border, shape)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (leadingIcon != null) {
            leadingIcon()
        }
        BasicText(
            text = text,
            style = AvalonTheme.typography.monoTech.copy(color = palette.text),
            maxLines = 1
        )
    }
}

@Composable
private fun resolveBadgePalette(variant: AvalonBadgeVariant): BadgePalette {
    val colors = AvalonTheme.colors
    return when (variant) {
        AvalonBadgeVariant.Default -> BadgePalette(colors.bgElevated, colors.textSecondary, colors.borderSubtle)
        AvalonBadgeVariant.Accent -> BadgePalette(
            colors.accentPrimary.copy(alpha = BADGE_TINT_ALPHA),
            colors.accentPrimary,
            colors.accentPrimary.copy(alpha = BADGE_BORDER_ALPHA)
        )
        AvalonBadgeVariant.Success -> BadgePalette(
            colors.statusLive.copy(alpha = BADGE_TINT_ALPHA),
            colors.statusLive,
            colors.statusLive.copy(alpha = BADGE_BORDER_ALPHA)
        )
        AvalonBadgeVariant.Warning -> BadgePalette(
            colors.statusWarn.copy(alpha = BADGE_TINT_ALPHA),
            colors.statusWarn,
            colors.statusWarn.copy(alpha = BADGE_BORDER_ALPHA)
        )
        AvalonBadgeVariant.Glass -> BadgePalette(
            colors.bgCanvas.copy(alpha = GLASS_BG_ALPHA),
            colors.textPrimary,
            Color.White.copy(alpha = GLASS_BORDER_ALPHA)
        )
    }
}
