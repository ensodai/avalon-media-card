package org.ensodai.avalonmediacard.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonSurfaceColors
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

private const val DEFAULT_HORIZONTAL_MARGIN_PX = 12
private const val DEFAULT_VERTICAL_MARGIN_PX = 8
private const val DEFAULT_SCREEN_PADDING_PX = 16
private const val DEFAULT_MENU_WIDTH_DP = 240
private const val MENU_SHADOW_ELEVATION_DP = 16
private const val DEFAULT_DROPDOWN_GAP_DP = 6
private const val DEFAULT_SCREEN_PADDING_DP = 16

enum class AvalonPopupAnchorSide {
    RIGHT,
    LEFT,
    BOTTOM
}

/**
 * Smart anchor-based position provider that flips when screen boundary is reached.
 */
class AvalonSideAnchorPopupPositionProvider(
    private val preferredSide: AvalonPopupAnchorSide = AvalonPopupAnchorSide.RIGHT,
    private val horizontalMarginPx: Int = DEFAULT_HORIZONTAL_MARGIN_PX,
    private val verticalMarginPx: Int = DEFAULT_VERTICAL_MARGIN_PX,
    private val screenPaddingPx: Int = DEFAULT_SCREEN_PADDING_PX
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val fitsRight = anchorBounds.right + horizontalMarginPx + popupContentSize.width <=
            windowSize.width - screenPaddingPx
        val fitsLeft = anchorBounds.left - horizontalMarginPx - popupContentSize.width >= screenPaddingPx
        val useSidePlacement = preferredSide != AvalonPopupAnchorSide.BOTTOM && (fitsRight || fitsLeft)
        return if (useSidePlacement) {
            calculateSidePosition(anchorBounds, windowSize, popupContentSize, fitsRight, fitsLeft)
        } else {
            calculateVerticalFallbackPosition(anchorBounds, windowSize, popupContentSize)
        }
    }

    private fun calculateSidePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        popupContentSize: IntSize,
        fitsRight: Boolean,
        fitsLeft: Boolean
    ): IntOffset {
        val placeRight = (preferredSide == AvalonPopupAnchorSide.RIGHT && fitsRight) ||
            (preferredSide == AvalonPopupAnchorSide.LEFT && !fitsLeft)
        val x = if (placeRight) {
            anchorBounds.right + horizontalMarginPx
        } else {
            anchorBounds.left - horizontalMarginPx - popupContentSize.width
        }
        val maxY = (windowSize.height - popupContentSize.height - screenPaddingPx).coerceAtLeast(screenPaddingPx)
        return IntOffset(x, anchorBounds.top.coerceIn(screenPaddingPx, maxY))
    }

    private fun calculateVerticalFallbackPosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        popupContentSize: IntSize
    ): IntOffset {
        val rawX = if (preferredSide == AvalonPopupAnchorSide.LEFT) {
            anchorBounds.left
        } else {
            anchorBounds.right - popupContentSize.width
        }
        val maxX = (windowSize.width - popupContentSize.width - screenPaddingPx).coerceAtLeast(screenPaddingPx)
        val fitsBelow = anchorBounds.bottom + popupContentSize.height + verticalMarginPx <=
            windowSize.height - screenPaddingPx
        val y = if (fitsBelow) {
            anchorBounds.bottom + verticalMarginPx
        } else {
            (anchorBounds.top - popupContentSize.height - verticalMarginPx).coerceAtLeast(screenPaddingPx)
        }
        return IntOffset(rawX.coerceIn(screenPaddingPx, maxX), y)
    }
}

@Composable
fun rememberAvalonSideAnchorPopupPositionProvider(
    preferredSide: AvalonPopupAnchorSide = AvalonPopupAnchorSide.RIGHT,
    horizontalMargin: Dp = 12.dp,
    verticalMargin: Dp = 8.dp,
    screenPadding: Dp = 16.dp
): PopupPositionProvider {
    val density = LocalDensity.current
    return remember(preferredSide, horizontalMargin, verticalMargin, screenPadding, density) {
        AvalonSideAnchorPopupPositionProvider(
            preferredSide = preferredSide,
            horizontalMarginPx = with(density) { horizontalMargin.roundToPx() },
            verticalMarginPx = with(density) { verticalMargin.roundToPx() },
            screenPaddingPx = with(density) { screenPadding.roundToPx() }
        )
    }
}

