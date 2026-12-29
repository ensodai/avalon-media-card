package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.tv

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.settings_title
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Settings
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.designsystem.motion.AvalonRevealStep
import org.ensodai.avalonmediacard.designsystem.motion.avalonReveal
import org.ensodai.avalonmediacard.designsystem.motion.rememberAvalonReveal
import org.ensodai.avalonmediacard.presentation.LocalSidebarInset
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.initialFocus
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.logFocus
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.LocalTvDrawerNavigator
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.backdropImageSlot.BackdropImageSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.carouselsSlot.CarouselsSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.castSlot.CastSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.collectionButtonsSlot.CollectionButtonsSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.collectionButtonsSlot.SecondaryActionButton
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.commentsSlot.CommentsSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.continueWatchingSlot.ContinueWatchingSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.mediaDescriptionSlot.MediaDescriptionSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.mediaSourcesSlot.MediaSourcesSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.metadataSlot.MetadataSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.playButtonsSlot.PlayButtonsSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.statusAndRatingSlot.StatusAndRatingSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.syncStatusSlot.SyncStatusSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.titleSlot.TitleSlot
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.tv.components.MediaDetailsSettingsDrawerScreen
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.tv.components.TvTvSeasonsSection
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.web.resolveSeasonsSlotState
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.viewState.DetailsViewState
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyStep
import org.jetbrains.compose.resources.stringResource

private const val TV_BACKDROP_HEIGHT_RATIO = 0.85f
private const val TV_BACKDROP_PARALLAX = 0.3f
private const val TV_BACKDROP_FADE_PX = 800f
private const val TV_GRADIENT_MID_STOP = 0.35f
private const val TV_GRADIENT_MID_ALPHA = 0.22f
private const val TV_GRADIENT_DEEP_STOP = 0.72f
private const val TV_GRADIENT_DEEP_ALPHA = 0.60f
private const val TV_MASK_SOLID_END = 0.50f
private const val TV_MASK_SOFT_MID = 0.78f
private const val TV_MASK_SOFT_ALPHA = 0.42f
private const val TV_LEFT_SCRIM_ALPHA = 0.56f
private const val TV_LEFT_SCRIM_END = 0.22f
private const val TV_HERO_HEIGHT_RATIO = 0.7f
private const val TV_COLUMN_WEIGHT = 0.5f
private const val TV_DESCRIPTION_FADE_MS = 300

internal data class TvLayoutCallbacks(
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
internal fun TvDetailsBackdropLayer(
    state: DetailsViewState,
    screenHeight: Dp,
    scrollValue: Int,
    backgroundColor: Color
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(screenHeight * TV_BACKDROP_HEIGHT_RATIO)
            .tvBackdropAlphaMask(scrollValue = scrollValue)
    ) {
        BackdropImageSlot(state = state.header?.state)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to backgroundColor.copy(alpha = TV_LEFT_SCRIM_ALPHA),
                            TV_LEFT_SCRIM_END to Color.Transparent
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            TV_GRADIENT_MID_STOP to backgroundColor.copy(alpha = TV_GRADIENT_MID_ALPHA),
                            TV_GRADIENT_DEEP_STOP to backgroundColor.copy(alpha = TV_GRADIENT_DEEP_ALPHA),
                            1.0f to backgroundColor.copy(alpha = TV_GRADIENT_DEEP_ALPHA)
                        )
                    )
                )
        )
    }
}

private fun Modifier.tvBackdropAlphaMask(scrollValue: Int): Modifier = this
    .graphicsLayer {
        compositingStrategy = CompositingStrategy.Offscreen
        translationY = -scrollValue * TV_BACKDROP_PARALLAX
        alpha = 1f - (scrollValue / TV_BACKDROP_FADE_PX).coerceIn(0f, 1f)
    }
    .drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.Black,
                    TV_MASK_SOLID_END to Color.Black,
                    TV_MASK_SOFT_MID to Color.Black.copy(alpha = TV_MASK_SOFT_ALPHA),
                    1.0f to Color.Transparent
                )
            ),
            blendMode = BlendMode.DstIn
        )
    }

