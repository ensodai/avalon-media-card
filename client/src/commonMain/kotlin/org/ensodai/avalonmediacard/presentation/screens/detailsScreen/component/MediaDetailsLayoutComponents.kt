package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

private const val TV_HEADER_PIVOT = 0.9f
private const val TV_BODY_PIVOT = 0.35f
private const val HALF_DIVISOR = 2f
private const val TV_SCROLL_THRESHOLD_RATIO = 0.3f
private const val TV_BACKDROP_HEIGHT_RATIO = 0.85f
private const val TV_BACKDROP_PARALLAX = 0.3f
private const val TV_BACKDROP_FADE_PX = 800f
private const val TV_HERO_HEIGHT_RATIO = 0.7f
private const val GRADIENT_STOP_MID = 0.3f
private const val GRADIENT_STOP_DEEP = 0.6f
private const val GRADIENT_ALPHA_MID = 0.2f
private const val GRADIENT_ALPHA_DEEP = 0.7f
private const val COLUMN_HALF_WEIGHT = 0.5f
private const val DESCRIPTION_FADE_MS = 300
private const val WEB_BACKDROP_PARALLAX = 0.5f
private const val WEB_BACKDROP_FADE_PX = 600f

internal data class MediaDetailsSlotContent(
    val backdrop: @Composable () -> Unit,
    val title: @Composable () -> Unit,
    val metadata: @Composable () -> Unit,
    val criticsRatings: @Composable () -> Unit,
    val playButtons: @Composable () -> Unit,
    val collectionButtons: @Composable () -> Unit,
    val continueWatching: @Composable () -> Unit,
    val statusAndRating: @Composable () -> Unit,
    val syncStatus: @Composable () -> Unit,
    val description: @Composable () -> Unit,
    val tvSeasons: @Composable () -> Unit,
    val mediaSources: @Composable () -> Unit,
    val cast: @Composable () -> Unit,
    val carousels: @Composable () -> Unit,
    val comments: @Composable () -> Unit,
    val otherContent: @Composable ColumnScope.() -> Unit,
    val playerSlot: @Composable () -> Unit
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MediaDetailsTvScaffold(
    slots: MediaDetailsSlotContent,
    isPlayerOpen: Boolean,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val backgroundColor = AvalonTheme.colors.background
    val buttonsFocusRequester = remember { FocusRequester() }
    val headerFocusState = remember { mutableStateOf(true) }

    LaunchedEffect(isPlayerOpen) {
        if (!isPlayerOpen) { buttonsFocusRequester.safeRequestFocus().let { } }
    }

    val dynamicSpec = remember {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
                val pivot = if (headerFocusState.value) TV_HEADER_PIVOT else TV_BODY_PIVOT
                val elementCenter = offset + (size / HALF_DIVISOR)
                return elementCenter - (containerSize * pivot)
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize().background(backgroundColor)) {
        val screenHeight = maxHeight
        val scrollThresholdPx = with(LocalDensity.current) { (maxHeight * TV_SCROLL_THRESHOLD_RATIO).toPx() }
        val isDescriptionVisible = !headerFocusState.value || scrollState.value > scrollThresholdPx

        TvParallaxBackdrop(
            backdrop = slots.backdrop,
            screenHeight = screenHeight,
            scrollValue = scrollState.value,
            backgroundColor = backgroundColor
        )
        CompositionLocalProvider(LocalBringIntoViewSpec provides dynamicSpec) {
            TvDetailsScrollBody(
                slots = slots,
                scrollState = scrollState,
                screenHeight = screenHeight,
                buttonsFocusRequester = buttonsFocusRequester,
                headerFocusState = headerFocusState,
                isDescriptionVisible = isDescriptionVisible
            )
        }
        slots.playerSlot()
    }
}

@Composable
private fun TvParallaxBackdrop(
    backdrop: @Composable () -> Unit,
    screenHeight: Dp,
    scrollValue: Int,
    backgroundColor: Color
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(screenHeight * TV_BACKDROP_HEIGHT_RATIO)
            .graphicsLayer {
                translationY = -scrollValue * TV_BACKDROP_PARALLAX
                alpha = 1f - (scrollValue / TV_BACKDROP_FADE_PX).coerceIn(0f, 1f)
            }
    ) {
        backdrop()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            GRADIENT_STOP_MID to backgroundColor.copy(alpha = GRADIENT_ALPHA_MID),
                            GRADIENT_STOP_DEEP to backgroundColor.copy(alpha = GRADIENT_ALPHA_DEEP),
                            1.0f to backgroundColor
                        )
                    )
                )
        )
    }
}

