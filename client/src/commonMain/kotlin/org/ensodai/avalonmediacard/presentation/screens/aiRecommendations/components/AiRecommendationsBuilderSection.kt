package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_btn_configure
import avalonmediacard.client.generated.resources.ai_recommendations_btn_running
import avalonmediacard.client.generated.resources.ai_recommendations_btn_start
import avalonmediacard.client.generated.resources.ai_recommendations_include_remakes
import avalonmediacard.client.generated.resources.ai_recommendations_missing_key_banner
import avalonmediacard.client.generated.resources.ai_recommendations_mode_list
import avalonmediacard.client.generated.resources.ai_recommendations_mode_manual
import avalonmediacard.client.generated.resources.ai_recommendations_settings_server
import avalonmediacard.client.generated.resources.ai_recommendations_starting_point_title
import avalonmediacard.client.generated.resources.ai_recommendations_subtitle
import avalonmediacard.client.generated.resources.ai_recommendations_title
import avalonmediacard.client.generated.resources.ai_recommendations_user_note_placeholder
import avalonmediacard.client.generated.resources.nav_settings
import com.composables.icons.lucide.Compass
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Settings
import org.ensodai.avalonmediacard.contract.model.AiTargetMediaType
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSegmentedControl
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonSwitch
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.AvalonTextField
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.action.AiRecommendationsActions
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.toSelectorLabelRes
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiInputSelectionMode
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiRecommendationsUiState
import org.jetbrains.compose.resources.stringResource

@Composable
fun AiRecommendationsHeader(
    hasEffectiveKey: Boolean,
    isUsingAdminShared: Boolean,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        HeaderTitleBlock()
        HeaderSettingsButton(
            hasEffectiveKey = hasEffectiveKey,
            isUsingAdminShared = isUsingAdminShared,
            onOpenSettings = onOpenSettings
        )
    }
}

@Composable
private fun HeaderTitleBlock() {
    val colors = AvalonTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonIcon(
            imageVector = Lucide.Compass,
            contentDescription = null,
            modifier = Modifier.size(26.dp),
            tint = colors.textPrimary
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            AvalonText(
                text = stringResource(Res.string.ai_recommendations_title),
                style = AvalonTheme.typography.pageTitle,
                color = colors.textPrimary
            )
            AvalonText(
                text = stringResource(Res.string.ai_recommendations_subtitle),
                style = AvalonTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
private fun HeaderSettingsButton(
    hasEffectiveKey: Boolean,
    isUsingAdminShared: Boolean,
    onOpenSettings: () -> Unit
) {
    val colors = AvalonTheme.colors
    val statusColor = if (hasEffectiveKey) colors.statusLive else colors.statusWarn
    val label = stringResource(
        if (isUsingAdminShared) Res.string.ai_recommendations_settings_server else Res.string.nav_settings
    )
    AvalonButton(
        text = label,
        onClick = onOpenSettings,
        variant = AvalonButtonVariant.Secondary,
        leadingIcon = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(6.dp).clip(AvalonTheme.shapes.circle).background(statusColor))
                AvalonIcon(
                    imageVector = Lucide.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = colors.textPrimary
                )
            }
        }
    )
}

@Composable
fun AiRecommendationsBuilderCard(
    state: AiRecommendationsUiState,
    actions: AiRecommendationsActions,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val hasEffectiveKey = state.settingsState?.hasEffectiveKey == true
    AvalonSurface(
        modifier = modifier.fillMaxWidth(),
        shape = AvalonTheme.shapes.container,
        color = colors.bgSurface,
        border = BorderStroke(1.dp, colors.borderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            if (state.settingsState != null && !hasEffectiveKey) {
                MissingKeyBanner(onOpenSettings = actions.onOpenSettings)
            }
            BuilderModeHeader(selectionMode = state.selectionMode, onSelectMode = actions.onSelectMode)
            BuilderPickerBody(state = state, actions = actions)
            if (state.selectedItems.isNotEmpty()) {
                SelectedItemsSection(
                    items = state.selectedItems,
                    onRemove = actions.onToggleItem,
                    onClear = actions.onClearSelectedItems
                )
            }
            BuilderParametersAndSubmit(state = state, hasEffectiveKey = hasEffectiveKey, actions = actions)
        }
    }
}

