package org.ensodai.avalonmediacard.presentation.screens.watchParty

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.PickerResultLauncher
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.readBytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.presentation.core.SduiSlot
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AdaptiveLayout
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.SlotErrorCard
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.MediaSourcesViewModel
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.action.updateRawSlots
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.components.TorrentInspectorSection
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.MediaSourceUiItem
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.MovieSourceUiItem
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.SeasonGroupSourceUiItem
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.SingleEpisodeSourceUiItem
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.model.TorrentSourceUiItem
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.targets.tv.MediaSourcesLayoutTv
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.targets.web.MediaSourcesLayoutWeb
import org.ensodai.avalonmediacard.presentation.screens.watchParty.action.WatchPartyActions
import org.ensodai.avalonmediacard.presentation.screens.watchParty.action.initialize
import org.ensodai.avalonmediacard.presentation.screens.watchParty.action.onToggleSelectSource
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyStep
import kotlin.uuid.Uuid

private const val BYTES_PER_KB = 1024.0
private const val TENTHS_FACTOR = 10.0

internal data class WatchPartyInitConfig(
    val isVisible: Boolean,
    val mediaKey: MediaKey?,
    val mediaTitle: String?,
    val initialStep: WatchPartyStep?,
    val initialRoomId: Uuid?
)

internal data class WatchPartySourceBridge(
    val mediaSourcesViewModel: MediaSourcesViewModel,
    val actions: WatchPartyActions,
    val onAction: (Action) -> Unit,
    val onRefreshSources: (() -> Unit)?,
    val onPickFile: () -> Unit
)

@Composable
internal fun rememberTorrentFilePicker(
    mediaSourcesViewModel: MediaSourcesViewModel
): PickerResultLauncher {
    val coroutineScope = rememberCoroutineScope()
    return rememberFilePickerLauncher(
        type = FileKitType.File(extensions = listOf("torrent"))
    ) { file ->
        file?.let {
            coroutineScope.launch {
                try {
                    val bytes = it.readBytes()
                    mediaSourcesViewModel.actions.onTorrentFileSelected(it.name, bytes)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Ignore malformed or cancelled torrent file reads
                }
            }
        }
    }
}

@Composable
internal fun WatchPartyLifecycleEffects(
    viewModel: WatchPartyViewModel,
    initConfig: WatchPartyInitConfig,
    onClose: () -> Unit,
    onStartPlayback: ((Uuid, Int?, Int?, Long) -> Unit)?
) {
    val currentOnClose by rememberUpdatedState(onClose)
    val currentOnStartPlayback by rememberUpdatedState(onStartPlayback)

    DisposableEffect(viewModel) {
        viewModel.onCloseRequested = { currentOnClose() }
        viewModel.onLaunchPlayerRequested = { roomId, season, episode, startPositionSeconds ->
            currentOnStartPlayback?.invoke(roomId, season, episode, startPositionSeconds)
        }
        onDispose {
            viewModel.onCloseRequested = null
            viewModel.onLaunchPlayerRequested = null
        }
    }

    LaunchedEffect(
        initConfig.isVisible,
        initConfig.mediaKey,
        initConfig.mediaTitle,
        initConfig.initialStep,
        initConfig.initialRoomId
    ) {
        if (initConfig.isVisible) {
            viewModel.initialize(initConfig.mediaKey, initConfig.mediaTitle, initConfig.initialStep)
            initConfig.initialRoomId?.let { viewModel.actions.onJoinById(it) }
        } else {
            viewModel.actions.onClose()
        }
    }
}

@Composable
internal fun WatchPartyMediaSourcesEffects(
    bridge: WatchPartySourceBridge,
    effectiveMediaSourcesList: List<SduiSlot<SlotData.MediaSources>>,
    effectiveMediaKey: MediaKey?,
    isSelectingSource: Boolean
) {
    val msViewModel = bridge.mediaSourcesViewModel
    val currentOnRefreshSources by rememberUpdatedState(bridge.onRefreshSources)
    val currentOnAction by rememberUpdatedState(bridge.onAction)

    LaunchedEffect(msViewModel, effectiveMediaSourcesList, effectiveMediaKey) {
        msViewModel.updateRawSlots(effectiveMediaSourcesList, effectiveMediaKey)
    }

    LaunchedEffect(msViewModel) {
        msViewModel.onAction = { action ->
            currentOnAction(action)
            if (action is ServerAction) bridge.actions.onExecuteServerAction(action)
        }
        msViewModel.onRefreshSources = {
            currentOnRefreshSources?.invoke() ?: bridge.actions.onRefreshSources()
        }
        msViewModel.onPickFileRequested = bridge.onPickFile
        msViewModel.onCloseRequested = { bridge.actions.onToggleSelectSource(false) }
        msViewModel.onSelectSourceItem = { item, providerId, sourceId, season, episode, onComplete ->
            val details = formatSelectedSourceDetails(item)
            bridge.actions.onSelectSource(providerId, sourceId, details, season, episode)
            onComplete()
        }
    }

    LaunchedEffect(isSelectingSource, effectiveMediaSourcesList) {
        if (!isSelectingSource) return@LaunchedEffect
        val hasSources = effectiveMediaSourcesList.any { it.state.data?.sources?.isNotEmpty() == true }
        val isSearching = effectiveMediaSourcesList.any { it.state.isLoading || it.state.isInitialLoading }
        if (!hasSources && !isSearching) {
            currentOnRefreshSources?.invoke() ?: bridge.actions.onRefreshSources()
        }
    }
}

