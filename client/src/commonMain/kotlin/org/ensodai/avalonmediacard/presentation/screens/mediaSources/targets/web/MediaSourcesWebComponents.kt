package org.ensodai.avalonmediacard.presentation.screens.mediaSources.targets.web

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.common_close
import avalonmediacard.client.generated.resources.details_sources_add_torrent
import avalonmediacard.client.generated.resources.details_sources_all
import avalonmediacard.client.generated.resources.details_sources_not_found
import avalonmediacard.client.generated.resources.details_sources_refresh
import avalonmediacard.client.generated.resources.details_sources_select
import avalonmediacard.client.generated.resources.details_sources_torrents
import com.composables.icons.lucide.FileUp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MonitorPlay
import com.composables.icons.lucide.RotateCw
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonIconButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonSegmentedControl
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.shimmerEffect
import org.ensodai.avalonmediacard.presentation.core.SduiSlot
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.horizontalScrollWithMouseAndTouch
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.action.MediaSourcesActions
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.components.MediaSourceItemCard
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.SourceSubFilter
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.viewState.MediaSourcesViewState
import org.jetbrains.compose.resources.stringResource

private const val WEB_SHIMMER_ITEM_COUNT = 4
private const val WEB_WHEEL_SPEED_MULTIPLIER = 0.35f

@Composable
internal fun WebSourcesHeader(
    state: MediaSourcesViewState,
    actions: MediaSourcesActions,
    isTouch: Boolean,
    isEmbedded: Boolean
) {
    val headerModifier = if (isEmbedded) {
        Modifier.fillMaxWidth().padding(bottom = 12.dp)
    } else {
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp)
    }
    Row(
        modifier = headerModifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        WebSourcesHeaderTitle(isEmbedded = isEmbedded)
        WebHeaderActionButtons(
            isAddTorrentMode = state.isAddTorrentMode,
            isTouch = isTouch,
            isEmbedded = isEmbedded,
            actions = actions
        )
    }
}

@Composable
private fun WebSourcesHeaderTitle(isEmbedded: Boolean) {
    val colors = AvalonTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (!isEmbedded) {
            AvalonIcon(
                Lucide.MonitorPlay,
                contentDescription = null,
                tint = colors.textPrimary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
        }
        val titleStyle = if (isEmbedded) {
            AvalonTheme.typography.sectionTitle
        } else {
            AvalonTheme.typography.titleMedium
        }
        AvalonText(
            text = stringResource(Res.string.details_sources_select),
            style = titleStyle,
            color = colors.textPrimary
        )
    }
}

@Composable
private fun WebHeaderActionButtons(
    isAddTorrentMode: Boolean,
    isTouch: Boolean,
    isEmbedded: Boolean,
    actions: MediaSourcesActions
) {
    val btnSize = if (isTouch) AvalonButtonSize.Standard else AvalonButtonSize.Compact
    val addTorrentVariant = if (isAddTorrentMode) {
        AvalonButtonVariant.Primary
    } else {
        AvalonButtonVariant.Secondary
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AvalonIconButton(
            onClick = actions.onToggleAddTorrent,
            contentDescription = stringResource(Res.string.details_sources_add_torrent),
            variant = addTorrentVariant,
            size = btnSize
        ) { AvalonIcon(Lucide.FileUp, contentDescription = null) }
        AvalonIconButton(
            onClick = actions.onRefresh,
            contentDescription = stringResource(Res.string.details_sources_refresh),
            variant = AvalonButtonVariant.Secondary,
            size = btnSize
        ) { AvalonIcon(Lucide.RotateCw, contentDescription = null) }
        if (!isEmbedded) {
            AvalonIconButton(
                onClick = actions.onClose,
                contentDescription = stringResource(Res.string.common_close),
                variant = AvalonButtonVariant.Secondary,
                size = btnSize
            ) { AvalonIcon(Lucide.X, contentDescription = null) }
        }
    }
}

@Composable
internal fun WebProviderTabsRow(
    state: MediaSourcesViewState,
    horizontalPadding: Dp,
    onSelectTab: (Int) -> Unit
) {
    val torrentsLabel = stringResource(Res.string.details_sources_torrents)
    val selectedSlot = state.visibleSlots.getOrNull(state.selectedTabIndex) ?: state.visibleSlots.first()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonSegmentedControl(
            items = state.visibleSlots,
            selectedItem = selectedSlot,
            isCompact = true,
            onItemSelected = { slot ->
                val idx = state.visibleSlots.indexOf(slot)
                if (idx >= 0) onSelectTab(idx)
            },
            itemLabel = { slot -> WebProviderTabLabel(slot = slot, torrentsLabel = torrentsLabel) }
        )
    }
}

