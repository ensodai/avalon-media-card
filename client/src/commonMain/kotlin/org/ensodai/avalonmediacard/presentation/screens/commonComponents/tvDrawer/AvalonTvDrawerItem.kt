package org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect

private const val SELECTED_BG_ALPHA = 0.22f
private const val OUTER_PADDING_DP = 4
private const val HOVER_SCALE = 1.02f
private const val ACTIVE_BORDER_DP = 1.5f
private const val INNER_PADDING_H_DP = 16
private const val INNER_PADDING_V_DP = 14
private const val ICON_SIZE_DP = 24
private const val ICON_SPACING_DP = 14
private const val CHECK_ICON_SIZE_DP = 20

/**
 * Типовая плашка (кнопка) списка внутри ТВ-шторки.
 */
@Composable
fun AvalonTvDrawerItem(
    title: String,
    subtitle: String? = null,
    isSelected: Boolean = false,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val backgroundColor by animateColorAsState(
        targetValue = when {
            isSelected -> colors.accentPrimary.copy(alpha = SELECTED_BG_ALPHA)
            isFocused -> colors.bgElevated
            else -> colors.bgSurface
        }
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = OUTER_PADDING_DP.dp, horizontal = OUTER_PADDING_DP.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .tvAndWebHoverEffect(
                scaleTarget = HOVER_SCALE,
                activeBorderColor = colors.accentPrimary,
                activeBorderWidth = ACTIVE_BORDER_DP.dp,
                shape = shapes.control,
                onClick = onClick
            )
            .clip(shapes.control)
            .background(backgroundColor)
            .padding(horizontal = INNER_PADDING_H_DP.dp, vertical = INNER_PADDING_V_DP.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DrawerItemRowContent(title, subtitle, icon, isSelected, isFocused)
    }
}

@Composable
private fun RowScope.DrawerItemRowContent(
    title: String,
    subtitle: String?,
    icon: ImageVector?,
    isSelected: Boolean,
    isFocused: Boolean
) {
    if (icon != null) {
        DrawerItemLeadingIcon(icon = icon, isSelected = isSelected, isFocused = isFocused)
    }
    DrawerItemTextColumn(
        title = title,
        subtitle = subtitle,
        isSelected = isSelected,
        modifier = Modifier.weight(1f)
    )
    if (isSelected) {
        AvalonIcon(
            imageVector = Lucide.Check,
            contentDescription = "Selected",
            tint = AvalonTheme.colors.accentPrimary,
            modifier = Modifier.size(CHECK_ICON_SIZE_DP.dp)
        )
    }
}

@Composable
private fun DrawerItemLeadingIcon(
    icon: ImageVector,
    isSelected: Boolean,
    isFocused: Boolean
) {
    val colors = AvalonTheme.colors
    val tint = when {
        isSelected -> colors.accentPrimary
        isFocused -> colors.textPrimary
        else -> colors.textSecondary
    }
    AvalonIcon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(ICON_SIZE_DP.dp)
    )
    Spacer(modifier = Modifier.width(ICON_SPACING_DP.dp))
}

@Composable
private fun DrawerItemTextColumn(
    title: String,
    subtitle: String?,
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val typography = AvalonTheme.typography
    Column(modifier = modifier) {
        AvalonText(
            text = title,
            color = if (isSelected) colors.accentPrimary else colors.textPrimary,
            style = typography.uiLabel
        )
        if (subtitle != null) {
            AvalonText(
                text = subtitle,
                color = colors.textSecondary,
                style = typography.microCaption
            )
        }
    }
}