@Composable
private fun TvDetailsScrollBody(
    slots: MediaDetailsSlotContent,
    scrollState: androidx.compose.foundation.ScrollState,
    screenHeight: Dp,
    buttonsFocusRequester: FocusRequester,
    headerFocusState: MutableState<Boolean>,
    isDescriptionVisible: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Top
    ) {
        TvHeroHeaderArea(
            slots = slots,
            screenHeight = screenHeight,
            onHeaderFocus = { headerFocusState.value = true }
        )
        TvMainColumnsRow(
            slots = slots,
            buttonsFocusRequester = buttonsFocusRequester,
            headerFocusState = headerFocusState,
            isDescriptionVisible = isDescriptionVisible
        )
        MediaDetailsFooterSlots(slots = slots)
    }
}

@Composable
private fun TvHeroHeaderArea(
    slots: MediaDetailsSlotContent,
    screenHeight: Dp,
    onHeaderFocus: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(screenHeight * TV_HERO_HEIGHT_RATIO)
            .padding(start = 32.dp, end = 32.dp, bottom = 16.dp),
        contentAlignment = Alignment.BottomStart
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { if (it.hasFocus) onHeaderFocus() }
                .focusGroup(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            slots.title()
            slots.metadata()
            slots.criticsRatings()
        }
    }
}

@Composable
private fun TvMainColumnsRow(
    slots: MediaDetailsSlotContent,
    buttonsFocusRequester: FocusRequester,
    headerFocusState: MutableState<Boolean>,
    isDescriptionVisible: Boolean
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        TvActionsAndStatusColumn(
            slots = slots,
            buttonsFocusRequester = buttonsFocusRequester,
            headerFocusState = headerFocusState,
            modifier = Modifier.weight(COLUMN_HALF_WEIGHT)
        )
        TvDescriptionColumn(
            description = slots.description,
            isDescriptionVisible = isDescriptionVisible,
            onFocusBody = { headerFocusState.value = false },
            modifier = Modifier.weight(COLUMN_HALF_WEIGHT)
        )
    }
}

@Composable
private fun TvDescriptionColumn(
    description: @Composable () -> Unit,
    isDescriptionVisible: Boolean,
    onFocusBody: () -> Unit,
    modifier: Modifier = Modifier
) {
    val descriptionAlpha by animateFloatAsState(
        targetValue = if (isDescriptionVisible) 1f else 0f,
        animationSpec = tween(durationMillis = DESCRIPTION_FADE_MS)
    )
    Column(
        modifier = modifier
            .alpha(descriptionAlpha)
            .focusProperties {
                if (!isDescriptionVisible) {
                    onEnter = { FocusRequester.Cancel }
                }
            }
            .onFocusChanged { if (it.hasFocus) onFocusBody() },
        verticalArrangement = Arrangement.Top
    ) {
        Box(modifier = Modifier.focusGroup()) { description() }
    }
}

@Composable
internal fun MediaDetailsWebScaffold(
    slots: MediaDetailsSlotContent,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    Box {
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.Top
        ) {
            WebHeroBackdropSection(slots = slots, scrollValue = scrollState.value)
            Spacer(modifier = Modifier.height(16.dp))
            Box(modifier = Modifier.focusGroup()) { slots.continueWatching() }
            Spacer(modifier = Modifier.height(8.dp))
            Box(modifier = Modifier.focusGroup()) { slots.mediaSources() }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp).focusGroup(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                slots.statusAndRating()
                slots.syncStatus()
            }
            Spacer(modifier = Modifier.height(24.dp))
            Box(modifier = Modifier.focusGroup()) { slots.description() }
            MediaDetailsFooterSlots(slots = slots)
        }
        slots.playerSlot()
    }
}

@Composable
private fun WebHeroBackdropSection(
    slots: MediaDetailsSlotContent,
    scrollValue: Int
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(560.dp)
            .background(Color.Black)
            .clipToBounds()
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    translationY = scrollValue * WEB_BACKDROP_PARALLAX
                    alpha = 1f - (scrollValue / WEB_BACKDROP_FADE_PX).coerceIn(0f, 1f)
                }
        ) {
            slots.backdrop()
        }
        WebHeroGradientScrim()
        WebHeroBottomInfo(slots = slots)
    }
}
