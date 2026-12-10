package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.backdropImageSlot.BackdropImageSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.carouselsSlot.CarouselsSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.castSlot.CastSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.collectionButtonsSlot.CollectionButtonsSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.commentsSlot.CommentsSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.continueWatchingSlot.ContinueWatchingSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.criticsRatingsSlot.CriticsRatingsSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.mediaDescriptionSlot.MediaDescriptionSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.mediaSourcesSlot.MediaSourcesSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.metadataSlot.MetadataSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.playButtonsSlot.PlayButtonsSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.playerSlot.PlayerSectionSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.statusAndRatingSlot.StatusAndRatingSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.syncStatusSlot.SyncStatusSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.titleSlot.TitleSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.tvSeasonsSlot.TvSeasonsSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.viewState.DetailsViewState

private const val HERO_GRADIENT_MID_STOP = 0.4f
private const val HERO_GRADIENT_MID_ALPHA = 0.3f
private const val HERO_GRADIENT_DEEP_STOP = 0.75f
private const val HERO_GRADIENT_DEEP_ALPHA = 0.8f

private data class MobileLayoutCallbacks(
    val onAction: (Action) -> Unit,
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
    val onRefreshSources: (() -> Unit)?
)

@Composable
fun MediaDetailsLayoutMobile(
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
    modifier: Modifier = Modifier
) {
    val isPlayerOpen = state.playerState !is DetailsViewState.PlayerState.Idle
    val scrollState = rememberScrollState()
    val backgroundColor = AvalonTheme.colors.background
    val callbacks = MobileLayoutCallbacks(onAction, onCloseSources, onSelectSource, onRefreshSources)

    Box(modifier = modifier.fillMaxSize().background(backgroundColor)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.Top
        ) {
            MobileHeroHeader(state = state, backgroundColor = backgroundColor, onAction = onAction)
            MobileActionAndBodySections(state = state, callbacks = callbacks)
        }
        if (isPlayerOpen) {
            PlayerSectionSlot(
                mediaKey = state.mediaKey,
                seriesTitle = state.header?.state?.data?.title.orEmpty(),
                playerState = state.playerState,
                onClose = { onClosePlayer?.invoke() },
                onRequestOtherSource = onRequestOtherSource,
                onAction = onAction
            )
        }
    }
}

@Composable
private fun MobileHeroHeader(
    state: DetailsViewState,
    backgroundColor: Color,
    onAction: (Action) -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth().height(340.dp)) {
        BackdropImageSlot(state = state.header?.state)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            HERO_GRADIENT_MID_STOP to backgroundColor.copy(alpha = HERO_GRADIENT_MID_ALPHA),
                            HERO_GRADIENT_DEEP_STOP to backgroundColor.copy(alpha = HERO_GRADIENT_DEEP_ALPHA),
                            1.0f to backgroundColor
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            contentAlignment = Alignment.BottomStart
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TitleSlot(state = state.header?.state)
                MetadataSlot(state = state.header?.state, onAction = onAction)
                CriticsRatingsSlot(state = state.header?.state)
            }
        }
    }
}

@Composable
private fun MobileActionAndBodySections(
    state: DetailsViewState,
    callbacks: MobileLayoutCallbacks
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlayButtonsSlot(state = state.playButtons?.state, onAction = callbacks.onAction)
        CollectionButtonsSlot(state = state.collectionButtons?.state, onAction = callbacks.onAction)
    }
    ContinueWatchingSlot(state = state.continueWatching?.state, onAction = callbacks.onAction)
    MediaSourcesSlot(
        isExpanded = state.isSourcesExpanded,
        mediaSourcesList = state.mediaSourcesList,
        torrentInspectorState = state.torrentInspector?.state,
        onClose = { callbacks.onCloseSources?.invoke() },
        onSelectSource = callbacks.onSelectSource,
        onRefreshSources = callbacks.onRefreshSources,
        onAction = callbacks.onAction
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        StatusAndRatingSlot(state = state.userActions?.state, onAction = callbacks.onAction)
        SyncStatusSlot(state = state.syncStatus?.state)
    }
    Spacer(modifier = Modifier.height(12.dp))
    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
        MediaDescriptionSlot(state = state.description?.state)
    }
    Spacer(modifier = Modifier.height(16.dp))
    CastSlot(state = state.cast?.state, onAction = callbacks.onAction)
    Spacer(modifier = Modifier.height(16.dp))
    TvSeasonsSlot(state = state.tvSeasons?.state, onAction = callbacks.onAction)
    Spacer(modifier = Modifier.height(16.dp))
    CommentsSlot(state = state.comments?.state, onAction = callbacks.onAction)
    Spacer(modifier = Modifier.height(16.dp))
    CarouselsSlot(state = state.carousels, onAction = callbacks.onAction, horizontalPadding = 16.dp)
}
