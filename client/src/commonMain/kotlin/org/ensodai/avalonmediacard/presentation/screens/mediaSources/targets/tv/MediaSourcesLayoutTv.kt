package org.ensodai.avalonmediacard.presentation.screens.mediaSources.targets.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.action.MediaSourcesActions
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.viewState.MediaSourcesViewState

@Composable
fun MediaSourcesLayoutTv(
    state: MediaSourcesViewState,
    actions: MediaSourcesActions,
    modifier: Modifier = Modifier
) {
    val horizontalPadding = 24.dp

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AvalonTheme.colors.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (state.isAddTorrentMode) {
                TvAddTorrentHeader(horizontalPadding = horizontalPadding, actions = actions)
                TvAddTorrentContent(
                    state = state,
                    horizontalPadding = horizontalPadding,
                    onPickTorrentFile = actions.onPickTorrentFile,
                    modifier = Modifier.weight(1f)
                )
            } else {
                TvSourcesToolbar(
                    state = state,
                    actions = actions,
                    horizontalPadding = horizontalPadding
                )
                if (state.subFilters.isNotEmpty()) {
                    TvSubFiltersRow(
                        state = state,
                        actions = actions,
                        horizontalPadding = horizontalPadding
                    )
                }
                TvSourcesListContent(
                    state = state,
                    actions = actions,
                    horizontalPadding = horizontalPadding,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