@Composable
internal fun TvDetailsScrollContent(
    state: DetailsViewState,
    callbacks: TvLayoutCallbacks,
    scrollState: ScrollState,
    screenHeight: Dp,
    buttonsFocusRequester: FocusRequester,
    focusZone: MutableState<TvFocusZone>,
    isDescriptionVisible: Boolean
) {
    val sidebarInset = LocalSidebarInset.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = sidebarInset)
            .verticalScroll(scrollState)
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Top
    ) {
        TvDetailsHeroTitleBox(
            state = state,
            screenHeight = screenHeight,
            onAction = callbacks.onAction,
            onFocusZoneHeader = { focusZone.value = TvFocusZone.HEADER }
        )
        TvDetailsMainColumns(
            state = state,
            callbacks = callbacks,
            buttonsFocusRequester = buttonsFocusRequester,
            focusZone = focusZone,
            isDescriptionVisible = isDescriptionVisible
        )
        TvDetailsSecondarySections(
            state = state,
            onAction = callbacks.onAction,
            onFocusZoneChange = { focusZone.value = it }
        )
    }
}

@Composable
private fun TvDetailsHeroTitleBox(
    state: DetailsViewState,
    screenHeight: Dp,
    onAction: (Action) -> Unit,
    onFocusZoneHeader: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(screenHeight * TV_HERO_HEIGHT_RATIO)
            .padding(start = 32.dp, end = 32.dp, bottom = 16.dp),
        contentAlignment = Alignment.BottomStart
    ) {
        val headerState = state.header?.state
        val isHeaderReady = headerState != null && !headerState.isInitialLoading && headerState.data != null
        if (isHeaderReady) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.hasFocus) onFocusZoneHeader() }
                    .focusGroup(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TitleSlot(
                    state = headerState,
                    modifier = Modifier.avalonReveal(rememberAvalonReveal(AvalonRevealStep.Headline))
                )
                MetadataSlot(
                    state = headerState,
                    onAction = onAction,
                    modifier = Modifier.avalonReveal(rememberAvalonReveal(AvalonRevealStep.Supporting))
                )
            }
        }
    }
}

@Composable
private fun TvDetailsMainColumns(
    state: DetailsViewState,
    callbacks: TvLayoutCallbacks,
    buttonsFocusRequester: FocusRequester,
    focusZone: MutableState<TvFocusZone>,
    isDescriptionVisible: Boolean
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(modifier = Modifier.weight(TV_COLUMN_WEIGHT), verticalArrangement = Arrangement.Top) {
            TvDetailsButtonsRow(
                state = state,
                callbacks = callbacks,
                buttonsFocusRequester = buttonsFocusRequester,
                onHeaderFocus = { focusZone.value = TvFocusZone.HEADER }
            )
            TvDetailsMiddleControls(
                state = state,
                callbacks = callbacks,
                buttonsFocusRequester = buttonsFocusRequester,
                onMiddleFocus = { focusZone.value = TvFocusZone.MIDDLE }
            )
        }
        TvDetailsDescriptionColumn(
            descriptionState = state.description?.state,
            isDescriptionVisible = isDescriptionVisible,
            onMiddleFocus = { focusZone.value = TvFocusZone.MIDDLE },
            modifier = Modifier.weight(TV_COLUMN_WEIGHT)
        )
    }
}

@Composable
private fun TvDetailsButtonsRow(
    state: DetailsViewState,
    callbacks: TvLayoutCallbacks,
    buttonsFocusRequester: FocusRequester,
    onHeaderFocus: () -> Unit
) {
    val areButtonsReady = state.header?.state?.let { !it.isInitialLoading && it.data != null } == true &&
        state.playButtons?.state?.isInitialLoading != true
    Row(
        modifier = Modifier
            .initialFocus(buttonsFocusRequester)
            .focusRequester(buttonsFocusRequester)
            .focusRestorer()
            .focusGroup()
            .onFocusChanged { if (it.hasFocus) onHeaderFocus() }
            .logFocus("DetailsButtonsRow")
            .padding(start = 32.dp, bottom = 16.dp)
            .avalonReveal(rememberAvalonReveal(AvalonRevealStep.Actions, visible = areButtonsReady)),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlayButtonsSlot(state = state.playButtons?.state, onAction = callbacks.onAction)
        CollectionButtonsSlot(state = state.collectionButtons?.state, onAction = callbacks.onAction)
        if (callbacks.onOpenWatchParty != null || callbacks.onRequestOtherSource != null) {
            TvDetailsSettingsButton(callbacks = callbacks)
        }
    }
}

