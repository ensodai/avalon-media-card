package org.ensodai.avalonmediacard.presentation.screens.mediaSources.components

import androidx.compose.runtime.Composable
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.MediaSourceUiItem
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.MovieSourceUiItem
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.SeasonGroupSourceUiItem
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.SingleEpisodeSourceUiItem
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.TorrentSourceUiItem
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.viewState.MediaSourcesViewState

@Composable
internal fun MediaSourceItemCard(
    item: MediaSourceUiItem,
    state: MediaSourcesViewState,
    isTv: Boolean,
    onClick: () -> Unit
) {
    val isThisLoading = isItemCurrentlyLoading(state, item)
    val isOtherLoading = isOtherItemLoading(state, item)
    when (item) {
        is TorrentSourceUiItem -> TorrentSourceCard(
            item = item,
            isTv = isTv,
            isLoading = isThisLoading,
            isDisabled = isOtherLoading,
            onClick = onClick
        )
        is MovieSourceUiItem -> MovieSourceCard(
            item = item,
            isTv = isTv,
            isLoading = isThisLoading,
            isDisabled = isOtherLoading,
            onClick = onClick
        )
        is SeasonGroupSourceUiItem -> SeasonGroupSourceCard(
            item = item,
            isTv = isTv,
            isLoading = isThisLoading,
            isDisabled = isOtherLoading,
            onClick = onClick
        )
        is SingleEpisodeSourceUiItem -> SingleEpisodeSourceCard(
            item = item,
            isTv = isTv,
            isLoading = isThisLoading,
            isDisabled = isOtherLoading,
            onClick = onClick
        )
    }
}

private fun isItemCurrentlyLoading(
    state: MediaSourcesViewState,
    item: MediaSourceUiItem
): Boolean = state.loadingSourceId == item.id || state.loadingTorrentUrl == item.stream.url

private fun isOtherItemLoading(
    state: MediaSourcesViewState,
    item: MediaSourceUiItem
): Boolean {
    val otherSource = state.loadingSourceId != null && state.loadingSourceId != item.id
    val otherTorrent = state.loadingTorrentUrl != null && state.loadingTorrentUrl != item.stream.url
    return otherSource || otherTorrent
}
