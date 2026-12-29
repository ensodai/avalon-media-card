package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.web.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.motion.AvalonRevealStep
import org.ensodai.avalonmediacard.designsystem.motion.avalonReveal
import org.ensodai.avalonmediacard.designsystem.motion.rememberAvalonReveal
import org.ensodai.avalonmediacard.designsystem.theme.AvalonGradients
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.LocalSidebarInset
import org.ensodai.avalonmediacard.presentation.components.CinematicBackdropImage

private const val HERO_PARALLAX_FACTOR = 0.45f
private const val HERO_FADE_DISTANCE_PX = 750f
private const val LEFT_SCRIM_ALPHA = 0.72f
private const val LEFT_SCRIM_WIDTH_FRACTION = 0.65f
private const val TOP_VIGNETTE_ALPHA = 0.25f
private const val TOP_VIGNETTE_END_STOP = 0.10f
private const val BOTTOM_SCRIM_START_FRACTION = 0.30f
private const val BOTTOM_SCRIM_MAX_ALPHA = 0.85f
private const val MASK_SOLID_END = 0.48f
private const val MASK_MID_STOP = 0.72f
private const val MASK_MID_ALPHA = 0.54f
private const val MASK_LATE_STOP = 0.88f
private const val MASK_LATE_ALPHA = 0.16f
private const val SYNOPSIS_MAX_LINES = 3

private data class WebHeroContentState(
    val headerData: SlotData.Header?,
    val title: String,
    val originalTitle: String?,
    val description: String,
    val playButtons: SlotData.ButtonGroup?,
    val collectionButtons: SlotData.ButtonGroup?,
    val userActions: SlotData.UserActions?,
    val isHeroReady: Boolean,
    val onAction: (Action) -> Unit,
    val primaryFocusRequester: FocusRequester?,
    val onRequestOtherSource: (() -> Unit)?,
    val onOpenWatchParty: (() -> Unit)?
)

@Composable
fun WebHeroSection(
    headerData: SlotData.Header?,
    descriptionData: SlotData.Text?,
    playButtons: SlotData.ButtonGroup?,
    collectionButtons: SlotData.ButtonGroup?,
    userActions: SlotData.UserActions?,
    isHeroReady: Boolean,
    onAction: (Action) -> Unit,
    scrollOffset: Int = 0,
    heroHeight: Dp = 760.dp,
    primaryFocusRequester: FocusRequester? = null,
    onRequestOtherSource: (() -> Unit)? = null,
    onOpenWatchParty: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val backdropUrl = headerData?.backgroundUrl ?: headerData?.posterUrl
    val title = headerData?.title.orEmpty()
    val originalTitle = headerData?.originalTitle?.takeIf { it.isNotBlank() && it != title }
    val description = descriptionData?.content?.takeIf { it.isNotBlank() } ?: headerData?.tagline.orEmpty()
    val canvas = AvalonTheme.colors.bgCanvas
    val contentState = WebHeroContentState(
        headerData = headerData,
        title = title,
        originalTitle = originalTitle,
        description = description,
        playButtons = playButtons,
        collectionButtons = collectionButtons,
        userActions = userActions,
        isHeroReady = isHeroReady,
        onAction = onAction,
        primaryFocusRequester = primaryFocusRequester,
        onRequestOtherSource = onRequestOtherSource,
        onOpenWatchParty = onOpenWatchParty
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heroHeight)
            .clipToBounds()
    ) {
        if (!backdropUrl.isNullOrBlank()) {
            WebHeroBackdropImage(
                backdropUrl = backdropUrl,
                title = title,
                scrollOffset = scrollOffset,
                canvas = canvas
            )
        }
        WebHeroContentContainer(state = contentState)
    }
}

@Composable
private fun WebHeroBackdropImage(
    backdropUrl: String,
    title: String,
    scrollOffset: Int,
    canvas: Color
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .webBackdropAlphaMask(scrollOffset = scrollOffset)
    ) {
        CinematicBackdropImage(
            model = backdropUrl,
            contentDescription = title,
            alignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = scrollOffset * HERO_PARALLAX_FACTOR }
        )
        WebHeroScrimOverlays(canvas = canvas)
    }
}

