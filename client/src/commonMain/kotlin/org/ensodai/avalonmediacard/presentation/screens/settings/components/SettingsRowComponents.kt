package org.ensodai.avalonmediacard.presentation.screens.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.settings_ui_mode_auto
import avalonmediacard.client.generated.resources.settings_ui_mode_pc
import avalonmediacard.client.generated.resources.settings_ui_mode_tv
import com.composables.icons.lucide.Film
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.Languages
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Monitor
import com.composables.icons.lucide.Tv
import com.composables.icons.lucide.Zap
import org.ensodai.avalonmediacard.data.LanguageDescriptor
import org.ensodai.avalonmediacard.data.UiModeOverride
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonPopupAnchorSide
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AvalonDropdownMenu
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AvalonDropdownMenuItem
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.rememberSideAnchorPopupPositionProvider
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.LocalTvDrawerState
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val ROW_BG_ALPHA = 0.4f
private const val SEGMENT_BORDER_ALPHA = 0.2f
private const val SEGMENT_HOVER_SCALE = 1.02f

internal data class LanguageSelectorConfig(
    val key: String,
    val title: String,
    val displayValue: String,
    val icon: ImageVector,
    val options: List<LanguageDescriptor>,
    val selectedCode: String,
    val isMediaOption: Boolean,
    val onSelected: (String) -> Unit
)

@Composable
internal fun SettingsLanguageSelectorRow(config: LanguageSelectorConfig, focusRequester: FocusRequester) {
    var dropdownExpanded by remember { mutableStateOf(false) }
    val isTv = LocalDeviceTarget.current.isTv
    val tvDrawerState = LocalTvDrawerState.current
    val onRowClick = {
        if (isTv) {
            tvDrawerState.open(buildLanguageDrawerScreen(config, focusRequester), caller = focusRequester)
        } else {
            dropdownExpanded = true
        }
    }
    SettingsRowItem(config = config, focusRequester = focusRequester, onClick = onRowClick) {
        if (!isTv) {
            SettingsLanguageDropdown(
                expanded = dropdownExpanded,
                options = config.options,
                isMediaOption = config.isMediaOption,
                onDismiss = { dropdownExpanded = false },
                onSelected = config.onSelected
            )
        }
    }
}

private fun buildLanguageDrawerScreen(
    config: LanguageSelectorConfig,
    callerFocusRequester: FocusRequester
): SettingsLanguageDrawerScreen = SettingsLanguageDrawerScreen(
    key = config.key,
    title = config.title,
    icon = config.icon,
    callerFocusRequester = callerFocusRequester,
    options = config.options,
    selectedCode = config.selectedCode,
    isMediaOption = config.isMediaOption,
    onSelected = config.onSelected
)

@Composable
private fun SettingsRowItem(
    config: LanguageSelectorConfig,
    focusRequester: FocusRequester,
    onClick: () -> Unit,
    dropdownContent: @Composable () -> Unit
) {
    val shape = AvalonTheme.shapes.media
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .tvAndWebHoverEffect(
                    shape = shape,
                    clickEnabled = true,
                    onClick = onClick,
                    activeBorderColor = Color.White,
                    activeBorderWidth = 1.5.dp
                )
                .clip(shape)
                .background(AvalonTheme.colors.surface.copy(alpha = ROW_BG_ALPHA))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SettingsRowLabelColumn(title = config.title, value = config.displayValue, modifier = Modifier.weight(1f))
            AvalonIcon(config.icon, null, tint = AvalonTheme.colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
        dropdownContent()
    }
}

@Composable
private fun SettingsRowLabelColumn(title: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        AvalonText(
            text = title,
            style = AvalonTheme.typography.cardTitle,
            fontWeight = FontWeight.Medium,
            color = AvalonTheme.colors.onSurface
        )
        Spacer(modifier = Modifier.height(2.dp))
        AvalonText(
            text = value,
            style = AvalonTheme.typography.metadata,
            color = AvalonTheme.colors.primary
        )
    }
}

@Composable
private fun SettingsLanguageDropdown(
    expanded: Boolean,
    options: List<LanguageDescriptor>,
    isMediaOption: Boolean,
    onDismiss: () -> Unit,
    onSelected: (String) -> Unit
) {
    if (!expanded) return
    val positionProvider = rememberSideAnchorPopupPositionProvider(preferredSide = AvalonPopupAnchorSide.RIGHT)
    AvalonDropdownMenu(
        expanded = true,
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        width = 260.dp
    ) {
        options.forEach { lang ->
            val icon = when (lang.code) {
                "auto" -> Lucide.Globe
                "original" -> Lucide.Film
                else -> Lucide.Languages
            }
            AvalonDropdownMenuItem(
                text = getSettingsLanguageLabel(lang.code, isMediaOption = isMediaOption),
                icon = icon,
                onClick = {
                    onSelected(lang.code)
                    onDismiss()
                }
            )
        }
    }
}

@Composable
internal fun UiModeSegmentedSelector(
    currentMode: UiModeOverride,
    onSelect: (UiModeOverride) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    val modes = listOf(
        Triple(UiModeOverride.AUTO, Res.string.settings_ui_mode_auto, Lucide.Zap),
        Triple(UiModeOverride.TV, Res.string.settings_ui_mode_tv, Lucide.Tv),
        Triple(UiModeOverride.PC, Res.string.settings_ui_mode_pc, Lucide.Monitor)
    )
    val shape = AvalonTheme.shapes.media
    val borderColor = AvalonTheme.colors.outlineVariant.copy(alpha = SEGMENT_BORDER_ALPHA)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AvalonTheme.colors.surface.copy(alpha = ROW_BG_ALPHA))
            .border(1.dp, borderColor, shape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        modes.forEach { (mode, titleRes, icon) ->
            UiModeOptionItem(
                titleRes = titleRes,
                icon = icon,
                isSelected = currentMode == mode,
                focusRequester = focusRequester,
                onClick = { onSelect(mode) }
            )
        }
    }
}

@Composable
private fun RowScope.UiModeOptionItem(
    titleRes: StringResource,
    icon: ImageVector,
    isSelected: Boolean,
    focusRequester: FocusRequester,
    onClick: () -> Unit
) {
    val contentColor = if (isSelected) Color.Black else AvalonTheme.colors.onSurfaceVariant
    val thumbShape = AvalonTheme.shapes.segmentThumb
    Row(
        modifier = Modifier
            .weight(1f)
            .then(if (isSelected) Modifier.focusRequester(focusRequester) else Modifier)
            .clip(thumbShape)
            .background(if (isSelected) Color.White else Color.Transparent)
            .tvAndWebHoverEffect(
                scaleTarget = SEGMENT_HOVER_SCALE,
                shape = thumbShape,
                clickEnabled = true,
                onClick = onClick,
                activeBorderColor = Color.White,
                activeBorderWidth = 1.5.dp
            )
            .padding(vertical = 12.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonIcon(imageVector = icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        AvalonText(
            text = stringResource(titleRes),
            style = AvalonTheme.typography.uiLabel,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = contentColor
        )
    }
}
