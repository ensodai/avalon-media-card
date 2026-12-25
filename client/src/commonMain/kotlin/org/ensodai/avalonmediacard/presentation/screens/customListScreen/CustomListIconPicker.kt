package org.ensodai.avalonmediacard.presentation.screens.customListScreen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.custom_list_icon_none
import avalonmediacard.client.generated.resources.custom_list_icon_picker
import com.composables.icons.lucide.List
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonSurfaceColors
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.CustomListIcons
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AvalonDropdownMenu
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.AvalonTvDrawerItem
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.TvDrawerEffect
import org.jetbrains.compose.resources.stringResource

private const val PICKER_WIDTH_DP = 296
private const val PICKER_GRID_COLUMNS = 6
private const val PICKER_ITEM_SIZE_DP = 40
private const val PICKER_GRID_HEIGHT_DP = 220
private const val PICKER_PADDING_DP = 12
private const val PICKER_SPACING_DP = 8
private const val PICKER_ICON_SIZE_DP = 18
private const val SELECTED_ICON_BG_ALPHA = 0.2f
private const val DRAWER_BOTTOM_PADDING_DP = 24

@Composable
internal fun CustomListIconPickerDropdown(
    expanded: Boolean,
    selectedIconName: String?,
    onDismiss: () -> Unit,
    onSelectIcon: (String?) -> Unit
) {
    AvalonDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        width = PICKER_WIDTH_DP.dp
    ) {
        Column(
            modifier = Modifier.padding(PICKER_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(PICKER_SPACING_DP.dp)
        ) {
            IconPickerNoneOption(
                isSelected = selectedIconName == null,
                onClick = { onSelectIcon(null) }
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(PICKER_GRID_COLUMNS),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PICKER_GRID_HEIGHT_DP.dp),
                horizontalArrangement = Arrangement.spacedBy(PICKER_SPACING_DP.dp),
                verticalArrangement = Arrangement.spacedBy(PICKER_SPACING_DP.dp)
            ) {
                items(CustomListIcons.catalog, key = { it.id }) { option ->
                    IconPickerGridCell(
                        option = option,
                        isSelected = option.id == selectedIconName,
                        onClick = { onSelectIcon(option.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun IconPickerNoneOption(
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .avalonInteractive(
                role = AvalonInteractiveRole.Row,
                shape = AvalonTheme.shapes.control,
                onClick = onClick,
                surfaceColors = AvalonSurfaceColors(
                    default = if (isSelected) {
                        colors.accentPrimary.copy(alpha = SELECTED_ICON_BG_ALPHA)
                    } else {
                        Color.Transparent
                    },
                    hover = colors.bgElevated
                )
            )
            .padding(horizontal = PICKER_SPACING_DP.dp, vertical = PICKER_SPACING_DP.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonIcon(
            imageVector = Lucide.List,
            contentDescription = null,
            tint = if (isSelected) colors.accentPrimary else colors.textSecondary,
            modifier = Modifier.size(PICKER_ICON_SIZE_DP.dp)
        )
        Spacer(modifier = Modifier.width(PICKER_SPACING_DP.dp))
        AvalonText(
            text = stringResource(Res.string.custom_list_icon_none),
            style = AvalonTheme.typography.uiLabel,
            color = if (isSelected) colors.accentPrimary else colors.textPrimary
        )
    }
}

@Composable
private fun IconPickerGridCell(
    option: CustomListIcons.Option,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    Box(
        modifier = Modifier
            .size(PICKER_ITEM_SIZE_DP.dp)
            .avalonInteractive(
                role = AvalonInteractiveRole.Control,
                shape = AvalonTheme.shapes.control,
                onClick = onClick,
                surfaceColors = AvalonSurfaceColors(
                    default = if (isSelected) {
                        colors.accentPrimary.copy(alpha = SELECTED_ICON_BG_ALPHA)
                    } else {
                        colors.bgSurface
                    },
                    hover = colors.bgElevated
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = option.icon,
            contentDescription = option.label,
            tint = if (isSelected) colors.accentPrimary else colors.textPrimary,
            modifier = Modifier.size(PICKER_ICON_SIZE_DP.dp)
        )
    }
}

@Composable
internal fun CustomListIconPickerTvDrawer(
    selectedIconName: String?,
    onDismiss: () -> Unit,
    onSelectIcon: (String?) -> Unit
) {
    TvDrawerEffect(
        title = stringResource(Res.string.custom_list_icon_picker),
        icon = CustomListIcons.resolve(selectedIconName) ?: Lucide.List,
        onDismiss = onDismiss
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(PICKER_SPACING_DP.dp),
            contentPadding = PaddingValues(bottom = DRAWER_BOTTOM_PADDING_DP.dp)
        ) {
            item(key = "icon_none") {
                AvalonTvDrawerItem(
                    title = stringResource(Res.string.custom_list_icon_none),
                    icon = Lucide.List,
                    isSelected = selectedIconName == null,
                    onClick = { onSelectIcon(null) }
                )
            }
            items(CustomListIcons.catalog, key = { it.id }) { option ->
                AvalonTvDrawerItem(
                    title = option.label,
                    icon = option.icon,
                    isSelected = option.id == selectedIconName,
                    onClick = { onSelectIcon(option.id) }
                )
            }
        }
    }
}
