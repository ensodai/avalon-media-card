package org.ensodai.avalonmediacard.presentation.screens.watchParty

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.core.SduiSlot
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.overlay.TvModalSurface
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AdaptiveLayout
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.mediaSources.MediaSourcesViewModel
import org.ensodai.avalonmediacard.presentation.screens.player.PlayerScreen
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerInitParams
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerMode
import org.ensodai.avalonmediacard.presentation.screens.watchParty.action.WatchPartyActions
import org.ensodai.avalonmediacard.presentation.screens.watchParty.action.onToggleSelectSource
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.tv.WatchPartyLayoutTv
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.WatchPartyLayoutWeb
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyStep
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyViewState
import org.koin.compose.koinInject
import kotlin.uuid.Uuid

private const val WEB_SCRIM_ALPHA = 0.85f

@Composable
fun WatchPartyScreen(
    modifier: Modifier = Modifier,
    isVisible: Boolean,
    mediaKey: MediaKey? = null,
    mediaTitle: String? = null,
    mediaSourcesList: List<SduiSlot<SlotData.MediaSources>> = emptyList(),
    torrentInspectorState: SlotUiState<SlotData.TorrentInspector>? = null,
    onRefreshSources: (() -> Unit)? = null,
    onAction: (Action) -> Unit = {},
    initialStep: WatchPartyStep? = null,
    initialRoomId: Uuid? = null,
    onClose: () -> Unit,
    onStartPlayback: ((roomId: Uuid, season: Int?, episode: Int?, startPositionSeconds: Long) -> Unit)? = null,
    callerFocusRequester: FocusRequester? = null,
    viewModel: WatchPartyViewModel = koinInject(),
    mediaSourcesViewModel: MediaSourcesViewModel = koinInject()
) {
    val state by viewModel.viewState.collectAsState()
    val actions = viewModel.actions
    val effectiveMediaKey = state.mediaKey ?: mediaKey
    val effectiveSources = mediaSourcesList.ifEmpty { state.mediaSourcesList }
    val effectiveInspector = torrentInspectorState ?: state.torrentInspectorSlot?.state
    val filePicker = rememberTorrentFilePicker(mediaSourcesViewModel)
    val bridge = WatchPartySourceBridge(
        mediaSourcesViewModel,
        actions,
        onAction,
        onRefreshSources,
        { filePicker.launch() }
    )
    WatchPartyLifecycleEffects(
        viewModel,
        WatchPartyInitConfig(isVisible, mediaKey, mediaTitle, initialStep, initialRoomId),
        onClose,
        onStartPlayback
    )
    WatchPartyMediaSourcesEffects(bridge, effectiveSources, effectiveMediaKey, state.isSelectingSource)
    WatchPartyModalSurface(isVisible, state, actions, callerFocusRequester, modifier) {
        WatchPartyModalBody(state, actions, effectiveMediaKey) {
            WatchPartySourcesContent(
                inspectorState = effectiveInspector,
                mediaSourcesViewModel = mediaSourcesViewModel,
                onAction = onAction,
                onExecuteServerAction = actions.onExecuteServerAction,
                onCloseSources = { actions.onToggleSelectSource(false) }
            )
        }
    }
}

@Composable
private fun WatchPartyModalSurface(
    isVisible: Boolean,
    state: WatchPartyViewState,
    actions: WatchPartyActions,
    callerFocusRequester: FocusRequester?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val isTv = LocalDeviceTarget.current.isTv
    TvModalSurface(
        modifier = if (isTv) Modifier.fillMaxSize() else modifier,
        isOpen = isVisible,
        onDismissRequest = {
            if (state.isTestingSource) actions.onTestSourceCancel() else actions.onClose()
        },
        callerFocusRequester = callerFocusRequester,
        scrimColor = if (isTv) {
            AvalonTheme.colors.bgCanvas
        } else {
            AvalonTheme.colors.bgCanvas.copy(alpha = WEB_SCRIM_ALPHA)
        }
    ) {
        content()
    }
}

@Composable
private fun WatchPartyModalBody(
    state: WatchPartyViewState,
    actions: WatchPartyActions,
    effectiveMediaKey: MediaKey?,
    sourcesContent: @Composable () -> Unit
) {
    if (state.isTestingSource && effectiveMediaKey != null) {
        PlayerScreen(
            params = PlayerInitParams(
                title = state.selectedSourceName ?: state.mediaTitle,
                seriesTitle = state.mediaTitle,
                mediaKey = effectiveMediaKey,
                targetSeason = state.selectedSeason,
                targetEpisode = state.selectedEpisode,
                mode = PlayerMode.TEST_PREVIEW,
                sourceType = state.selectedSourceType,
                sourceId = state.selectedSourceId
            ),
            onClose = { actions.onTestSourceCancel() },
            onConfirmSource = { actions.onTestSourceVerified(true) },
            modifier = Modifier.fillMaxSize()
        )
    } else {
        AdaptiveLayout(
            tv = {
                WatchPartyLayoutTv(
                    state = state,
                    actions = actions,
                    modifier = Modifier.fillMaxSize(),
                    sourcesContent = sourcesContent
                )
            },
            default = {
                WatchPartyLayoutWeb(
                    state = state,
                    actions = actions,
                    sourcesContent = sourcesContent
                )
            }
        )
    }
}

