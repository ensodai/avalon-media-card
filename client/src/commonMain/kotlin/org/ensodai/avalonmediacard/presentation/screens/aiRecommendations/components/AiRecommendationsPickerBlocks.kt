package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_btn_clear
import avalonmediacard.client.generated.resources.ai_recommendations_clear_search
import avalonmediacard.client.generated.resources.ai_recommendations_remove_item
import avalonmediacard.client.generated.resources.ai_recommendations_selected_count_fmt
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.X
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
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.toMediaTypeLabelRes
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.horizontalScrollWithMouseAndTouch
import org.jetbrains.compose.resources.stringResource

private const val SELECTED_POSTER_WIDTH_DP = 118
private const val RESULT_POSTER_WIDTH_DP = 34
private const val SEARCH_FIELD_HEIGHT_DP = 48
private const val TRAILING_SLOT_SIZE_DP = 28
private const val POSTER_ASPECT = 2f / 3f
private const val REMOVE_BADGE_ALPHA = 0.72f
private const val RESULTS_MAX_HEIGHT_DP = 320

@Composable
internal fun ManualPickerBlock(
    query: String,
    placeholder: String,
    isSearching: Boolean,
    searchResults: List<AiRecommendationInputItemDto>,
    selectedItems: List<AiRecommendationInputItemDto>,
    onQueryChange: (String) -> Unit,
    onToggleItem: (AiRecommendationInputItemDto) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SearchMediaTextField(query, placeholder, isSearching, onQueryChange)
        if (searchResults.isNotEmpty()) {
            SearchResultsDropdown(searchResults, selectedItems, onToggleItem)
        }
    }
}

@Composable
internal fun SearchMediaTextField(
    query: String,
    placeholder: String,
    isSearching: Boolean,
    onQueryChange: (String) -> Unit
) {
    val colors = AvalonTheme.colors
    AvalonTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth().height(SEARCH_FIELD_HEIGHT_DP.dp),
        placeholder = placeholder,
        leadingIcon = { AvalonIcon(Lucide.Search, null, modifier = Modifier.size(16.dp), tint = colors.textSecondary) },
        trailingIcon = { SearchFieldTrailingIcon(isSearching, query.isNotEmpty()) { onQueryChange("") } }
    )
}

@Composable
private fun SearchFieldTrailingIcon(isSearching: Boolean, hasQuery: Boolean, onClear: () -> Unit) {
    val colors = AvalonTheme.colors
    Box(modifier = Modifier.size(TRAILING_SLOT_SIZE_DP.dp), contentAlignment = Alignment.Center) {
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
                AvalonIcon(Lucide.X, null, modifier = Modifier.size(14.dp), tint = colors.textSecondary)
            }
        }
    }
}

@Composable
internal fun SearchResultsDropdown(
    searchResults: List<AiRecommendationInputItemDto>,
    selectedItems: List<AiRecommendationInputItemDto>,
    onToggleItem: (AiRecommendationInputItemDto) -> Unit
) {
    val colors = AvalonTheme.colors
    AvalonSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = AvalonTheme.shapes.container,
        color = colors.bgOverlay,
        border = BorderStroke(1.dp, colors.borderOverlay)
    ) {
        Column(
            modifier = Modifier
                .padding(8.dp)
                .heightIn(max = RESULTS_MAX_HEIGHT_DP.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            searchResults.forEach { item ->
                val isSelected = selectedItems.any { it.mediaId == item.mediaId && it.mediaType == item.mediaType }
                SearchResultPosterRow(item = item, isSelected = isSelected, onClick = { onToggleItem(item) })
            }
        }
    }
}