class AvalonDropdownPositionProvider(
    private val verticalGapPx: Int,
    private val screenPaddingPx: Int
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val x = resolveHorizontalX(anchorBounds, windowSize, popupContentSize)
        val y = resolveVerticalY(anchorBounds, windowSize, popupContentSize)
        return IntOffset(x, y)
    }

    private fun resolveHorizontalX(
        anchorBounds: IntRect,
        windowSize: IntSize,
        popupContentSize: IntSize
    ): Int {
        val fitsLeftAligned = anchorBounds.left + popupContentSize.width <= windowSize.width - screenPaddingPx
        val rawX = if (fitsLeftAligned) anchorBounds.left else anchorBounds.right - popupContentSize.width
        val maxX = (windowSize.width - popupContentSize.width - screenPaddingPx).coerceAtLeast(screenPaddingPx)
        return rawX.coerceIn(screenPaddingPx, maxX)
    }

    private fun resolveVerticalY(
        anchorBounds: IntRect,
        windowSize: IntSize,
        popupContentSize: IntSize
    ): Int {
        val spaceBelow = windowSize.height - anchorBounds.bottom - screenPaddingPx
        val spaceAbove = anchorBounds.top - screenPaddingPx
        val placeBelow = spaceBelow >= popupContentSize.height + verticalGapPx || spaceBelow >= spaceAbove
        val rawY = if (placeBelow) {
            anchorBounds.bottom + verticalGapPx
        } else {
            anchorBounds.top - popupContentSize.height - verticalGapPx
        }
        val maxY = (windowSize.height - popupContentSize.height - screenPaddingPx).coerceAtLeast(screenPaddingPx)
        return rawY.coerceIn(screenPaddingPx, maxY)
    }
}

@Composable
fun rememberAvalonDropdownPositionProvider(
    verticalGap: Dp = DEFAULT_DROPDOWN_GAP_DP.dp,
    screenPadding: Dp = DEFAULT_SCREEN_PADDING_DP.dp
): PopupPositionProvider {
    val density = LocalDensity.current
    return remember(verticalGap, screenPadding, density) {
        AvalonDropdownPositionProvider(
            verticalGapPx = with(density) { verticalGap.roundToPx() },
            screenPaddingPx = with(density) { screenPadding.roundToPx() }
        )
    }
}

/**
 * Canonical Dropdown Menu container for «Obsidian Cinema».
 */
@Composable
fun AvalonDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    popupPositionProvider: PopupPositionProvider? = null,
    width: Dp = DEFAULT_MENU_WIDTH_DP.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    if (!expanded) return

    val effectiveProvider = popupPositionProvider ?: rememberAvalonDropdownPositionProvider()
    val popupContent = @Composable {
        DropdownMenuSurface(modifier = modifier, width = width, content = content)
    }

    Popup(
        popupPositionProvider = effectiveProvider,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true),
        content = popupContent
    )
}

@Composable
private fun DropdownMenuSurface(
    modifier: Modifier,
    width: Dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    Column(
        modifier = modifier
            .width(width)
            .shadow(
                elevation = MENU_SHADOW_ELEVATION_DP.dp,
                shape = shapes.control,
                ambientColor = Color.Black,
                spotColor = Color.Black
            )
            .clip(shapes.control)
            .background(colors.bgOverlay)
            .border(1.dp, colors.borderOverlay, shapes.control)
            .drawWithContent {
                drawContent()
                drawLine(
                    color = colors.borderOverlayHighlight,
                    start = Offset(10.dp.toPx(), 1.dp.toPx()),
                    end = Offset(size.width - 10.dp.toPx(), 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .padding(6.dp)
    ) {
        content()
    }
}

/**
 * Canonical Dropdown Menu Item.
 */
@Composable
fun AvalonDropdownMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    trailingText: String? = null,
    enabled: Boolean = true,
    textColor: Color? = null,
    iconColor: Color? = null
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val surfaceColors = AvalonSurfaceColors(
        default = Color.Transparent,
        hover = colors.bgElevatedHover,
        pressed = colors.bgElevatedPressed
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .avalonInteractive(
                role = AvalonInteractiveRole.Control,
                shape = shapes.micro,
                enabled = enabled,
                showFocusRing = AvalonTheme.isTv,
                semanticRole = Role.DropdownList,
                surfaceColors = surfaceColors,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DropdownMenuItemContent(text, icon, trailingText, enabled, textColor, iconColor)
    }
}

@Composable
private fun RowScope.DropdownMenuItemContent(
    text: String,
    icon: ImageVector?,
    trailingText: String?,
    enabled: Boolean,
    textColor: Color?,
    iconColor: Color?
) {
    val colors = AvalonTheme.colors
    val resolvedTextColor = textColor ?: if (enabled) colors.textPrimary else colors.textMuted
    val resolvedIconColor = iconColor ?: if (enabled) colors.textPrimary else colors.textMuted

    if (icon != null) {
        AvalonIcon(
            imageVector = icon,
            contentDescription = null,
            tint = resolvedIconColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
    }

    AvalonText(
        text = text,
        style = AvalonTheme.typography.uiLabel,
        color = resolvedTextColor,
        modifier = Modifier.weight(1f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )

    if (trailingText != null) {
        Spacer(modifier = Modifier.width(8.dp))
        AvalonText(
            text = trailingText,
            style = AvalonTheme.typography.microCaption,
            color = colors.textMuted
        )
    }
}
