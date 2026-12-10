package org.ensodai.avalonmediacard.presentation.screens.watchRooms.targets.web

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.watch_rooms_history_empty
import avalonmediacard.client.generated.resources.watch_rooms_history_title
import org.ensodai.avalonmediacard.contract.model.WatchRoomSummaryDto
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.watchRooms.action.WatchRoomsActions
import org.ensodai.avalonmediacard.presentation.screens.watchRooms.components.WatchRoomSummaryCard
import org.ensodai.avalonmediacard.presentation.screens.watchRooms.components.WatchRoomSummaryCardSkeleton
import org.ensodai.avalonmediacard.presentation.screens.watchRooms.components.WatchRoomsHeader
import org.ensodai.avalonmediacard.presentation.screens.watchRooms.viewState.WatchRoomsViewState
import org.jetbrains.compose.resources.stringResource

private const val DEFAULT_WEB_SKELETON_COUNT = 4

@Composable
fun WatchRoomsLayoutWeb(
    state: WatchRoomsViewState,
    actions: WatchRoomsActions,
    onRoomClick: (WatchRoomSummaryDto) -> Unit,
    modifier: Modifier = Modifier,
    expectedItemsCount: Int? = null
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 24.dp)
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 340.dp),
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                WatchRoomsHeader(onJoinByPin = actions.onOpenConnectModal)
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                WatchRoomsWebSectionHeader(
                    roomsCount = state.rooms.size,
                    isLoading = state.isLoading
                )
            }
            watchRoomsWebItems(
                state = state,
                expectedItemsCount = expectedItemsCount,
                onRoomClick = onRoomClick
            )
        }
    }
}

private fun LazyGridScope.watchRoomsWebItems(
    state: WatchRoomsViewState,
    expectedItemsCount: Int?,
    onRoomClick: (WatchRoomSummaryDto) -> Unit
) {
    when {
        state.isLoading && state.rooms.isEmpty() -> {
            val skeletonCount = (expectedItemsCount ?: DEFAULT_WEB_SKELETON_COUNT).coerceAtLeast(1)
            items(skeletonCount) { WatchRoomSummaryCardSkeleton() }
        }
        state.rooms.isEmpty() -> {
            item(span = { GridItemSpan(maxLineSpan) }) { WatchRoomsWebEmptyState() }
        }
        else -> {
            items(state.rooms, key = { it.id.toString() }) { room ->
                WatchRoomSummaryCard(room = room, onClick = { onRoomClick(room) })
            }
        }
    }
}

@Composable
private fun WatchRoomsWebSectionHeader(roomsCount: Int, isLoading: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvalonText(
                text = stringResource(Res.string.watch_rooms_history_title),
                style = AvalonTheme.typography.sectionTitle,
                color = AvalonTheme.colors.textPrimary
            )
            if (roomsCount > 0) {
                AvalonText(
                    text = "$roomsCount",
                    style = AvalonTheme.typography.metadata,
                    color = AvalonTheme.colors.textMuted
                )
            }
        }
        if (isLoading) {
            AvalonCircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = AvalonTheme.colors.accentPrimary
            )
        }
    }
}

@Composable
private fun WatchRoomsWebEmptyState() {
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        AvalonText(
            text = stringResource(Res.string.watch_rooms_history_empty),
            style = AvalonTheme.typography.bodySynopsis,
            color = AvalonTheme.colors.textSecondary
        )
    }
}