@Composable
private fun SearchResultPosterRow(item: AiRecommendationInputItemDto, isSelected: Boolean, onClick: () -> Unit) {
    val colors = AvalonTheme.colors
    AvalonSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = AvalonTheme.shapes.control,
        color = if (isSelected) colors.bgElevated else colors.bgOverlay,
        hoverColor = colors.bgElevatedHover,
        pressedColor = colors.bgElevatedPressed,
        onClick = onClick,
        role = AvalonInteractiveRole.Row
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ShimmerImage(
                model = resolveAiPosterProxyUrl(item.posterPath, AiPosterSize.SMALL),
                contentDescription = item.title,
                modifier = Modifier
                    .width(RESULT_POSTER_WIDTH_DP.dp)
                    .aspectRatio(POSTER_ASPECT)
                    .clip(AvalonTheme.shapes.micro)
                    .background(colors.bgSurface),
                contentScale = ContentScale.Crop
            )
            SearchResultTextMeta(item = item, modifier = Modifier.weight(1f))
            AvalonIcon(
                imageVector = if (isSelected) Lucide.Check else Lucide.Plus,
                contentDescription = null, modifier = Modifier.size(16.dp),
                tint = if (isSelected) colors.statusLive else colors.textSecondary
            )
        }
    }
}

@Composable
private fun SearchResultTextMeta(item: AiRecommendationInputItemDto, modifier: Modifier = Modifier) {
    val colors = AvalonTheme.colors
    val meta = listOfNotNull(
        item.releaseYear?.toString(),
        stringResource(item.mediaType.toMediaTypeLabelRes())
    ).joinToString(" · ")
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        AvalonText(item.title, style = AvalonTheme.typography.uiLabel, color = colors.textPrimary, maxLines = 1)
        AvalonText(meta, style = AvalonTheme.typography.metadata, color = colors.textMuted, maxLines = 1)
    }
}

@Composable
internal fun SelectedItemsSection(
    items: List<AiRecommendationInputItemDto>,
    onRemove: (AiRecommendationInputItemDto) -> Unit,
    onClear: () -> Unit,
    horizontalPadding: PaddingValues = PaddingValues()
) {
    val colors = AvalonTheme.colors
    val listState = rememberLazyListState()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontalPadding),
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
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth().horizontalScrollWithMouseAndTouch(listState),
            contentPadding = horizontalPadding,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items = items, key = { "${it.mediaType.name}_${it.mediaId}" }) { item ->
                SelectedItemPoster(item = item, onClick = { onRemove(item) })
            }
        }
    }
}

@Composable
private fun SelectedItemPoster(item: AiRecommendationInputItemDto, onClick: () -> Unit) {
    val colors = AvalonTheme.colors
    val model = resolveAiPosterProxyUrl(item.posterPath, AiPosterSize.MEDIUM)
    AvalonSurface(
        modifier = Modifier.width(SELECTED_POSTER_WIDTH_DP.dp),
        shape = AvalonTheme.shapes.media,
        color = colors.bgCanvas,
        hoverColor = colors.bgSurface,
        pressedColor = colors.bgElevated,
        onClick = onClick,
        role = AvalonInteractiveRole.Card
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SelectedPosterFrame(model = model, title = item.title)
            AvalonText(
                text = item.title,
                style = AvalonTheme.typography.metadata,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun SelectedPosterFrame(model: String?, title: String) {
    val colors = AvalonTheme.colors
    Box(
        modifier = Modifier
            .width(SELECTED_POSTER_WIDTH_DP.dp)
            .aspectRatio(POSTER_ASPECT)
            .clip(AvalonTheme.shapes.media)
            .border(BorderStroke(1.dp, colors.mediaHairline), AvalonTheme.shapes.media)
            .background(colors.bgElevated)
    ) {
        if (model != null) {
            ShimmerImage(model, title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            AvalonText(
                title, style = AvalonTheme.typography.microCaption, color = colors.textSecondary,
                maxLines = 3, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.Center).padding(8.dp)
            )
        }
        SelectedPosterRemoveBadge(modifier = Modifier.align(Alignment.TopEnd))
    }
}

@Composable
private fun SelectedPosterRemoveBadge(modifier: Modifier = Modifier) {
    val colors = AvalonTheme.colors
    Box(
        modifier = modifier
            .padding(5.dp)
            .size(20.dp)
            .clip(AvalonTheme.shapes.circle)
            .background(colors.bgPureCinema.copy(alpha = REMOVE_BADGE_ALPHA)),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = Lucide.X,
            contentDescription = stringResource(Res.string.ai_recommendations_remove_item),
            modifier = Modifier.size(12.dp),
            tint = colors.textPrimary
        )
    }
}
