package org.ensodai.avalonmediacard.presentation.screens.mediaSources.action

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.rpc.SourceSelectionResult
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.UploadCustomTorrentCommand
import org.ensodai.avalonmediacard.domain.model.MediaSourceId
import org.ensodai.avalonmediacard.domain.model.OptionalEpisodeNumber
import org.ensodai.avalonmediacard.domain.model.OptionalSeasonNumber
import org.ensodai.avalonmediacard.domain.model.ProviderId
import org.ensodai.avalonmediacard.presentation.core.SduiSlot
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.MediaSourcesViewModel
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.MediaSourceUiItem
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.SourceSubFilter
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.TorrentSourceUiItem
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.toSourceUiItem

fun MediaSourcesViewModel.updateRawSlots(
    slots: List<SduiSlot<SlotData.MediaSources>>,
    key: MediaKey? = null
) {
    val visibleSlots = filterVisibleSlots(slots)
    val maxIndex = (visibleSlots.size - 1).coerceAtLeast(0)
    val safeTabIndex = viewState.value.selectedTabIndex.coerceIn(0, maxIndex)
    val currentSlot = visibleSlots.getOrNull(safeTabIndex)
    val currentData = currentSlot?.state?.data
    val currentSources = currentData?.sources.orEmpty()
    val isCurrentLoading = currentSlot?.state?.isLoading == true ||
        currentSlot?.state?.isInitialLoading == true

    val effectiveKey = key ?: viewState.value.mediaKey ?: currentData?.mediaKey
    val uiItems = currentSources.map { it.toSourceUiItem(effectiveKey?.type == EntityType.TV) }
    val isTorrents = uiItems.any { it is TorrentSourceUiItem }
    val baseItems = deduplicateSourceItems(uiItems, isTorrents)
    val subFilters = resolveSubFilters(currentData, currentSources, isTorrents)
    val filteredItems = applySourceFilter(baseItems, viewState.value.selectedSubFilter)

    updateViewState {
        it.copy(
            mediaKey = effectiveKey,
            visibleSlots = visibleSlots,
            selectedTabIndex = safeTabIndex,
            currentSlotData = currentData,
            currentSources = currentSources,
            subFilters = subFilters,
            displayItems = filteredItems,
            isCurrentLoading = isCurrentLoading
        )
    }
}

fun MediaSourcesViewModel.onSelectTab(index: Int) {
    updateViewState { it.copy(selectedTabIndex = index, selectedSubFilter = null) }
    updateRawSlots(viewState.value.visibleSlots)
}

fun MediaSourcesViewModel.onSelectSubFilter(filter: SourceSubFilter?) {
    updateViewState { it.copy(selectedSubFilter = filter) }
    updateRawSlots(viewState.value.visibleSlots)
}

fun MediaSourcesViewModel.onItemClick(item: MediaSourceUiItem) {
    val state = viewState.value
    if (isItemClickBlocked(state, item)) return

    setLoadingItem(item)
    val target = resolveTargetSelection(state, item)
    val selectSourceItemCallback = onSelectSourceItem
    val selectSourceCallback = onSelectSource
    val clickAction = item.clickAction

    when {
        selectSourceItemCallback != null -> {
            selectSourceItemCallback(
                item,
                target.providerId,
                target.sourceId,
                target.seasonNumber,
                target.episodeNumber,
                ::clearLoadingItem
            )
        }
        selectSourceCallback != null -> {
            selectSourceCallback(
                target.providerId,
                target.sourceId,
                target.seasonNumber,
                target.episodeNumber,
                ::clearLoadingItem
            )
        }
        clickAction != null -> {
            onAction?.invoke(clickAction)
            clearLoadingItem()
        }
        else -> selectOrPlaySource(item, target)
    }
}

private fun MediaSourcesViewModel.setLoadingItem(item: MediaSourceUiItem) {
    updateViewState { state ->
        if (item is TorrentSourceUiItem) {
            state.copy(loadingTorrentUrl = item.stream.url)
        } else {
            state.copy(loadingSourceId = item.id)
        }
    }
}

private fun MediaSourcesViewModel.clearLoadingItem() {
    updateViewState { it.copy(loadingSourceId = null, loadingTorrentUrl = null) }
}

private fun MediaSourcesViewModel.selectOrPlaySource(
    item: MediaSourceUiItem,
    target: TargetEpisodeSelection
) {
    val state = viewState.value
    val key = state.mediaKey ?: state.currentSlotData?.mediaKey
    if (key == null) {
        onPlayVideo?.invoke(buildPlayVideoAction(item, state.currentSources))
        clearLoadingItem()
        return
    }

    viewModelScope.launch {
        try {
            val result = selectMediaSourceUseCase(
                key,
                ProviderId(target.providerId),
                MediaSourceId(target.sourceId),
                target.seasonNumber?.let(OptionalSeasonNumber::Present) ?: OptionalSeasonNumber.Absent,
                target.episodeNumber?.let(OptionalEpisodeNumber::Present) ?: OptionalEpisodeNumber.Absent
            )
            if (result is SourceSelectionResult.Ready) {
                onCloseRequested?.invoke()
                onPlayVideo?.invoke(buildPlayVideoAction(item, state.currentSources))
            }
        } finally {
            clearLoadingItem()
        }
    }
}

fun MediaSourcesViewModel.onToggleAddTorrent() {
    updateViewState {
        it.copy(
            isAddTorrentMode = !it.isAddTorrentMode,
            isUploadingFile = false,
            uploadErrorMessage = null,
            uploadingFileName = null
        )
    }
}

fun MediaSourcesViewModel.onUploadTorrentFile(fileName: String, bytes: ByteArray) {
    val key = viewState.value.mediaKey ?: viewState.value.currentSlotData?.mediaKey
    if (key == null) {
        updateViewState { it.copy(uploadErrorMessage = "Media key not found") }
        return
    }

    updateViewState {
        it.copy(
            isUploadingFile = true,
            uploadingFileName = fileName,
            uploadErrorMessage = null
        )
    }

    viewModelScope.launch {
        try {
            val result = executeServerActionUseCase(UploadCustomTorrentCommand(key, fileName, bytes))
            updateViewState { it.copy(isUploadingFile = false) }
            handleUploadResult(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            updateViewState {
                it.copy(
                    isUploadingFile = false,
                    uploadErrorMessage = e.message ?: "File upload error"
                )
            }
        }
    }
}

fun MediaSourcesViewModel.onRefresh() {
    val refreshCallback = onRefreshSources
    if (refreshCallback != null) {
        refreshCallback()
    } else {
        val key = viewState.value.mediaKey ?: viewState.value.currentSlotData?.mediaKey ?: return
        viewModelScope.launch {
            searchMediaSourcesUseCase(key, forceRefresh = true).let { }
        }
    }
}
