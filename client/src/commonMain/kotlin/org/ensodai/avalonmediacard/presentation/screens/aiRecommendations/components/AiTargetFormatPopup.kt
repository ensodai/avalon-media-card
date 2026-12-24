package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_include_remakes
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.contract.model.AiTargetMediaType
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.toSelectorLabelRes
import org.jetbrains.compose.resources.stringResource

private const val FORMAT_POPUP_WIDTH_DP = 248
private const val FORMAT_POPUP_OFFSET_Y_PX = -12

@Composable
internal fun AiTargetFormatPopupButton(
    selected: AiTargetMediaType,
    includeRemakeOriginals: Boolean,
    onSelect: (AiTargetMediaType) -> Unit,
    onToggleIncludeRemakes: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var isOpen by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        AvalonButton(
            text = stringResource(selected.toSelectorLabelRes()),
            onClick = { isOpen = !isOpen },
            variant = AvalonButtonVariant.Ghost,
            size = AvalonButtonSize.Compact,
            trailingIcon = { AvalonIcon(Lucide.ChevronDown, null, modifier = Modifier.size(14.dp)) }
        )
        if (isOpen) {
            Popup(
                alignment = Alignment.BottomStart,
                offset = IntOffset(0, FORMAT_POPUP_OFFSET_Y_PX),
                onDismissRequest = { isOpen = false },
                properties = PopupProperties(focusable = true)
            ) {
                FormatDropdownMenu(
                    selected = selected,
                    includeRemakeOriginals = includeRemakeOriginals,
                    onSelect = { type ->
                        onSelect(type)
                        isOpen = false
                    },
                    onToggleIncludeRemakes = { onToggleIncludeRemakes(!includeRemakeOriginals) }
                )
            }
        }
    }
}

@Composable
private fun FormatDropdownMenu(
    selected: AiTargetMediaType,
    includeRemakeOriginals: Boolean,
    onSelect: (AiTargetMediaType) -> Unit,
    onToggleIncludeRemakes: () -> Unit
) {
    val colors = AvalonTheme.colors
    AvalonSurface(
        modifier = Modifier.width(FORMAT_POPUP_WIDTH_DP.dp),
        shape = AvalonTheme.shapes.container,
        color = colors.bgOverlay,
        border = BorderStroke(1.dp, colors.borderOverlay)
    ) {
        Column(modifier = Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            AiTargetMediaType.entries.forEach { type ->
                DropdownCheckRow(
                    label = stringResource(type.toSelectorLabelRes()),
                    isChecked = type == selected,
                    onClick = { onSelect(type) }
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .height(1.dp)
                    .background(colors.borderSubtle)
            )
            DropdownCheckRow(
                label = stringResource(Res.string.ai_recommendations_include_remakes),
                isChecked = includeRemakeOriginals,
                onClick = onToggleIncludeRemakes
            )
        }
    }
}

@Composable
private fun DropdownCheckRow(
    label: String,
    isChecked: Boolean,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    AvalonSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = AvalonTheme.shapes.control,
        color = if (isChecked) colors.bgElevated else colors.bgOverlay,
        hoverColor = colors.bgElevatedHover,
        pressedColor = colors.bgElevatedPressed,
        onClick = onClick,
        role = AvalonInteractiveRole.Row
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvalonText(
                text = label,
                style = AvalonTheme.typography.uiLabel,
                color = if (isChecked) colors.textPrimary else colors.textBody,
                modifier = Modifier.weight(1f)
            )
            if (isChecked) {
                AvalonIcon(Lucide.Check, null, modifier = Modifier.size(15.dp), tint = colors.statusLive)
            }
        }
    }
}