@Composable
private fun WebProviderTabLabel(
    slot: SduiSlot<SlotData.MediaSources>,
    torrentsLabel: String
) {
    val colors = AvalonTheme.colors
    val defaultName = if (slot.nodeId.contains("torrserver", ignoreCase = true)) {
        torrentsLabel
    } else {
        slot.nodeId.replaceFirstChar { it.uppercase() }
    }
    val providerTitle = slot.state.data?.providerTitle ?: defaultName
    val isSlotLoading = slot.state.isLoading || slot.state.isInitialLoading
    val count = slot.state.data?.sources?.size ?: 0

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AvalonText(
            text = providerTitle,
            style = AvalonTheme.typography.uiLabel,
            fontSize = 13.sp,
            modifier = Modifier.alignByBaseline()
        )
        if (isSlotLoading) {
            AvalonCircularProgressIndicator(
                modifier = Modifier.size(12.dp),
                color = colors.textSecondary,
                strokeWidth = 1.5.dp
            )
        } else if (count > 0) {
            AvalonText(
                text = count.toString(),
                style = AvalonTheme.typography.monoTech,
                color = colors.textSecondary,
                modifier = Modifier.alignByBaseline()
            )
        }
    }
}

@Composable
internal fun WebSubFiltersRow(
    state: MediaSourcesViewState,
    horizontalPadding: Dp,
    onSelectSubFilter: (SourceSubFilter?) -> Unit
) {
    val allFilterLabel = stringResource(Res.string.details_sources_all)
    val subFilterItems: List<SourceSubFilter?> = listOf(null) + state.subFilters
    val subFiltersScrollState = rememberLazyListState()
    LazyRow(
        state = subFiltersScrollState,
        contentPadding = PaddingValues(horizontal = horizontalPadding),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .horizontalScrollWithMouseAndTouch(
                subFiltersScrollState,
                wheelSpeedMultiplier = WEB_WHEEL_SPEED_MULTIPLIER
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(key = "subfilters_pill") {
            AvalonSegmentedControl(
                items = subFilterItems,
                selectedItem = state.selectedSubFilter,
                isCompact = true,
                onItemSelected = onSelectSubFilter,
                itemLabel = { filter ->
                    val title = filter?.title ?: allFilterLabel
                    val count = filter?.count ?: state.currentSources.size
                    WebSubFilterLabel(title = title, count = count)
                }
            )
        }
    }
}

@Composable
private fun WebSubFilterLabel(title: String, count: Int) {
    val colors = AvalonTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AvalonText(
            text = title,
            style = AvalonTheme.typography.uiLabel,
            fontSize = 12.sp,
            modifier = Modifier.alignByBaseline()
        )
        if (count > 0) {
            AvalonText(
                text = count.toString(),
                style = AvalonTheme.typography.monoTech,
                color = colors.textSecondary,
                modifier = Modifier.alignByBaseline()
            )
        }
    }
}

@Composable
internal fun WebSourcesListContent(
    state: MediaSourcesViewState,
    actions: MediaSourcesActions,
    horizontalPadding: Dp
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 360.dp, max = 500.dp)
    ) {
        when {
            state.isCurrentLoading && state.currentSources.isEmpty() -> {
                WebSourcesLoadingSkeleton(horizontalPadding = horizontalPadding)
            }
            state.currentSources.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    AvalonText(
                        text = stringResource(Res.string.details_sources_not_found),
                        style = AvalonTheme.typography.titleMedium,
                        color = AvalonTheme.colors.textSecondary
                    )
                }
            }
            else -> WebSourcesLazyList(
                state = state,
                actions = actions,
                horizontalPadding = horizontalPadding
            )
        }
    }
}

@Composable
private fun WebSourcesLazyList(
    state: MediaSourcesViewState,
    actions: MediaSourcesActions,
    horizontalPadding: Dp
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = horizontalPadding, end = horizontalPadding, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(
            state.displayItems,
            key = { it.id.ifBlank { "${it.stream.url}_${it.stream.title}_${it.hashCode()}" } }
        ) { item ->
            MediaSourceItemCard(
                item = item,
                state = state,
                isTv = false,
                onClick = { actions.onItemClick(item) }
            )
        }
    }
}

@Composable
private fun WebSourcesLoadingSkeleton(horizontalPadding: Dp) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = horizontalPadding, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(WEB_SHIMMER_ITEM_COUNT) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .clip(shapes.media)
                    .background(colors.bgSurface)
                    .shimmerEffect()
            )
        }
    }
}
