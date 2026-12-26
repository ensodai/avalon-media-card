package org.ensodai.avalonmediacard.presentation.screens.watchRooms.targets.tv

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.watch_rooms_history_empty
import avalonmediacard.client.generated.resources.watch_rooms_history_title
import kotlinx.coroutines.delay
import org.ensodai.avalonmediacard.contract.model.WatchRoomSummaryDto
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.watchRooms.action.WatchRoomsActions
import org.ensodai.avalonmediacard.presentation.screens.watchRooms.components.WatchRoomSummaryCard
import org.ensodai.avalonmediacard.presentation.screens.watchRooms.components.WatchRoomSummaryCardSkeleton
import org.ensodai.avalonmediacard.presentation.screens.watchRooms.components.WatchRoomsHeader
import org.ensodai.avalonmediacard.presentation.screens.watchRooms.viewState.WatchRoomsViewState
import org.jetbrains.compose.resources.stringResource
import kotlin.uuid.Uuid

private const val FOCUS_RETRY_DELAY_MS = 50L
private const val TV_GRID_COLUMNS = 2
private const val DEFAULT_SKELETON_COUNT = 4
private const val EMPTY_TEXT_ALPHA = 0.5f
private const val FIRST_ROW_TOP_FRACTION = 0.26f
private const val DEFAULT_MIN_TOP_PX = 8f
private const val BOTTOM_THRESHOLD_FRACTION = 0.90f

