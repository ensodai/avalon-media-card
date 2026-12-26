package org.ensodai.avalonmediacard.presentation.screens.mediaSources.action

import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.slot.ActionPlayVideo
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.presentation.core.SduiSlot
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.MediaSourcesViewModel
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.MediaSourceUiItem
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.MovieSourceUiItem
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.SeasonGroupSourceUiItem
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.SingleEpisodeSourceUiItem
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.SourceSubFilter
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.TorrentSourceUiItem
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.viewState.MediaSourcesViewState

internal fun filterVisibleSlots(
    slots: List<SduiSlot<SlotData.MediaSources>>
): List<SduiSlot<SlotData.MediaSources>> {
    val nonEmptiesOrLoading = slots.filter { slot ->
        val isSlotLoading = slot.state.isLoading || slot.state.isInitialLoading
        val hasSources = slot.state.data?.sources?.isNotEmpty() == true
        isSlotLoading || hasSources
    }
    return nonEmptiesOrLoading.ifEmpty { slots }
}

internal fun deduplicateSourceItems(
    uiItems: List<MediaSourceUiItem>,
    isTorrents: Boolean
): List<MediaSourceUiItem> = if (isTorrents) {
    uiItems.distinctBy { item ->
        (item as? TorrentSourceUiItem)?.stream?.url?.substringBefore("&index=") ?: item.id
    }
} else {
    uiItems.distinctBy { it.id }
}

internal fun resolveSubFilters(
    currentData: SlotData.MediaSources?,
    currentSources: List<MediaStream>,
    isTorrents: Boolean
): List<SourceSubFilter> {
    val serverSubFilters = currentData?.subFilters
        ?.map { SourceSubFilter(it.id, it.label, it.count) }
        .orEmpty()
    if (serverSubFilters.isNotEmpty()) return serverSubFilters

    return buildList {
        addSeasonSubFilters(currentSources)
        if (isTorrents) {
            addTrackerSubFilters(currentSources)
        }
    }
}

private fun MutableList<SourceSubFilter>.addSeasonSubFilters(currentSources: List<MediaStream>) {
    val seasonNumbers = currentSources.mapNotNull { it.seasonNumber }.distinct().sorted()
    if (seasonNumbers.size <= 1) return
    seasonNumbers.forEach { sNum ->
        val count = currentSources.count { it.seasonNumber == sNum }
        add(SourceSubFilter("season_$sNum", "Сезон $sNum", count))
    }
}

private fun MutableList<SourceSubFilter>.addTrackerSubFilters(currentSources: List<MediaStream>) {
    val trackers = currentSources.map { it.sourceName }.filter { it.isNotBlank() }.distinct().sorted()
    if (trackers.size <= 1) return
    trackers.forEach { tracker ->
        val count = currentSources.count { it.sourceName.equals(tracker, ignoreCase = true) }
        add(SourceSubFilter("tracker_${tracker.lowercase()}", tracker, count))
    }
}

internal fun applySourceFilter(
    items: List<MediaSourceUiItem>,
    filter: SourceSubFilter?
): List<MediaSourceUiItem> {
    if (filter == null) return items
    return items.filter { item -> matchesFilter(item.stream, filter.id) }
}

private fun matchesFilter(stream: MediaStream, filterId: String): Boolean {
    val matchesSubFilter = stream.subFilterId == filterId
    val matchesSeason = stream.seasonNumber != null && "season_${stream.seasonNumber ?: "none"}" == filterId
    val matchesTracker = stream.sourceName.isNotBlank() &&
        "tracker_${stream.sourceName.lowercase()}" == filterId
    return matchesSubFilter || matchesSeason || matchesTracker
}

internal fun isItemClickBlocked(
    state: MediaSourcesViewState,
    item: MediaSourceUiItem
): Boolean {
    val isThisLoading = state.loadingSourceId == item.id || state.loadingTorrentUrl == item.stream.url
    val hasOtherSource = state.loadingSourceId != null && state.loadingSourceId != item.id
    val hasOtherTorrent = state.loadingTorrentUrl != null && state.loadingTorrentUrl != item.stream.url
    return isThisLoading || hasOtherSource || hasOtherTorrent
}

internal fun resolveTargetSelection(
    state: MediaSourcesViewState,
    item: MediaSourceUiItem
): TargetEpisodeSelection {
    val providerId = state.currentSlotData?.providerId ?: item.stream.sourceName
    val sourceId = item.id.ifBlank { item.stream.canonicalId.ifBlank { item.stream.url } }
    val targetSeason = when (item) {
        is SeasonGroupSourceUiItem -> item.seasonNumber
        is SingleEpisodeSourceUiItem -> item.seasonNumber
        is MovieSourceUiItem,
        is TorrentSourceUiItem -> item.stream.seasonNumber
    }
    val targetEpisode = when (item) {
        is SeasonGroupSourceUiItem -> 1
        is SingleEpisodeSourceUiItem -> item.episodeNumber
        is MovieSourceUiItem,
        is TorrentSourceUiItem -> item.stream.episodeNumber
    }
    return TargetEpisodeSelection(providerId, sourceId, targetSeason, targetEpisode)
}

internal fun MediaSourcesViewModel.buildPlayVideoAction(
    item: MediaSourceUiItem,
    currentSources: List<MediaStream>
): ActionPlayVideo = ActionPlayVideo(
    url = item.stream.url,
    title = item.stream.title,
    durationSeconds = item.stream.durationSeconds,
    playlist = currentSources.filter { it.isMapped }
)

internal fun MediaSourcesViewModel.handleUploadResult(result: ActionResult) {
    when (result) {
        is ActionResult.ExecuteAction -> {
            onCloseRequested?.invoke()
            val act = result.action
            if (act is ActionPlayVideo && onPlayVideo != null) {
                onPlayVideo?.invoke(act)
            } else {
                onAction?.invoke(act)
            }
        }
        is ActionResult.Error -> {
            updateViewState { it.copy(uploadErrorMessage = result.message) }
        }
        is ActionResult.ShowNotification -> {
            updateViewState { it.copy(uploadErrorMessage = result.message) }
        }
        is ActionResult.SuccessSlotUpdate,
        is ActionResult.Navigate,
        ActionResult.NoOp -> {
            onCloseRequested?.invoke()
            onRefreshSources?.invoke()
        }
    }
}
