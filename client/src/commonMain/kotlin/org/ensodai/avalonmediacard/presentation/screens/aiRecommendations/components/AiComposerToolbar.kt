package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_btn_running
import avalonmediacard.client.generated.resources.ai_recommendations_btn_start
import avalonmediacard.client.generated.resources.ai_recommendations_composer_from_list
import avalonmediacard.client.generated.resources.ai_recommendations_params_toggle
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.List
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.SlidersHorizontal
import org.ensodai.avalonmediacard.contract.model.AiTargetMediaType
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.action.AiRecommendationsActions
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.toSelectorLabelRes
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiRecommendationsUiState
import org.jetbrains.compose.resources.stringResource

private const val LIST_POPUP_OFFSET_Y_PX = 44

@Composable
internal fun ComposerFooterRow(
    state: AiRecommendationsUiState,
    hasEffectiveKey: Boolean,
    showListPicker: Boolean,
    showOptions: Boolean,
    onToggleListPicker: () -> Unit,
    onCloseListPicker: () -> Unit,
    onToggleOptions: () -> Unit,
    actions: AiRecommendationsActions
) {
    val buttonText = stringResource(
        if (state.isRunning) Res.string.ai_recommendations_btn_running else Res.string.ai_recommendations_btn_start
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ComposerToolbarControls(
            state = state,
            showListPicker = showListPicker,
            showOptions = showOptions,
            onToggleListPicker = onToggleListPicker,
            onCloseListPicker = onCloseListPicker,
            onToggleOptions = onToggleOptions,
            actions = actions,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        AvalonButton(
            text = buttonText,
            onClick = actions.onStartRun,
            variant = AvalonButtonVariant.Primary,
            enabled = hasEffectiveKey && state.selectedItems.isNotEmpty() && !state.isRunning,
            isLoading = state.isRunning
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComposerToolbarControls(
    state: AiRecommendationsUiState,
    showListPicker: Boolean,
    showOptions: Boolean,
    onToggleListPicker: () -> Unit,
    onCloseListPicker: () -> Unit,
    onToggleOptions: () -> Unit,
    actions: AiRecommendationsActions,
    modifier: Modifier = Modifier
) {
    val hasActiveOption = state.userNote.isNotBlank() || state.includeRemakeOriginals
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        ListPickerPopupButton(
            state = state,
            isOpen = showListPicker,
            onToggle = onToggleListPicker,
            onDismiss = onCloseListPicker,
            onSelectSource = actions.onSelectSource
        )
        FormatCyclePill(selected = state.targetMediaType, onSelect = actions.onSelectTargetMediaType)
        OptionsToggleButton(showOptions = showOptions, hasActiveOption = hasActiveOption, onClick = onToggleOptions)
    }
}

@Composable
private fun ListPickerPopupButton(
    state: AiRecommendationsUiState,
    isOpen: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
    onSelectSource: (String) -> Unit
) {
    Box {
        AvalonButton(
            text = stringResource(Res.string.ai_recommendations_composer_from_list),
            onClick = onToggle,
            variant = if (isOpen) AvalonButtonVariant.Secondary else AvalonButtonVariant.Ghost,
            size = AvalonButtonSize.Compact,
            leadingIcon = { AvalonIcon(Lucide.List, null, modifier = Modifier.size(15.dp)) }
        )
        if (isOpen) {
            Popup(
                alignment = Alignment.TopStart,
                offset = IntOffset(0, LIST_POPUP_OFFSET_Y_PX),
                onDismissRequest = onDismiss,
                properties = PopupProperties(focusable = true)
            ) {
                AiListPickerPopoverContent(
                    sources = state.inputSources,
                    selectedSourceId = state.selectedSourceId,
                    isLoadingItems = state.isLoadingSourceItems,
                    onSelectSource = { sourceId ->
                        onSelectSource(sourceId)
                        onDismiss()
                    }
                )
            }
        }
    }
}

@Composable
private fun OptionsToggleButton(showOptions: Boolean, hasActiveOption: Boolean, onClick: () -> Unit) {
    val colors = AvalonTheme.colors
    Box {
        AvalonButton(
            text = stringResource(Res.string.ai_recommendations_params_toggle),
            onClick = onClick,
            variant = if (showOptions) AvalonButtonVariant.Secondary else AvalonButtonVariant.Ghost,
            size = AvalonButtonSize.Compact,
            leadingIcon = { AvalonIcon(Lucide.SlidersHorizontal, null, modifier = Modifier.size(14.dp)) }
        )
        if (hasActiveOption && !showOptions) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(6.dp)
                    .clip(AvalonTheme.shapes.circle)
                    .background(colors.accentPrimary)
            )
        }
    }
}

@Composable
private fun FormatCyclePill(
    selected: AiTargetMediaType,
    onSelect: (AiTargetMediaType) -> Unit
) {
    val entries = AiTargetMediaType.entries
    val next = entries[(entries.indexOf(selected) + 1) % entries.size]
    AvalonButton(
        text = stringResource(selected.toSelectorLabelRes()),
        onClick = { onSelect(next) },
        variant = AvalonButtonVariant.Ghost,
        size = AvalonButtonSize.Compact,
        trailingIcon = {
            AvalonIcon(Lucide.ChevronDown, null, modifier = Modifier.size(13.dp))
        }
    )
}
