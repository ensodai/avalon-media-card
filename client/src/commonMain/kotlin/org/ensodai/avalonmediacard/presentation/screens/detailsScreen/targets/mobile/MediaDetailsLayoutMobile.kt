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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.motion.AvalonRevealStep
import org.ensodai.avalonmediacard.designsystem.motion.avalonReveal
import org.ensodai.avalonmediacard.designsystem.motion.rememberAvalonReveal
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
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
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.web.resolveSeasonsSlotState
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.viewState.DetailsViewState

private const val HERO_GRADIENT_MID_STOP = 0.4f
private const val HERO_GRADIENT_MID_ALPHA = 0.3f
private const val HERO_GRADIENT_DEEP_STOP = 0.75f
private const val HERO_GRADIENT_DEEP_ALPHA = 0.65f
private const val MOBILE_MASK_SOLID_END = 0.52f
private const val MOBILE_MASK_SOFT_MID = 0.80f
private const val MOBILE_MASK_SOFT_ALPHA = 0.42f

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

    Box(modifier = modifier.fillMaxSize()) {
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
                onRequestOtherSource = onRequestOtherSource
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
    val headerState = state.header?.state
    val isHeaderReady = headerState != null && !headerState.isInitialLoading && headerState.data != null
    Box(modifier = Modifier.fillMaxWidth().height(340.dp)) {
        MobileHeroBackdrop(headerState = headerState, backgroundColor = backgroundColor)
        if (isHeaderReady) {
            MobileHeroOverlayText(headerState = headerState, onAction = onAction)
        }
    }
}

@Composable
private fun MobileHeroBackdrop(
    headerState: SlotUiState<SlotData.Header>?,
    backgroundColor: Color
) {
    Box(modifier = Modifier.fillMaxSize().mobileBackdropAlphaMask()) {
        BackdropImageSlot(state = headerState)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            HERO_GRADIENT_MID_STOP to backgroundColor.copy(alpha = HERO_GRADIENT_MID_ALPHA),
                            HERO_GRADIENT_DEEP_STOP to backgroundColor.copy(alpha = HERO_GRADIENT_DEEP_ALPHA),
                            1.0f to backgroundColor.copy(alpha = HERO_GRADIENT_DEEP_ALPHA)
                        )
                    )
                )
        )
    }
}

@Composable
private fun MobileHeroOverlayText(
    headerState: SlotUiState<SlotData.Header>,
    onAction: (Action) -> Unit
) {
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
            TitleSlot(
                state = headerState,
                modifier = Modifier.avalonReveal(rememberAvalonReveal(AvalonRevealStep.Headline))
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.avalonReveal(rememberAvalonReveal(AvalonRevealStep.Supporting))
            ) {
                MetadataSlot(state = headerState, onAction = onAction)
                CriticsRatingsSlot(state = headerState)
            }
        }
    }
}

private fun Modifier.mobileBackdropAlphaMask(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.Black,
                    MOBILE_MASK_SOLID_END to Color.Black,
                    MOBILE_MASK_SOFT_MID to Color.Black.copy(alpha = MOBILE_MASK_SOFT_ALPHA),
                    1.0f to Color.Transparent
                )
            ),
            blendMode = BlendMode.DstIn
        )
    }

@Composable
private fun MobileActionAndBodySections(
    state: DetailsViewState,
    callbacks: MobileLayoutCallbacks
) {
    MobileActionButtonsRow(state = state, onAction = callbacks.onAction)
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
    MobileSecondarySections(state = state, onAction = callbacks.onAction)
}

@Composable
private fun MobileActionButtonsRow(
    state: DetailsViewState,
    onAction: (Action) -> Unit
) {
    val areButtonsReady = state.header?.state?.let { !it.isInitialLoading && it.data != null } == true &&
        state.playButtons?.state?.isInitialLoading != true
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .avalonReveal(rememberAvalonReveal(AvalonRevealStep.Actions, visible = areButtonsReady)),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlayButtonsSlot(state = state.playButtons?.state, onAction = onAction)
        CollectionButtonsSlot(state = state.collectionButtons?.state, onAction = onAction)
    }
}

@Composable
private fun MobileSecondarySections(
    state: DetailsViewState,
    onAction: (Action) -> Unit
) {
    Spacer(modifier = Modifier.height(12.dp))
    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
        MediaDescriptionSlot(state = state.description?.state)
    }
    Spacer(modifier = Modifier.height(16.dp))
    CastSlot(state = state.cast?.state, onAction = onAction)
    Spacer(modifier = Modifier.height(16.dp))
    TvSeasonsSlot(state = state.resolveSeasonsSlotState(), onAction = onAction)
    Spacer(modifier = Modifier.height(16.dp))
    CommentsSlot(state = state.comments?.state, onAction = onAction, horizontalPadding = 16.dp)
    Spacer(modifier = Modifier.height(16.dp))
    CarouselsSlot(state = state.carousels, onAction = onAction, horizontalPadding = 16.dp)
}
