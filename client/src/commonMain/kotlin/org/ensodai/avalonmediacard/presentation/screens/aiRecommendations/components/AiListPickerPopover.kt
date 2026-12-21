package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_composer_lists_filter_placeholder
import avalonmediacard.client.generated.resources.ai_recommendations_composer_no_nonempty_lists
import avalonmediacard.client.generated.resources.ai_recommendations_composer_section_custom
import avalonmediacard.client.generated.resources.ai_recommendations_composer_section_system
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.List
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Search
import org.ensodai.avalonmediacard.contract.model.AiInputSourceDto
import org.ensodai.avalonmediacard.contract.model.AiInputSourceKind
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.AvalonTextField
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.localizedTitle
import org.jetbrains.compose.resources.stringResource

private const val CUSTOM_FILTER_THRESHOLD = 4

@Composable
internal fun AiListPickerPopoverContent(
    sources: List<AiInputSourceDto>,
    selectedSourceId: String?,
    isLoadingItems: Boolean,
    onSelectSource: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val nonEmpty = remember(sources) { sources.filter { it.itemCount > 0 } }
    AvalonSurface(
        modifier = modifier.widthIn(min = 280.dp, max = 360.dp),
        shape = AvalonTheme.shapes.container,
        color = colors.bgOverlay,
        border = BorderStroke(1.dp, colors.borderOverlay)
    ) {
        if (nonEmpty.isEmpty()) {
            EmptyListsMessage()
        } else {
            ListPopoverBody(nonEmpty, selectedSourceId, isLoadingItems, onSelectSource)
        }
    }
}

@Composable
private fun ListPopoverBody(
    nonEmpty: List<AiInputSourceDto>,
    selectedSourceId: String?,
    isLoadingItems: Boolean,
    onSelectSource: (String) -> Unit
) {
    val systemLists = remember(nonEmpty) { nonEmpty.filter { it.kind != AiInputSourceKind.CUSTOM_LIST } }
    val customLists = remember(nonEmpty) { nonEmpty.filter { it.kind == AiInputSourceKind.CUSTOM_LIST } }
    var filterQuery by remember { mutableStateOf("") }
    val filteredCustom = remember(customLists, filterQuery) {
        if (filterQuery.isBlank()) {
            customLists
        } else {
            customLists.filter { it.title.contains(filterQuery.trim(), ignoreCase = true) }
        }
    }
    Column(
        modifier = Modifier.padding(12.dp).heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (isLoadingItems) LoadingRow()
        if (systemLists.isNotEmpty()) {
            SectionCaption(stringResource(Res.string.ai_recommendations_composer_section_system))
            systemLists.forEach { ListSourceRow(it, it.id == selectedSourceId, onSelectSource) }
        }
        if (customLists.isNotEmpty()) {
            CustomListsSection(
                showFilter = customLists.size >= CUSTOM_FILTER_THRESHOLD,
                filterQuery = filterQuery,
                onFilterChange = { filterQuery = it },
                sources = filteredCustom,
                selectedSourceId = selectedSourceId,
                onSelectSource = onSelectSource
            )
        }
    }
}

@Composable
private fun CustomListsSection(
    showFilter: Boolean,
    filterQuery: String,
    onFilterChange: (String) -> Unit,
    sources: List<AiInputSourceDto>,
    selectedSourceId: String?,
    onSelectSource: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionCaption(stringResource(Res.string.ai_recommendations_composer_section_custom))
        if (showFilter) {
            AvalonTextField(
                value = filterQuery,
                onValueChange = onFilterChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = stringResource(Res.string.ai_recommendations_composer_lists_filter_placeholder),
                leadingIcon = {
                    AvalonIcon(
                        imageVector = Lucide.Search,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = AvalonTheme.colors.textMuted
                    )
                }
            )
        }
        sources.forEach { source ->
            ListSourceRow(source, source.id == selectedSourceId, onSelectSource)
        }
    }
}

@Composable
private fun SectionCaption(text: String) {
    AvalonText(
        text = text,
        style = AvalonTheme.typography.microCaption,
        color = AvalonTheme.colors.textMuted,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

@Composable
private fun ListSourceRow(
    source: AiInputSourceDto,
    isSelected: Boolean,
    onSelectSource: (String) -> Unit
) {
    val colors = AvalonTheme.colors
    AvalonSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = AvalonTheme.shapes.control,
        color = if (isSelected) colors.bgElevated else colors.bgOverlay,
        hoverColor = colors.bgElevatedHover,
        pressedColor = colors.bgElevatedPressed,
        onClick = { onSelectSource(source.id) },
        role = AvalonInteractiveRole.Row
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ListSourceLabel(source = source, isSelected = isSelected, modifier = Modifier.weight(1f))
            AvalonText(
                text = source.itemCount.toString(),
                style = AvalonTheme.typography.metadata,
                color = colors.textMuted
            )
        }
    }
}

@Composable
private fun ListSourceLabel(source: AiInputSourceDto, isSelected: Boolean, modifier: Modifier = Modifier) {
    val colors = AvalonTheme.colors
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonIcon(
            imageVector = if (isSelected) Lucide.Check else Lucide.List,
            contentDescription = null,
            modifier = Modifier.size(15.dp),
            tint = if (isSelected) colors.statusLive else colors.textSecondary
        )
        AvalonText(text = source.localizedTitle(), style = AvalonTheme.typography.uiLabel, color = colors.textPrimary)
    }
}

@Composable
private fun EmptyListsMessage() {
    Box(modifier = Modifier.padding(16.dp)) {
        AvalonText(
            text = stringResource(Res.string.ai_recommendations_composer_no_nonempty_lists),
            style = AvalonTheme.typography.bodyMedium,
            color = AvalonTheme.colors.textSecondary
        )
    }
}

@Composable
private fun LoadingRow() {
    Row(
        modifier = Modifier.padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonCircularProgressIndicator(
            modifier = Modifier.size(14.dp),
            strokeWidth = 2.dp,
            color = AvalonTheme.colors.textSecondary
        )
        AvalonText(
            text = stringResource(Res.string.ai_recommendations_composer_section_system),
            style = AvalonTheme.typography.metadata,
            color = AvalonTheme.colors.textMuted
        )
    }
}
