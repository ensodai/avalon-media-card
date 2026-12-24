package org.ensodai.avalonmediacard.presentation.screens.mediaSources.targets.tv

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.common_close
import avalonmediacard.client.generated.resources.details_sources_add_torrent
import avalonmediacard.client.generated.resources.details_sources_all
import avalonmediacard.client.generated.resources.details_sources_not_found
import avalonmediacard.client.generated.resources.details_sources_refresh
import avalonmediacard.client.generated.resources.details_sources_torrents
import com.composables.icons.lucide.FileUp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RotateCw
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.shimmerEffect
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.horizontalScrollWithMouseAndTouch
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.action.MediaSourcesActions
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.components.MediaSourceItemCard
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.components.SourceTab
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.components.SubFilterChip
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.viewState.MediaSourcesViewState
import org.jetbrains.compose.resources.stringResource

private const val TV_SHIMMER_ITEM_COUNT = 4
private const val TV_WHEEL_SPEED_MULTIPLIER = 0.35f

@Composable
internal fun TvSourcesToolbar(
    state: MediaSourcesViewState,
    actions: MediaSourcesActions,
    horizontalPadding: Dp
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = horizontalPadding, end = horizontalPadding, top = 24.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TvCircleActionButton(
                icon = Lucide.X,
                contentDescription = stringResource(Res.string.common_close),
                onClick = actions.onClose
            )
            TvCircleActionButton(
                icon = Lucide.RotateCw,
                contentDescription = stringResource(Res.string.details_sources_refresh),
                onClick = actions.onRefresh
            )
            TvCircleActionButton(
                icon = Lucide.FileUp,
                contentDescription = stringResource(Res.string.details_sources_add_torrent),
                onClick = actions.onToggleAddTorrent
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        TvProviderTabsRow(
            state = state,
            onSelectTab = actions.onSelectTab,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
internal fun TvCircleActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .avalonInteractive(role = AvalonInteractiveRole.Control, shape = CircleShape, onClick = onClick)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.06f)),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            icon,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = 0.8f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun TvProviderTabsRow(
    state: MediaSourcesViewState,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val providerTabsScrollState = rememberLazyListState()
    val torrentsLabel = stringResource(Res.string.details_sources_torrents)

    LaunchedEffect(state.selectedTabIndex) {
        if (state.selectedTabIndex in state.visibleSlots.indices) {
            providerTabsScrollState.animateScrollToItem(state.selectedTabIndex)
        }
    }

    LazyRow(
        state = providerTabsScrollState,
        modifier = modifier.horizontalScrollWithMouseAndTouch(
            providerTabsScrollState,
            wheelSpeedMultiplier = TV_WHEEL_SPEED_MULTIPLIER
        ),
        contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        itemsIndexed(state.visibleSlots, key = { _, slot -> slot.nodeId }) { index, slot ->
            val isTorrentsSlot = slot.nodeId.contains("torrserver", ignoreCase = true) ||
                slot.nodeId.contains("jackett", ignoreCase = true) ||
                slot.nodeId.contains("prowlarr", ignoreCase = true)
            val providerTitle = if (isTorrentsSlot) {
                torrentsLabel
            } else {
                slot.state.data?.providerTitle ?: slot.nodeId.replace("-plugin", "")
            }
            val isSlotLoading = slot.state.isLoading || slot.state.isInitialLoading
            SourceTab(
                text = providerTitle,
                count = slot.state.data?.sources?.size ?: 0,
                isLoading = isSlotLoading,
                isSelected = state.selectedTabIndex == index,
                isTv = true,
                onClick = { onSelectTab(index) }
            )
        }
    }
}

@Composable
internal fun TvSubFiltersRow(
    state: MediaSourcesViewState,
    actions: MediaSourcesActions,
    horizontalPadding: Dp
) {
    val allFilterLabel = stringResource(Res.string.details_sources_all)
    val subFiltersScrollState = rememberLazyListState()
    val sidePadding = (horizontalPadding - 4.dp).coerceAtLeast(0.dp)

    LazyRow(
        state = subFiltersScrollState,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = sidePadding, end = sidePadding, bottom = 12.dp)
            .horizontalScrollWithMouseAndTouch(
                subFiltersScrollState,
                wheelSpeedMultiplier = TV_WHEEL_SPEED_MULTIPLIER
            ),
        contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "subfilter_all") {
            SubFilterChip(
                label = allFilterLabel,
                count = state.currentSources.size,
                isSelected = state.selectedSubFilter == null,
                isTv = true,
                onClick = { actions.onSelectSubFilter(null) }
            )
        }
        items(state.subFilters, key = { it.id }) { filter ->
            SubFilterChip(
                label = filter.title,
                count = filter.count,
                isSelected = state.selectedSubFilter?.id == filter.id,
                isTv = true,
                onClick = { actions.onSelectSubFilter(filter) }
            )
        }
    }
}

@Composable
internal fun TvSourcesListContent(
    state: MediaSourcesViewState,
    actions: MediaSourcesActions,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxWidth()) {
        when {
            state.isCurrentLoading && state.currentSources.isEmpty() -> {
                TvSourcesLoadingSkeleton(horizontalPadding = horizontalPadding)
            }
            state.currentSources.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    AvalonText(
                        text = stringResource(Res.string.details_sources_not_found),
                        color = Color.White.copy(alpha = 0.5f),
                        style = AvalonTheme.typography.uiLabel
                    )
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = horizontalPadding, end = horizontalPadding, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        state.displayItems,
                        key = { it.id.ifBlank { "${it.stream.url}_${it.stream.title}_${it.hashCode()}" } }
                    ) { item ->
                        MediaSourceItemCard(
                            item = item,
                            state = state,
                            isTv = true,
                            onClick = { actions.onItemClick(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TvSourcesLoadingSkeleton(horizontalPadding: Dp) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = horizontalPadding, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(TV_SHIMMER_ITEM_COUNT) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .clip(AvalonTheme.shapes.media)
                    .background(Color.White.copy(alpha = 0.03f))
                    .shimmerEffect()
            )
        }
    }
}
