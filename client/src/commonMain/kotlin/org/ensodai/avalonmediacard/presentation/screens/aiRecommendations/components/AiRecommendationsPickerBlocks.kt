package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_btn_clear
import avalonmediacard.client.generated.resources.ai_recommendations_clear_search
import avalonmediacard.client.generated.resources.ai_recommendations_lists_empty
import avalonmediacard.client.generated.resources.ai_recommendations_loading_list_items
import avalonmediacard.client.generated.resources.ai_recommendations_remove_item
import avalonmediacard.client.generated.resources.ai_recommendations_search_placeholder
import avalonmediacard.client.generated.resources.ai_recommendations_selected_count_fmt
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.List
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.contract.model.AiInputSourceDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationInputItemDto
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonIconButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.AvalonTextField
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.localizedTitle
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.toMediaTypeLabelRes
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ManualPickerBlock(
    query: String,
    isSearching: Boolean,
    searchResults: List<AiRecommendationInputItemDto>,
    selectedItems: List<AiRecommendationInputItemDto>,
    onQueryChange: (String) -> Unit,
    onToggleItem: (AiRecommendationInputItemDto) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SearchMediaTextField(query = query, isSearching = isSearching, onQueryChange = onQueryChange)
        if (searchResults.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                searchResults.forEach { item ->
                    key(item.mediaType, item.mediaId) {
                        val isSelected = selectedItems.any {
                            it.mediaId == item.mediaId && it.mediaType == item.mediaType
                        }
                        SearchResultItemChip(item = item, isSelected = isSelected, onClick = { onToggleItem(item) })
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchMediaTextField(
    query: String,
    isSearching: Boolean,
    onQueryChange: (String) -> Unit
) {
    val colors = AvalonTheme.colors
    AvalonTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = stringResource(Res.string.ai_recommendations_search_placeholder),
        leadingIcon = {
            AvalonIcon(
                imageVector = Lucide.Search,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = colors.textSecondary
            )
        },
        trailingIcon = {
            SearchFieldTrailingIcon(
                isSearching = isSearching,
                hasQuery = query.isNotEmpty(),
                onClear = { onQueryChange("") }
            )
        }
    )
}

@Composable
private fun SearchFieldTrailingIcon(
    isSearching: Boolean,
    hasQuery: Boolean,
    onClear: () -> Unit
) {
    val colors = AvalonTheme.colors
    when {
        isSearching -> AvalonCircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = colors.textSecondary
        )
        hasQuery -> AvalonIconButton(
            onClick = onClear,
            contentDescription = stringResource(Res.string.ai_recommendations_clear_search),
            variant = AvalonButtonVariant.Ghost,
            size = AvalonButtonSize.Compact
        ) {
            AvalonIcon(
                imageVector = Lucide.X,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = colors.textSecondary
            )
        }
    }
}

@Composable
private fun SearchResultItemChip(
    item: AiRecommendationInputItemDto,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val yearSuffix = item.releaseYear?.let { " ($it)" }.orEmpty()
    val typeLabel = stringResource(item.mediaType.toMediaTypeLabelRes())
    AvalonSurface(
        shape = AvalonTheme.shapes.control,
        color = if (isSelected) colors.bgElevated else colors.bgCanvas,
        hoverColor = if (isSelected) colors.bgElevatedHover else colors.bgSurface,
        pressedColor = colors.bgElevatedPressed,
        border = BorderStroke(1.dp, if (isSelected) colors.borderStrong else colors.borderSubtle),
        onClick = onClick,
        role = AvalonInteractiveRole.Control
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvalonIcon(
                imageVector = if (isSelected) Lucide.Check else Lucide.Plus,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = if (isSelected) colors.statusLive else colors.textSecondary
            )
            AvalonText(
                text = "${item.title}$yearSuffix",
                style = AvalonTheme.typography.uiLabel,
                color = colors.textPrimary
            )
            AvalonText(text = typeLabel, style = AvalonTheme.typography.metadata, color = colors.textMuted)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ListPickerBlock(
    sources: List<AiInputSourceDto>,
    selectedSourceId: String?,
    isLoadingItems: Boolean,
    onSelectSource: (String) -> Unit
) {
    val colors = AvalonTheme.colors
    if (sources.isEmpty()) {
        AvalonText(
            text = stringResource(Res.string.ai_recommendations_lists_empty),
            style = AvalonTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            sources.forEach { source ->
                key(source.id) {
                    SourceItemChip(
                        source = source,
                        isSelected = source.id == selectedSourceId,
                        onClick = { onSelectSource(source.id) }
                    )
                }
            }
        }
        if (isLoadingItems) {
            ListLoadingIndicator()
        }
    }
}

@Composable
private fun SourceItemChip(
    source: AiInputSourceDto,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    AvalonSurface(
        shape = AvalonTheme.shapes.control,
        color = if (isSelected) colors.bgElevated else colors.bgCanvas,
        hoverColor = if (isSelected) colors.bgElevatedHover else colors.bgSurface,
        pressedColor = colors.bgElevatedPressed,
        border = BorderStroke(1.dp, if (isSelected) colors.borderStrong else colors.borderSubtle),
        onClick = onClick,
        role = AvalonInteractiveRole.Control
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvalonIcon(
                imageVector = Lucide.List,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = if (isSelected) colors.textPrimary else colors.textSecondary
            )
            AvalonText(
                text = source.localizedTitle(),
                style = AvalonTheme.typography.uiLabel,
                color = colors.textPrimary
            )
            AvalonText(text = "${source.itemCount}", style = AvalonTheme.typography.metadata, color = colors.textMuted)
        }
    }
}

@Composable
private fun ListLoadingIndicator() {
    val colors = AvalonTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonCircularProgressIndicator(
            modifier = Modifier.size(14.dp),
            strokeWidth = 2.dp,
            color = colors.textSecondary
        )
        AvalonText(
            text = stringResource(Res.string.ai_recommendations_loading_list_items),
            style = AvalonTheme.typography.metadata,
            color = colors.textSecondary
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SelectedItemsSection(
    items: List<AiRecommendationInputItemDto>,
    onRemove: (AiRecommendationInputItemDto) -> Unit,
    onClear: () -> Unit
) {
    val colors = AvalonTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvalonText(
                text = stringResource(Res.string.ai_recommendations_selected_count_fmt, items.size),
                style = AvalonTheme.typography.uiLabel,
                color = colors.textSecondary
            )
            AvalonButton(
                text = stringResource(Res.string.ai_recommendations_btn_clear),
                onClick = onClear,
                variant = AvalonButtonVariant.Ghost,
                size = AvalonButtonSize.Compact
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.forEach { item ->
                key(item.mediaType, item.mediaId) {
                    SelectedItemChip(item = item, onClick = { onRemove(item) })
                }
            }
        }
    }
}

@Composable
private fun SelectedItemChip(
    item: AiRecommendationInputItemDto,
    onClick: () -> Unit
) {
    val colors = AvalonTheme.colors
    val yearSuffix = item.releaseYear?.let { " ($it)" }.orEmpty()
    AvalonSurface(
        shape = AvalonTheme.shapes.control,
        color = colors.bgElevated,
        hoverColor = colors.bgElevatedHover,
        pressedColor = colors.bgElevatedPressed,
        onClick = onClick,
        role = AvalonInteractiveRole.Control
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvalonText(
                text = "${item.title}$yearSuffix",
                style = AvalonTheme.typography.metadata,
                color = colors.textPrimary
            )
            AvalonIcon(
                imageVector = Lucide.X,
                contentDescription = stringResource(Res.string.ai_recommendations_remove_item),
                modifier = Modifier.size(13.dp),
                tint = colors.textSecondary
            )
        }
    }
}
