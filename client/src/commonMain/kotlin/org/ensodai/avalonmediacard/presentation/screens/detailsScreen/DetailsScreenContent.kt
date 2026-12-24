package org.ensodai.avalonmediacard.presentation.screens.detailsScreen

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlin.time.Clock
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AdaptiveLayout
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.mobile.MediaDetailsLayoutMobile
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.tv.MediaDetailsLayoutTv
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.web.MediaDetailsLayoutWeb
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.viewState.DetailsViewState
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyStep

private val logger = AppLogging.logger("DetailsContent")

private data class DetailsScreenCallbacks(
    val onAction: (Action) -> Unit,
    val onClosePlayer: (() -> Unit)?,
    val onRequestOtherSource: (() -> Unit)?,
    val onCloseSources: (() -> Unit)?,
    val onSelectSource: (
        (
            providerId: String,
            sourceId: String,
            seasonNumber: Int?,
            episodeNumber: Int?,
            onComplete: () -> Unit
        ) -> Unit
    )?,
    val onRefreshSources: (() -> Unit)?,
    val onOpenWatchParty: ((step: WatchPartyStep, roomId: Uuid?) -> Unit)?,
    val onCloseWatchParty: (() -> Unit)?
)

@Composable
fun DetailsContent(
    modifier: Modifier = Modifier,
    state: DetailsViewState,
    onAction: (Action) -> Unit,
    onClosePlayer: (() -> Unit)? = null,
    onRequestOtherSource: (() -> Unit)? = null,
    onCloseSources: (() -> Unit)? = null,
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
    onOpenWatchParty: ((step: WatchPartyStep, roomId: Uuid?) -> Unit)? = null,
    onCloseWatchParty: (() -> Unit)? = null,
) {
    logger.d {
        val headerState = state.header?.state?.let { it::class.simpleName }
        "[PROFILING] DetailsContent RECOMPOSE (Header state: ${headerState ?: "none"}): ${Clock.System.now()}"
    }
    val callbacks = DetailsScreenCallbacks(
        onAction = onAction,
        onClosePlayer = onClosePlayer,
        onRequestOtherSource = onRequestOtherSource,
        onCloseSources = onCloseSources,
        onSelectSource = onSelectSource,
        onRefreshSources = onRefreshSources,
        onOpenWatchParty = onOpenWatchParty,
        onCloseWatchParty = onCloseWatchParty
    )
    DetailsAdaptiveContent(state = state, callbacks = callbacks, modifier = modifier)
}

@Composable
private fun DetailsAdaptiveContent(
    state: DetailsViewState,
    callbacks: DetailsScreenCallbacks,
    modifier: Modifier
) {
    AdaptiveLayout(
        tv = { DetailsTvTarget(state = state, callbacks = callbacks, modifier = modifier) },
        mobile = { DetailsMobileTarget(state = state, callbacks = callbacks, modifier = modifier) },
        default = { DetailsWebTarget(state = state, callbacks = callbacks, modifier = modifier) }
    )
}

@Composable
private fun DetailsTvTarget(
    state: DetailsViewState,
    callbacks: DetailsScreenCallbacks,
    modifier: Modifier
) {
    MediaDetailsLayoutTv(
        state = state,
        onAction = callbacks.onAction,
        onClosePlayer = callbacks.onClosePlayer,
        onRequestOtherSource = callbacks.onRequestOtherSource,
        onCloseSources = callbacks.onCloseSources,
        onSelectSource = callbacks.onSelectSource,
        onRefreshSources = callbacks.onRefreshSources,
        onOpenWatchParty = callbacks.onOpenWatchParty,
        onCloseWatchParty = callbacks.onCloseWatchParty,
        modifier = modifier
    )
}

@Composable
private fun DetailsMobileTarget(
    state: DetailsViewState,
    callbacks: DetailsScreenCallbacks,
    modifier: Modifier
) {
    MediaDetailsLayoutMobile(
        state = state,
        onAction = callbacks.onAction,
        onClosePlayer = callbacks.onClosePlayer,
        onRequestOtherSource = callbacks.onRequestOtherSource,
        onCloseSources = callbacks.onCloseSources,
        onSelectSource = callbacks.onSelectSource,
        onRefreshSources = callbacks.onRefreshSources,
        modifier = modifier
    )
}

@Composable
private fun DetailsWebTarget(
    state: DetailsViewState,
    callbacks: DetailsScreenCallbacks,
    modifier: Modifier
) {
    MediaDetailsLayoutWeb(
        state = state,
        onAction = callbacks.onAction,
        onClosePlayer = callbacks.onClosePlayer,
        onRequestOtherSource = callbacks.onRequestOtherSource,
        onCloseSources = callbacks.onCloseSources,
        onSelectSource = callbacks.onSelectSource,
        onRefreshSources = callbacks.onRefreshSources,
        onOpenWatchParty = callbacks.onOpenWatchParty,
        onCloseWatchParty = callbacks.onCloseWatchParty,
        modifier = modifier
    )
}