private fun Modifier.webBackdropAlphaMask(scrollOffset: Int): Modifier = this
    .graphicsLayer {
        compositingStrategy = CompositingStrategy.Offscreen
        alpha = (1f - scrollOffset / HERO_FADE_DISTANCE_PX).coerceIn(0f, 1f)
    }
    .drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.Black,
                    MASK_SOLID_END to Color.Black,
                    MASK_MID_STOP to Color.Black.copy(alpha = MASK_MID_ALPHA),
                    MASK_LATE_STOP to Color.Black.copy(alpha = MASK_LATE_ALPHA),
                    1.0f to Color.Transparent
                )
            ),
            blendMode = BlendMode.DstIn
        )
    }

@Composable
private fun WebHeroScrimOverlays(canvas: Color) {
    val leftStops = AvalonGradients.larsenStops(color = canvas, maxAlpha = LEFT_SCRIM_ALPHA, isReversed = true)
        .map { (pos, col) -> (pos * LEFT_SCRIM_WIDTH_FRACTION) to col }
        .toTypedArray()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.horizontalGradient(colorStops = leftStops))
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to canvas.copy(alpha = TOP_VIGNETTE_ALPHA),
                        TOP_VIGNETTE_END_STOP to Color.Transparent
                    )
                )
            )
    )
    WebHeroBottomFadeScrim(canvas = canvas)
}

@Composable
private fun WebHeroBottomFadeScrim(canvas: Color) {
    val range = 1f - BOTTOM_SCRIM_START_FRACTION
    val bottomStops = AvalonGradients.larsenStops(color = canvas, maxAlpha = BOTTOM_SCRIM_MAX_ALPHA)
        .map { (pos, col) -> (BOTTOM_SCRIM_START_FRACTION + pos * range) to col }
        .toTypedArray()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(colorStops = bottomStops))
    )
}

/**
 * Keeps the hero canvas bare until text and actions have resolved (no variable-height text skeletons),
 * then reveals text and toolbar as one restrained two-step gesture in their final geometry.
 */
@Composable
private fun WebHeroContentContainer(state: WebHeroContentState) {
    Box(
        modifier = Modifier.fillMaxSize().padding(start = LocalSidebarInset.current, bottom = 44.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        if (state.isHeroReady) {
            WebHeroLoadedContent(
                state = state,
                modifier = Modifier
                    .widthIn(max = 1320.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 48.dp)
            )
        }
    }
}

@Composable
private fun WebHeroLoadedContent(state: WebHeroContentState, modifier: Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.Start) {
        WebHeroTextBlock(
            state = state,
            modifier = Modifier.avalonReveal(rememberAvalonReveal(AvalonRevealStep.Headline))
        )
        Spacer(modifier = Modifier.height(28.dp))
        WebActionToolbar(
            playButtons = state.playButtons,
            collectionButtons = state.collectionButtons,
            userActions = state.userActions,
            isLoading = false,
            onAction = state.onAction,
            primaryFocusRequester = state.primaryFocusRequester,
            onRequestOtherSource = state.onRequestOtherSource,
            onOpenWatchParty = state.onOpenWatchParty,
            modifier = Modifier.avalonReveal(rememberAvalonReveal(AvalonRevealStep.Actions))
        )
    }
}

@Composable
private fun WebHeroTextBlock(state: WebHeroContentState, modifier: Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.Start) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AvalonText(
                text = state.title,
                style = AvalonTheme.typography.displayHero,
                color = AvalonTheme.colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (state.originalTitle != null) {
                AvalonText(
                    text = state.originalTitle,
                    style = AvalonTheme.typography.metadata,
                    color = AvalonTheme.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        WebMetaLine(headerData = state.headerData, isLoading = false)
        if (state.description.isNotBlank()) {
            AvalonText(
                text = state.description,
                style = AvalonTheme.typography.bodySynopsis,
                color = AvalonTheme.colors.textBody,
                maxLines = SYNOPSIS_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 20.dp).widthIn(max = 560.dp)
            )
        }
    }
}
