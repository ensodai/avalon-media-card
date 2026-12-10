package org.ensodai.avalonmediacard.presentation.screens.mediaSources

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.PickerResultLauncher
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.readBytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionPlayVideo
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.core.SduiSlot
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.overlay.TvModalSurface
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AdaptiveLayout
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.SlotErrorCard
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.action.MediaSourcesActions
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.action.updateRawSlots
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.components.TorrentInspectorSection
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.targets.tv.MediaSourcesLayoutTv
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.targets.web.MediaSourcesLayoutWeb
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.viewState.MediaSourcesViewState
import org.koin.compose.koinInject

private const val WEB_SCRIM_ALPHA = 0.9f
private val logger = AppLogging.logger("MediaSourcesScreen")

@Composable
fun MediaSourcesScreen(
    modifier: Modifier = Modifier,
    isExpanded: Boolean,
    mediaSourcesList: List<SduiSlot<SlotData.MediaSources>> = emptyList(),
    torrentInspectorState: SlotUiState<SlotData.TorrentInspector>? = null,
    mediaKey: MediaKey? = null,
    callerFocusRequester: FocusRequester? = null,
    onClose: () -> Unit,
    onSelectSource: (
        (
            providerId: String,
            sourceId: String,
            seasonNumber: Int?,
            episodeNumber: Int?,
            onComplete: () -> Unit
        ) -> Unit
    )? = null,
    onRefreshSources: (() -> Unit)? = null,
    onPlayVideo: ((ActionPlayVideo) -> Unit)? = null,
    onAction: (Action) -> Unit = {},
    viewModel: MediaSourcesViewModel = koinInject()
) {
    val isTv = LocalDeviceTarget.current.isTv
    val filePicker = rememberTorrentFilePicker(viewModel)

    LaunchedEffect(viewModel, onClose, onSelectSource, onPlayVideo, onAction, onRefreshSources) {
        viewModel.onCloseRequested = onClose
        viewModel.onSelectSource = onSelectSource
        viewModel.onPlayVideo = onPlayVideo
        viewModel.onAction = onAction
        viewModel.onRefreshSources = onRefreshSources
        viewModel.onPickFileRequested = { filePicker.launch() }
    }

    LaunchedEffect(mediaSourcesList, mediaKey) {
        viewModel.updateRawSlots(mediaSourcesList, mediaKey)
    }

    val state by viewModel.viewState.collectAsState()
    val actions = viewModel.actions

    TvModalSurface(
        isOpen = isExpanded,
        onDismissRequest = actions.onClose,
        callerFocusRequester = callerFocusRequester,
        scrimColor = if (isTv) AvalonTheme.colors.background else Color.Black.copy(alpha = WEB_SCRIM_ALPHA),
        modifier = if (isTv) Modifier.fillMaxSize() else Modifier
    ) {
        MediaSourcesModalBody(
            torrentInspectorState = torrentInspectorState,
            state = state,
            actions = actions,
            onAction = onAction,
            modifier = modifier
        )
    }
}

@Composable
private fun rememberTorrentFilePicker(viewModel: MediaSourcesViewModel): PickerResultLauncher {
    val coroutineScope = rememberCoroutineScope()
    return rememberFilePickerLauncher(
        type = FileKitType.File(extensions = listOf("torrent"))
    ) { file ->
        file?.let { selectedFile ->
            coroutineScope.launch {
                try {
                    val bytes = selectedFile.readBytes()
                    viewModel.actions.onTorrentFileSelected(selectedFile.name, bytes)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logger.w(e) { "Failed to read selected torrent file: ${selectedFile.name}" }
                }
            }
        }
    }
}

@Composable
private fun MediaSourcesModalBody(
    torrentInspectorState: SlotUiState<SlotData.TorrentInspector>?,
    state: MediaSourcesViewState,
    actions: MediaSourcesActions,
    onAction: (Action) -> Unit,
    modifier: Modifier
) {
    val inspectorData = torrentInspectorState?.data
    val inspectorError = torrentInspectorState?.error
    when {
        torrentInspectorState?.hasError == true && inspectorError != null -> {
            SlotErrorCard(
                message = inspectorError,
                retryAction = torrentInspectorState.retryAction,
                onAction = onAction,
                modifier = Modifier
            )
        }
        inspectorData != null -> {
            TorrentInspectorSection(
                component = inspectorData,
                onAction = onAction,
                isExpanded = true,
                onCloseSources = actions.onClose
            )
        }
        else -> {
            AdaptiveLayout(
                tv = {
                    MediaSourcesLayoutTv(state = state, actions = actions, modifier = modifier)
                },
                default = {
                    MediaSourcesLayoutWeb(state = state, actions = actions, modifier = modifier)
                }
            )
        }
    }
}