@Composable
private fun BuilderPickerBody(
    state: AiRecommendationsUiState,
    actions: AiRecommendationsActions
) {
    when (state.selectionMode) {
        AiInputSelectionMode.MANUAL -> ManualPickerBlock(
            query = state.searchQuery,
            isSearching = state.isSearching,
            searchResults = state.searchResults,
            selectedItems = state.selectedItems,
            onQueryChange = actions.onSearchQueryChange,
            onToggleItem = actions.onToggleItem
        )
        AiInputSelectionMode.LIST -> ListPickerBlock(
            sources = state.inputSources,
            selectedSourceId = state.selectedSourceId,
            isLoadingItems = state.isLoadingSourceItems,
            onSelectSource = actions.onSelectSource
        )
    }
}

@Composable
private fun MissingKeyBanner(onOpenSettings: () -> Unit) {
    val colors = AvalonTheme.colors
    AvalonSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = AvalonTheme.shapes.media,
        color = colors.bgElevated,
        border = BorderStroke(1.dp, colors.borderStrong)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(6.dp).clip(AvalonTheme.shapes.circle).background(colors.statusWarn))
                AvalonText(
                    text = stringResource(Res.string.ai_recommendations_missing_key_banner),
                    style = AvalonTheme.typography.bodyMedium,
                    color = colors.textPrimary
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            AvalonButton(
                text = stringResource(Res.string.ai_recommendations_btn_configure),
                onClick = onOpenSettings,
                variant = AvalonButtonVariant.Primary,
                size = AvalonButtonSize.Compact
            )
        }
    }
}

@Composable
private fun BuilderModeHeader(
    selectionMode: AiInputSelectionMode,
    onSelectMode: (AiInputSelectionMode) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = stringResource(Res.string.ai_recommendations_starting_point_title),
            style = AvalonTheme.typography.sectionTitle,
            color = AvalonTheme.colors.textPrimary
        )
        AvalonSegmentedControl(
            items = AiInputSelectionMode.entries,
            selectedItem = selectionMode,
            onItemSelected = onSelectMode,
            isCompact = true,
            itemLabel = { mode ->
                val labelRes = when (mode) {
                    AiInputSelectionMode.MANUAL -> Res.string.ai_recommendations_mode_manual
                    AiInputSelectionMode.LIST -> Res.string.ai_recommendations_mode_list
                }
                val color = if (mode == selectionMode) {
                    AvalonTheme.colors.textPrimary
                } else {
                    AvalonTheme.colors.textSecondary
                }
                AvalonText(text = stringResource(labelRes), style = AvalonTheme.typography.uiLabel, color = color)
            }
        )
    }
}

@Composable
private fun BuilderParametersAndSubmit(
    state: AiRecommendationsUiState,
    hasEffectiveKey: Boolean,
    actions: AiRecommendationsActions
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        AvalonTextField(
            value = state.userNote,
            onValueChange = actions.onUserNoteChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = stringResource(Res.string.ai_recommendations_user_note_placeholder)
        )
        BuilderSubmitRow(state = state, hasEffectiveKey = hasEffectiveKey, actions = actions)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuilderSubmitRow(
    state: AiRecommendationsUiState,
    hasEffectiveKey: Boolean,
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
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            TargetMediaSelector(selected = state.targetMediaType, onSelect = actions.onSelectTargetMediaType)
            IncludeRemakesToggle(
                checked = state.includeRemakeOriginals,
                onCheckedChange = actions.onToggleIncludeRemakes
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        AvalonButton(
            text = buttonText,
            onClick = actions.onStartRun,
            variant = AvalonButtonVariant.Primary,
            enabled = hasEffectiveKey && state.selectedItems.isNotEmpty() && !state.isRunning,
            isLoading = state.isRunning
        )
    }
}

@Composable
private fun TargetMediaSelector(
    selected: AiTargetMediaType,
    onSelect: (AiTargetMediaType) -> Unit
) {
    val colors = AvalonTheme.colors
    AvalonSegmentedControl(
        items = AiTargetMediaType.entries,
        selectedItem = selected,
        onItemSelected = onSelect,
        modifier = Modifier.widthIn(min = 240.dp, max = 300.dp),
        itemLabel = { type ->
            val label = stringResource(type.toSelectorLabelRes())
            val color = if (type == selected) colors.textPrimary else colors.textSecondary
            AvalonText(text = label, style = AvalonTheme.typography.uiLabel, color = color)
        }
    )
}

@Composable
private fun IncludeRemakesToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonSwitch(checked = checked, onCheckedChange = onCheckedChange)
        AvalonText(
            text = stringResource(Res.string.ai_recommendations_include_remakes),
            style = AvalonTheme.typography.metadata,
            color = AvalonTheme.colors.textSecondary
        )
    }
}