@Composable
private fun TvDetailsSettingsButton(callbacks: TvLayoutCallbacks) {
    val drawerNavigator = LocalTvDrawerNavigator.current
    val settingsFocusRequester = remember { FocusRequester() }
    val settingsDrawerTitle = stringResource(Res.string.settings_title)
    SecondaryActionButton(
        icon = Lucide.Settings,
        tint = Color.White,
        modifier = Modifier.focusRequester(settingsFocusRequester),
        onClick = {
            drawerNavigator.open(
                screen = MediaDetailsSettingsDrawerScreen(
                    title = settingsDrawerTitle,
                    callerFocusRequester = settingsFocusRequester,
                    onOpenWatchParty = callbacks.onOpenWatchParty?.let { openWp ->
                        { openWp(WatchPartyStep.SETUP, null) }
                    },
                    onRequestOtherSource = callbacks.onRequestOtherSource
                ),
                caller = settingsFocusRequester
            )
        }
    )
}

@Composable
private fun TvDetailsMiddleControls(
    state: DetailsViewState,
    callbacks: TvLayoutCallbacks,
    buttonsFocusRequester: FocusRequester,
    onMiddleFocus: () -> Unit
) {
    Column(modifier = Modifier.onFocusChanged { if (it.hasFocus) onMiddleFocus() }) {
        Box(modifier = Modifier.focusGroup()) {
            ContinueWatchingSlot(state = state.continueWatching?.state, onAction = callbacks.onAction)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Box(modifier = Modifier.focusGroup()) {
            MediaSourcesSlot(
                isExpanded = state.isSourcesExpanded,
                mediaSourcesList = state.mediaSourcesList,
                torrentInspectorState = state.torrentInspector?.state,
                callerFocusRequester = buttonsFocusRequester,
                onClose = { callbacks.onCloseSources?.invoke() },
                onSelectSource = callbacks.onSelectSource,
                onRefreshSources = callbacks.onRefreshSources,
                onAction = callbacks.onAction
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
                .padding(top = 16.dp)
                .focusGroup(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StatusAndRatingSlot(state = state.userActions?.state, onAction = callbacks.onAction)
            SyncStatusSlot(state = state.syncStatus?.state)
        }
    }
}

@Composable
private fun TvDetailsDescriptionColumn(
    descriptionState: org.ensodai.avalonmediacard.presentation.core.SlotUiState<
        org.ensodai.avalonmediacard.contract.slot.SlotData.Text
    >?,
    isDescriptionVisible: Boolean,
    onMiddleFocus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val descriptionAlpha by animateFloatAsState(
        targetValue = if (isDescriptionVisible) 1f else 0f,
        animationSpec = tween(durationMillis = TV_DESCRIPTION_FADE_MS)
    )
    Column(
        modifier = modifier
            .alpha(descriptionAlpha)
            .focusProperties {
                if (!isDescriptionVisible) {
                    onEnter = { FocusRequester.Cancel }
                }
            }
            .onFocusChanged { if (it.hasFocus) onMiddleFocus() },
        verticalArrangement = Arrangement.Top
    ) {
        Box(modifier = Modifier.focusGroup()) {
            MediaDescriptionSlot(state = descriptionState)
        }
    }
}

@Composable
private fun TvDetailsSecondarySections(
    state: DetailsViewState,
    onAction: (Action) -> Unit,
    onFocusZoneChange: (TvFocusZone) -> Unit
) {
    Spacer(modifier = Modifier.height(24.dp))
    Box(
        modifier = Modifier
            .focusGroup()
            .onFocusChanged { if (it.hasFocus) onFocusZoneChange(TvFocusZone.MIDDLE) }
    ) {
        CastSlot(state = state.cast?.state, onAction = onAction)
    }
    Spacer(modifier = Modifier.height(24.dp))
    Box(modifier = Modifier.focusGroup()) {
        TvTvSeasonsSection(
            state = state.resolveSeasonsSlotState(),
            onAction = onAction,
            onHeaderFocus = { onFocusZoneChange(TvFocusZone.SEASONS_HEADER) },
            onBannerFocus = { onFocusZoneChange(TvFocusZone.SEASONS_BANNER) },
            onEpisodesFocus = { onFocusZoneChange(TvFocusZone.SEASONS_EPISODES) }
        )
    }
    Spacer(modifier = Modifier.height(24.dp))
    Box(
        modifier = Modifier
            .focusGroup()
            .onFocusChanged { if (it.hasFocus) onFocusZoneChange(TvFocusZone.BOTTOM) }
    ) {
        CommentsSlot(state = state.comments?.state, onAction = onAction, horizontalPadding = 32.dp)
    }
    Spacer(modifier = Modifier.height(24.dp))
    Box(
        modifier = Modifier
            .focusGroup()
            .onFocusChanged { if (it.hasFocus) onFocusZoneChange(TvFocusZone.BOTTOM) }
    ) {
        CarouselsSlot(state = state.carousels, onAction = onAction, horizontalPadding = 32.dp)
    }
}
