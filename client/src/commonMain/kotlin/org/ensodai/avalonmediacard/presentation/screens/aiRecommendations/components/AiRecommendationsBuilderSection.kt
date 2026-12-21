package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_add_more_placeholder
import avalonmediacard.client.generated.resources.ai_recommendations_btn_configure
import avalonmediacard.client.generated.resources.ai_recommendations_btn_running
import avalonmediacard.client.generated.resources.ai_recommendations_btn_start
import avalonmediacard.client.generated.resources.ai_recommendations_composer_idea_1
import avalonmediacard.client.generated.resources.ai_recommendations_composer_idea_2
import avalonmediacard.client.generated.resources.ai_recommendations_composer_idea_3
import avalonmediacard.client.generated.resources.ai_recommendations_composer_idea_4
import avalonmediacard.client.generated.resources.ai_recommendations_composer_note_placeholder
import avalonmediacard.client.generated.resources.ai_recommendations_composer_placeholder
import avalonmediacard.client.generated.resources.ai_recommendations_empty_prompt_subtitle
import avalonmediacard.client.generated.resources.ai_recommendations_empty_prompt_title
import avalonmediacard.client.generated.resources.ai_recommendations_include_remakes
import avalonmediacard.client.generated.resources.ai_recommendations_missing_key_banner
import avalonmediacard.client.generated.resources.ai_recommendations_mood_toggle
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.Sparkles
import org.ensodai.avalonmediacard.contract.model.AiTargetMediaType
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonSwitch
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.AvalonTextField
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.action.AiRecommendationsActions
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.toSelectorLabelRes
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiRecommendationsUiState
import org.jetbrains.compose.resources.stringResource

@Composable
fun AiRecommendationsBuilderCard(
    state: AiRecommendationsUiState,
    actions: AiRecommendationsActions,
    modifier: Modifier = Modifier
) {
    val hasEffectiveKey = state.settingsState?.hasEffectiveKey == true
    val hasSelection = state.selectedItems.isNotEmpty()
    var showMoodPanel by remember { mutableStateOf(state.userNote.isNotBlank() || state.includeRemakeOriginals) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        if (state.settingsState != null && !hasEffectiveKey) {
            MissingKeyBanner(onOpenSettings = actions.onOpenSettings)
        }
        if (!hasSelection) {
            EmptySelectionStage(state = state, actions = actions)
        } else {
            ActiveSelectionStage(
                state = state,
                hasEffectiveKey = hasEffectiveKey,
                showMoodPanel = showMoodPanel,
                onToggleMoodPanel = { showMoodPanel = !showMoodPanel },
                actions = actions
            )
        }
    }
}

@Composable
private fun EmptySelectionStage(state: AiRecommendationsUiState, actions: AiRecommendationsActions) {
    val colors = AvalonTheme.colors
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AvalonText(
                text = stringResource(Res.string.ai_recommendations_empty_prompt_title),
                style = AvalonTheme.typography.pageTitle,
                color = colors.textPrimary
            )
            AvalonText(
                text = stringResource(Res.string.ai_recommendations_empty_prompt_subtitle),
                style = AvalonTheme.typography.bodyLarge,
                color = colors.textSecondary
            )
        }
        ManualPickerBlock(
            query = state.searchQuery,
            placeholder = stringResource(Res.string.ai_recommendations_composer_placeholder),
            isSearching = state.isSearching,
            searchResults = state.searchResults,
            selectedItems = state.selectedItems,
            onQueryChange = actions.onSearchQueryChange,
            onToggleItem = actions.onToggleItem
        )
        if (state.searchResults.isEmpty()) {
            AiLibrarySourceTilesSection(
                sources = state.inputSources,
                loadingSourceId = if (state.isLoadingSourceItems) state.selectedSourceId else null,
                onSelectSource = actions.onSelectSource
            )
        }
    }
}