/**
 * ТВ-лейаут экрана комнат совместного просмотра:
 * - Шапка скроллится вместе с контентом экрана в единой ленте
 * - 2-колоночная сетка под пропорции 16:9
 * - Мягкий BringIntoViewSpec для шапки и нижних рядов.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
fun WatchRoomsLayoutTv(
    state: WatchRoomsViewState,
    actions: WatchRoomsActions,
    onRoomClick: (WatchRoomSummaryDto) -> Unit,
    modifier: Modifier = Modifier,
    isPlayerOpen: Boolean = false,
    expectedItemsCount: Int? = null
) {
    val restoreFocusRequester = remember { FocusRequester() }
    val headerButtonFocusRequester = remember { FocusRequester() }
    var focusedIndex by remember { mutableStateOf<Int?>(null) }
    var lastFocusedRoomId by remember { mutableStateOf<Uuid?>(null) }
    val fallbackRequester =
        if (focusedIndex == -1 || state.rooms.isEmpty()) headerButtonFocusRequester else restoreFocusRequester

    WatchRoomsTvFocusEffect(state.rooms.size, isPlayerOpen, fallbackRequester)
    val tvBringIntoViewSpec = rememberTvBringIntoViewSpec { focusedIndex }

    CompositionLocalProvider(LocalBringIntoViewSpec provides tvBringIntoViewSpec) {
        WatchRoomsTvGrid(
            state = state,
            actions = actions,
            focusConfig = WatchRoomsTvFocusConfig(fallbackRequester, headerButtonFocusRequester, restoreFocusRequester),
            lastFocusedRoomId = lastFocusedRoomId,
            expectedItemsCount = expectedItemsCount,
            onRoomClick = onRoomClick,
            onHeaderFocus = { focusedIndex = -1 },
            onRoomFocused = { idx, id ->
                focusedIndex = idx
                lastFocusedRoomId = id
            },
            modifier = modifier
        )
    }
}

private data class WatchRoomsTvFocusConfig(
    val fallbackRequester: FocusRequester,
    val headerButtonFocusRequester: FocusRequester,
    val restoreFocusRequester: FocusRequester
)

@Composable
private fun WatchRoomsTvFocusEffect(
    roomsSize: Int,
    isPlayerOpen: Boolean,
    targetRequester: FocusRequester
) {
    LaunchedEffect(roomsSize, isPlayerOpen) {
        if (!isPlayerOpen && !targetRequester.safeRequestFocus()) {
            delay(FOCUS_RETRY_DELAY_MS)
            targetRequester.safeRequestFocus().let { }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun rememberTvBringIntoViewSpec(focusedIndexProvider: () -> Int?): BringIntoViewSpec =
    remember {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(
                offset: Float,
                size: Float,
                containerSize: Float
            ): Float {
                val isFirstRow = (focusedIndexProvider() ?: 0) < TV_GRID_COLUMNS
                val minTop = if (isFirstRow) containerSize * FIRST_ROW_TOP_FRACTION else DEFAULT_MIN_TOP_PX
                val bottomThreshold = containerSize * BOTTOM_THRESHOLD_FRACTION
                return when {
                    offset >= minTop && (offset + size) <= bottomThreshold -> 0f
                    offset < minTop -> offset - minTop
                    else -> (offset + size) - bottomThreshold
                }
            }
        }
    }

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun WatchRoomsTvGrid(
    state: WatchRoomsViewState,
    actions: WatchRoomsActions,
    focusConfig: WatchRoomsTvFocusConfig,
    lastFocusedRoomId: Uuid?,
    expectedItemsCount: Int?,
    onHeaderFocus: () -> Unit,
    onRoomFocused: (Int, Uuid) -> Unit,
    onRoomClick: (WatchRoomSummaryDto) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(TV_GRID_COLUMNS),
        modifier = modifier.fillMaxSize().focusRestorer(focusConfig.fallbackRequester).focusGroup(),
        contentPadding = PaddingValues(start = 32.dp, end = 32.dp, top = 8.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            WatchRoomsHeader(
                onJoinByPin = actions.onOpenConnectModal,
                buttonFocusRequester = focusConfig.headerButtonFocusRequester,
                modifier = Modifier.onFocusChanged { if (it.hasFocus) onHeaderFocus() }
            )
        }
        item(span = { GridItemSpan(maxLineSpan) }) { WatchRoomsTvSectionHeader(isLoading = state.isLoading) }
        watchRoomsTvItems(
            state = state,
            expectedItemsCount = expectedItemsCount,
            lastFocusedRoomId = lastFocusedRoomId,
            restoreFocusRequester = focusConfig.restoreFocusRequester,
            onRoomFocused = onRoomFocused,
            onRoomClick = onRoomClick
        )
    }
}

private fun LazyGridScope.watchRoomsTvItems(
    state: WatchRoomsViewState,
    expectedItemsCount: Int?,
    lastFocusedRoomId: Uuid?,
    restoreFocusRequester: FocusRequester,
    onRoomFocused: (Int, Uuid) -> Unit,
    onRoomClick: (WatchRoomSummaryDto) -> Unit
) {
    when {
        state.isLoading && state.rooms.isEmpty() -> {
            val skeletonCount = (expectedItemsCount ?: DEFAULT_SKELETON_COUNT).coerceAtLeast(1)
            items(skeletonCount) { WatchRoomSummaryCardSkeleton() }
        }
        state.rooms.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) { WatchRoomsTvEmptyState() }
        else -> watchRoomsCardItems(
            rooms = state.rooms,
            lastFocusedRoomId = lastFocusedRoomId,
            restoreFocusRequester = restoreFocusRequester,
            onRoomFocused = onRoomFocused,
            onRoomClick = onRoomClick
        )
    }
}

private fun LazyGridScope.watchRoomsCardItems(
    rooms: List<WatchRoomSummaryDto>,
    lastFocusedRoomId: Uuid?,
    restoreFocusRequester: FocusRequester,
    onRoomFocused: (Int, Uuid) -> Unit,
    onRoomClick: (WatchRoomSummaryDto) -> Unit
) {
    itemsIndexed(rooms, key = { _, room -> room.id.toString() }) { index, room ->
        val isTargetForFocus = lastFocusedRoomId?.let { room.id.value == it } ?: (index == 0)
        val focusModifier = if (isTargetForFocus) Modifier.focusRequester(restoreFocusRequester) else Modifier
        WatchRoomSummaryCard(
            room = room,
            onClick = {
                onRoomFocused(index, room.id.value)
                onRoomClick(room)
            },
            modifier = focusModifier.onFocusChanged {
                if (it.hasFocus) onRoomFocused(index, room.id.value)
            }
        )
    }
}

@Composable
private fun WatchRoomsTvSectionHeader(isLoading: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = stringResource(Res.string.watch_rooms_history_title),
            style = AvalonTheme.typography.sectionTitle,
            color = AvalonTheme.colors.textPrimary
        )
        if (isLoading) {
            AvalonCircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = AvalonTheme.colors.accentPrimary
            )
        }
    }
}

@Composable
private fun WatchRoomsTvEmptyState() {
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        AvalonText(
            text = stringResource(Res.string.watch_rooms_history_empty),
            style = AvalonTheme.typography.bodySynopsis,
            color = AvalonTheme.colors.onBackground.copy(alpha = EMPTY_TEXT_ALPHA)
        )
    }
}

