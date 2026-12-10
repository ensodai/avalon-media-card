package org.ensodai.avalonmediacard.presentation.screens.mediaSources.targets.web

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.action.MediaSourcesActions
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.viewState.MediaSourcesViewState

@Composable
fun MediaSourcesLayoutWeb(
    state: MediaSourcesViewState,
    actions: MediaSourcesActions,
    modifier: Modifier = Modifier,
    isEmbedded: Boolean = false
) {
    val isTouch = LocalDeviceTarget.current.isTouch
    val maxWidth = if (isTouch) 800.dp else 640.dp
    val horizontalPadding = if (isEmbedded) 0.dp else 24.dp

    WebSourcesContainer(
        isEmbedded = isEmbedded,
        maxWidth = maxWidth,
        modifier = modifier
    ) {
        MediaSourcesWebBody(
            state = state,
            actions = actions,
            isTouch = isTouch,
            isEmbedded = isEmbedded,
            horizontalPadding = horizontalPadding
        )
    }
}

@Composable
private fun WebSourcesContainer(
    isEmbedded: Boolean,
    maxWidth: Dp,
    modifier: Modifier,
    content: @Composable () -> Unit
) {
    if (isEmbedded) {
        Box(modifier = modifier.fillMaxWidth().animateContentSize()) {
            content()
        }
    } else {
        val colors = AvalonTheme.colors
        val shapes = AvalonTheme.shapes
        AvalonSurface(
            modifier = modifier
                .padding(top = 16.dp)
                .widthIn(max = maxWidth)
                .fillMaxWidth()
                .animateContentSize(),
            shape = shapes.container,
            color = colors.bgSurface,
            border = BorderStroke(1.dp, colors.borderSubtle),
            content = content
        )
    }
}

@Composable
private fun MediaSourcesWebBody(
    state: MediaSourcesViewState,
    actions: MediaSourcesActions,
    isTouch: Boolean,
    isEmbedded: Boolean,
    horizontalPadding: Dp
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = if (isEmbedded) 0.dp else 16.dp)
    ) {
        WebSourcesHeader(
            state = state,
            actions = actions,
            isTouch = isTouch,
            isEmbedded = isEmbedded
        )
        if (state.isAddTorrentMode) {
            WebAddTorrentSection(
                state = state,
                horizontalPadding = horizontalPadding,
                onPickTorrentFile = actions.onPickTorrentFile
            )
        } else {
            WebSourcesBrowseContent(
                state = state,
                actions = actions,
                horizontalPadding = horizontalPadding
            )
        }
    }
}

@Composable
private fun WebSourcesBrowseContent(
    state: MediaSourcesViewState,
    actions: MediaSourcesActions,
    horizontalPadding: Dp
) {
    if (state.visibleSlots.isNotEmpty()) {
        WebProviderTabsRow(
            state = state,
            horizontalPadding = horizontalPadding,
            onSelectTab = actions.onSelectTab
        )
    }
    if (state.subFilters.isNotEmpty()) {
        WebSubFiltersRow(
            state = state,
            horizontalPadding = horizontalPadding,
            onSelectSubFilter = actions.onSelectSubFilter
        )
    }
    WebSourcesListContent(
        state = state,
        actions = actions,
        horizontalPadding = horizontalPadding
    )
}
