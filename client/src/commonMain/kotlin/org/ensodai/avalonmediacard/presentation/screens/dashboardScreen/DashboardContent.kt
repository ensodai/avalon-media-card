package org.ensodai.avalonmediacard.presentation.screens.dashboardScreen

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.contract.model.ClickstreamContext
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.MovieCarousel
import org.ensodai.avalonmediacard.presentation.components.OnboardingBannerWidget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.initialFocus
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.logFocus
import org.ensodai.avalonmediacard.presentation.screens.dashboardScreen.component.BackdropsCarouselWidget
import org.ensodai.avalonmediacard.presentation.screens.dashboardScreen.component.ExplorationWidget
import org.ensodai.avalonmediacard.presentation.screens.dashboardScreen.component.HeroBannerWidget
import org.ensodai.avalonmediacard.presentation.screens.dashboardScreen.viewState.DashboardViewState
import org.ensodai.avalonmediacard.presentation.screens.dashboardScreen.viewState.FeedItem
import org.ensodai.avalonmediacard.presentation.screens.dashboardScreen.viewState.isReadyForInteraction
import org.ensodai.avalonmediacard.presentation.telemetry.TrackScrollDepth

private const val CONTENT_BOTTOM_PADDING_DP = 40
private const val ITEM_BOTTOM_PADDING_DP = 32
private const val BANNER_HORIZONTAL_PADDING_DP = 32

@Suppress("UnusedParameter")
@Composable
fun DashboardContent(
    title: String,
    state: DashboardViewState,
    onAction: (Action) -> Unit
) {
    val listState = rememberLazyListState()
    val listFocusRequester = remember { FocusRequester() }
    val firstReadyIndex = remember(state.feedItems) {
        state.feedItems.indexOfFirst { it.isReadyForInteraction() }
    }

    TrackScrollDepth(lazyListState = listState, context = ClickstreamContext.HOME_PAGE)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AvalonTheme.colors.bgCanvas)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 0.dp, bottom = CONTENT_BOTTOM_PADDING_DP.dp)
        ) {
            items(
                count = state.feedItems.size,
                key = { index -> "${state.feedItems[index].nodeId}_$index" }
            ) { index ->
                DashboardFeedItemBox(
                    item = state.feedItems[index],
                    index = index,
                    isFirstReadyItem = index == firstReadyIndex,
                    listFocusRequester = listFocusRequester,
                    listState = listState,
                    onAction = onAction
                )
            }
        }
    }
}

@Composable
private fun DashboardFeedItemBox(
    item: FeedItem,
    index: Int,
    isFirstReadyItem: Boolean,
    listFocusRequester: FocusRequester,
    listState: LazyListState,
    onAction: (Action) -> Unit
) {
    Box(
        modifier = Modifier
            .padding(bottom = ITEM_BOTTOM_PADDING_DP.dp)
            .initialFocus(listFocusRequester, enabled = isFirstReadyItem)
            .focusRestorer()
            .focusGroup()
            .logFocus("FeedItem_$index")
    ) {
        DashboardFeedItemContent(
            item = item,
            index = index,
            listState = listState,
            onAction = onAction
        )
    }
}

@Composable
private fun DashboardFeedItemContent(
    item: FeedItem,
    index: Int,
    listState: LazyListState,
    onAction: (Action) -> Unit
) {
    when (item) {
        is FeedItem.HeroBanner -> HeroBannerWidget(
            state = item.state,
            scrollOffsetProvider = {
                if (listState.firstVisibleItemIndex == index) {
                    listState.firstVisibleItemScrollOffset.toFloat()
                } else {
                    0f
                }
            },
            onAction = onAction
        )

        is FeedItem.Backdrops -> BackdropsCarouselWidget(
            state = item.state,
            onAction = onAction
        )

        is FeedItem.Exploration -> ExplorationWidget(
            state = item.state,
            onAction = onAction
        )

        is FeedItem.Banner -> OnboardingBannerWidget(
            state = item.state,
            onAction = onAction,
            modifier = Modifier.padding(horizontal = BANNER_HORIZONTAL_PADDING_DP.dp)
        )

        is FeedItem.Carousel -> MovieCarousel(
            state = item.state,
            onAction = onAction
        )
    }
}