@Composable
internal fun WatchPartySourcesContent(
    inspectorState: SlotUiState<SlotData.TorrentInspector>?,
    mediaSourcesViewModel: MediaSourcesViewModel,
    onAction: (Action) -> Unit,
    onExecuteServerAction: (ServerAction) -> Unit,
    onCloseSources: () -> Unit
) {
    val inspectorData = inspectorState?.data
    val dispatchAction: (Action) -> Unit = { action ->
        onAction(action)
        if (action is ServerAction) onExecuteServerAction(action)
    }
    when {
        inspectorState?.hasError == true && inspectorState.error != null -> {
            SlotErrorCard(
                message = inspectorState.error,
                retryAction = inspectorState.retryAction,
                onAction = dispatchAction,
                modifier = Modifier.fillMaxWidth()
            )
        }
        inspectorData != null -> {
            TorrentInspectorSection(
                component = inspectorData,
                onAction = dispatchAction,
                isExpanded = true,
                onCloseSources = onCloseSources
            )
        }
        else -> WatchPartySourcesAdaptiveLayout(mediaSourcesViewModel = mediaSourcesViewModel)
    }
}

@Composable
private fun WatchPartySourcesAdaptiveLayout(mediaSourcesViewModel: MediaSourcesViewModel) {
    val mediaSourcesState by mediaSourcesViewModel.viewState.collectAsState()
    AdaptiveLayout(
        tv = {
            MediaSourcesLayoutTv(
                state = mediaSourcesState,
                actions = mediaSourcesViewModel.actions,
                modifier = Modifier.fillMaxSize()
            )
        },
        default = {
            MediaSourcesLayoutWeb(
                state = mediaSourcesState,
                actions = mediaSourcesViewModel.actions,
                isEmbedded = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    )
}

private fun formatSelectedSourceDetails(item: MediaSourceUiItem): String = when (item) {
    is TorrentSourceUiItem -> formatTorrentDetails(item)
    is MovieSourceUiItem -> formatMovieDetails(item)
    is SeasonGroupSourceUiItem -> {
        val parts = buildList {
            add("S${item.seasonNumber}")
            item.quality.takeIf { it.isNotBlank() && !it.equals("Auto", ignoreCase = true) }?.let(::add)
        }
        parts.joinToString(" • ")
    }
    is SingleEpisodeSourceUiItem -> formatSingleEpisodeDetails(item)
}

private fun formatTorrentDetails(item: TorrentSourceUiItem): String {
    val parts = buildList {
        item.quality?.takeIf { it.isNotBlank() }?.let(::add)
        if (item.isHdr) add("HDR")
        item.sizeBytes?.let { add(formatByteSize(it)) }
    }
    return if (parts.isEmpty()) item.sourceName.ifBlank { item.title } else parts.joinToString(" • ")
}

private fun formatMovieDetails(item: MovieSourceUiItem): String {
    val parts = buildList {
        item.quality.takeIf { it.isNotBlank() && !it.equals("Auto", ignoreCase = true) }?.let(::add)
        cleanChannelName(item.channel, item.quality)?.let(::add)
    }
    return if (parts.isEmpty()) item.quality.ifBlank { item.title } else parts.joinToString(" • ")
}

private fun formatSingleEpisodeDetails(item: SingleEpisodeSourceUiItem): String {
    val parts = buildList {
        if (item.seasonNumber != null && item.episodeNumber != null) {
            add("S${item.seasonNumber}E${item.episodeNumber}")
        }
        item.quality.takeIf { it.isNotBlank() && !it.equals("Auto", ignoreCase = true) }?.let(::add)
        cleanChannelName(item.channel, item.quality)?.let(::add)
    }
    return if (parts.isEmpty()) item.quality.ifBlank { item.title } else parts.joinToString(" • ")
}

private fun formatByteSize(bytes: Long): String {
    val bytesPerMb = BYTES_PER_KB * BYTES_PER_KB
    val gb = bytes.toDouble() / (bytesPerMb * BYTES_PER_KB)
    return if (gb >= 1.0) {
        val rounded = (gb * TENTHS_FACTOR).toLong() / TENTHS_FACTOR
        "$rounded GB"
    } else {
        val mb = (bytes.toDouble() / bytesPerMb).toLong()
        "$mb MB"
    }
}

private fun cleanChannelName(channel: String?, quality: String): String? =
    channel?.takeIf { ch ->
        ch.isNotBlank() &&
            !ch.contains("VK Video", ignoreCase = true) &&
            !ch.contains(quality, ignoreCase = true)
    }