@Composable
private fun ActiveSelectionStage(
    state: AiRecommendationsUiState,
    hasEffectiveKey: Boolean,
    showMoodPanel: Boolean,
    onToggleMoodPanel: () -> Unit,
    actions: AiRecommendationsActions
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        SelectedItemsSection(state.selectedItems, actions.onToggleItem, actions.onClearSelectedItems)
        ManualPickerBlock(
            query = state.searchQuery,
            placeholder = stringResource(Res.string.ai_recommendations_add_more_placeholder),
            isSearching = state.isSearching,
            searchResults = state.searchResults,
            selectedItems = state.selectedItems,
            onQueryChange = actions.onSearchQueryChange,
            onToggleItem = actions.onToggleItem
        )
        AnimatedVisibility(visible = showMoodPanel) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ComposerNoteSection(note = state.userNote, onNoteChange = actions.onUserNoteChange)
                IncludeRemakesToggle(state.includeRemakeOriginals, actions.onToggleIncludeRemakes)
            }
        }
        SelectionActionBar(
            state = state,
            hasEffectiveKey = hasEffectiveKey,
            showMoodPanel = showMoodPanel,
            onToggleMoodPanel = onToggleMoodPanel,
            actions = actions
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectionActionBar(
    state: AiRecommendationsUiState,
    hasEffectiveKey: Boolean,
    showMoodPanel: Boolean,
    onToggleMoodPanel: () -> Unit,
    actions: AiRecommendationsActions
) {
    val entries = AiTargetMediaType.entries
    val nextType = entries[(entries.indexOf(state.targetMediaType) + 1) % entries.size]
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
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            AvalonButton(
                stringResource(state.targetMediaType.toSelectorLabelRes()),
                onClick = { actions.onSelectTargetMediaType(nextType) },
                variant = AvalonButtonVariant.Secondary, size = AvalonButtonSize.Compact,
                trailingIcon = { AvalonIcon(Lucide.ChevronDown, null, modifier = Modifier.size(13.dp)) }
            )
            AvalonButton(
                stringResource(Res.string.ai_recommendations_mood_toggle), onClick = onToggleMoodPanel,
                variant = if (showMoodPanel) AvalonButtonVariant.Secondary else AvalonButtonVariant.Ghost,
                size = AvalonButtonSize.Compact,
                leadingIcon = { AvalonIcon(Lucide.Pencil, null, modifier = Modifier.size(14.dp)) }
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        AvalonButton(
            buttonText, onClick = actions.onStartRun, variant = AvalonButtonVariant.Primary,
            enabled = hasEffectiveKey && !state.isRunning, isLoading = state.isRunning
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComposerNoteSection(note: String, onNoteChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AvalonTextField(
            value = note,
            onValueChange = onNoteChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = stringResource(Res.string.ai_recommendations_composer_note_placeholder)
        )
        if (note.isBlank()) {
            val ideas = listOf(
                stringResource(Res.string.ai_recommendations_composer_idea_1),
                stringResource(Res.string.ai_recommendations_composer_idea_2),
                stringResource(Res.string.ai_recommendations_composer_idea_3),
                stringResource(Res.string.ai_recommendations_composer_idea_4)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ideas.forEach { idea -> IdeaChip(label = idea, onClick = { onNoteChange(idea) }) }
            }
        }
    }
}

@Composable
private fun IdeaChip(label: String, onClick: () -> Unit) {
    val colors = AvalonTheme.colors
    AvalonSurface(
        shape = AvalonTheme.shapes.circle,
        color = colors.bgElevated,
        hoverColor = colors.bgElevatedHover,
        pressedColor = colors.bgElevatedPressed,
        onClick = onClick,
        role = AvalonInteractiveRole.Control
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvalonIcon(Lucide.Sparkles, null, modifier = Modifier.size(12.dp), tint = colors.textMuted)
            AvalonText(text = label, style = AvalonTheme.typography.metadata, color = colors.textSecondary)
        }
    }
}

@Composable
private fun MissingKeyBanner(onOpenSettings: () -> Unit) {
    val colors = AvalonTheme.colors
    AvalonSurface(modifier = Modifier.fillMaxWidth(), shape = AvalonTheme.shapes.media, color = colors.bgElevated) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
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
private fun IncludeRemakesToggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        AvalonSwitch(checked = checked, onCheckedChange = onCheckedChange)
        AvalonText(
            text = stringResource(Res.string.ai_recommendations_include_remakes),
            style = AvalonTheme.typography.metadata,
            color = AvalonTheme.colors.textSecondary
        )
    }
}
