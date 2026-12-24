package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_btn_configure
import avalonmediacard.client.generated.resources.ai_recommendations_composer_placeholder
import avalonmediacard.client.generated.resources.ai_recommendations_empty_prompt_subtitle
import avalonmediacard.client.generated.resources.ai_recommendations_empty_prompt_title
import avalonmediacard.client.generated.resources.ai_recommendations_missing_key_banner
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.action.AiRecommendationsActions
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiRecommendationsUiState
import org.jetbrains.compose.resources.stringResource

@Composable
fun AiRecommendationsBuilderCard(
    state: AiRecommendationsUiState,
    actions: AiRecommendationsActions,
    horizontalPadding: Dp,
    contentMaxWidth: Dp,
    modifier: Modifier = Modifier
) {
    val hasEffectiveKey = state.settingsState?.hasEffectiveKey == true
    val shelfPadding = PaddingValues(horizontal = horizontalPadding)
    val contentModifier = Modifier.fillMaxWidth().widthIn(max = contentMaxWidth).padding(shelfPadding)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(modifier = contentModifier, verticalArrangement = Arrangement.spacedBy(24.dp)) {
            if (state.settingsState != null && !hasEffectiveKey) {
                MissingKeyBanner(onOpenSettings = actions.onOpenSettings)
            }
            ComposerHeaderBlock()
            ManualPickerBlock(
                query = state.searchQuery,
                placeholder = stringResource(Res.string.ai_recommendations_composer_placeholder),
                isSearching = state.isSearching,
                searchResults = state.searchResults,
                selectedItems = state.selectedItems,
                onQueryChange = actions.onSearchQueryChange,
                onToggleItem = actions.onToggleItem
            )
        }
        AnimatedVisibility(
            visible = state.selectedItems.isNotEmpty(),
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            SelectedItemsSection(state.selectedItems, actions.onToggleItem, actions.onClearSelectedItems, shelfPadding)
        }
        if (state.searchResults.isEmpty()) {
            AiLibrarySourceTilesSection(
                sources = state.inputSources,
                loadingSourceId = if (state.isLoadingSourceItems) state.selectedSourceId else null,
                onSelectSource = actions.onSelectSource,
                horizontalPadding = shelfPadding
            )
        }
    }
}

@Composable
private fun ComposerHeaderBlock() {
    val colors = AvalonTheme.colors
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
