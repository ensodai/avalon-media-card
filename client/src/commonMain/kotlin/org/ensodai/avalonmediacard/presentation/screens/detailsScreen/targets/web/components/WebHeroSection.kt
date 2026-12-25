package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.web.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.LocalSidebarInset
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder

private const val HERO_PARALLAX_FACTOR = 0.45f
private const val HERO_FADE_DISTANCE_PX = 750f
private const val LEFT_SCRIM_ALPHA = 0.56f
private const val LEFT_SCRIM_END_STOP = 0.20f
private const val TOP_VIGNETTE_ALPHA = 0.25f
private const val TOP_VIGNETTE_END_STOP = 0.08f
private const val BOTTOM_FADE_CLEAR_STOP = 0.42f
private const val BOTTOM_FADE_MID_STOP = 0.68f
private const val BOTTOM_FADE_MID_ALPHA = 0.48f
private const val BOTTOM_FADE_DEEP_STOP = 0.85f
private const val BOTTOM_FADE_DEEP_ALPHA = 0.68f
private const val MASK_SOLID_END = 0.45f
private const val MASK_MID_STOP = 0.70f
private const val MASK_MID_ALPHA = 0.58f
private const val MASK_LATE_STOP = 0.88f
private const val MASK_LATE_ALPHA = 0.18f
private const val HERO_CROSSFADE_MS = 300
private const val SKELETON_DESC_LINE1_WIDTH = 0.85f
private const val SKELETON_DESC_LINE2_WIDTH = 0.55f
private const val SYNOPSIS_MAX_LINES = 3

private data class WebHeroContentState(
    val headerData: SlotData.Header?,
    val title: String,
    val originalTitle: String?,
    val description: String,
    val playButtons: SlotData.ButtonGroup?,
    val collectionButtons: SlotData.ButtonGroup?,
    val userActions: SlotData.UserActions?,
    val isHeaderLoading: Boolean,
    val isDescriptionLoading: Boolean,
    val isPlayButtonsLoading: Boolean,
    val onAction: (Action) -> Unit,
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
    isHeaderLoading: Boolean = false,
    isDescriptionLoading: Boolean = false,
    isPlayButtonsLoading: Boolean = false,
    onAction: (Action) -> Unit,
    scrollOffset: Int = 0,
    heroHeight: Dp = 760.dp,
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
        isHeaderLoading = isHeaderLoading,
        isDescriptionLoading = isDescriptionLoading,
        isPlayButtonsLoading = isPlayButtonsLoading,
        onAction = onAction,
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
        ShimmerImage(
            model = backdropUrl,
            contentDescription = title,
            contentScale = ContentScale.Crop,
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
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.0f to canvas.copy(alpha = LEFT_SCRIM_ALPHA),
                        LEFT_SCRIM_END_STOP to Color.Transparent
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
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color.Transparent,
                        BOTTOM_FADE_CLEAR_STOP to Color.Transparent,
                        BOTTOM_FADE_MID_STOP to canvas.copy(alpha = BOTTOM_FADE_MID_ALPHA),
                        BOTTOM_FADE_DEEP_STOP to canvas.copy(alpha = BOTTOM_FADE_DEEP_ALPHA),
                        1.0f to canvas.copy(alpha = BOTTOM_FADE_DEEP_ALPHA)
                    )
                )
            )
    )
}

@Composable
private fun WebHeroContentContainer(state: WebHeroContentState) {
    Box(
        modifier = Modifier.fillMaxSize().padding(start = LocalSidebarInset.current, bottom = 44.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 1320.dp)
                .fillMaxWidth()
                .padding(horizontal = 48.dp),
            horizontalAlignment = Alignment.Start
        ) {
            WebHeroTitleBlock(
                title = state.title,
                originalTitle = state.originalTitle,
                isLoading = state.isHeaderLoading
            )
            Spacer(modifier = Modifier.height(14.dp))
            WebMetaLine(
                headerData = state.headerData,
                isLoading = state.isHeaderLoading,
                onAction = state.onAction
            )
            WebHeroDescriptionBlock(
                description = state.description,
                isLoading = state.isDescriptionLoading
            )
            Spacer(modifier = Modifier.height(28.dp))
            WebActionToolbar(
                playButtons = state.playButtons,
                collectionButtons = state.collectionButtons,
                userActions = state.userActions,
                isLoading = state.isPlayButtonsLoading,
                onAction = state.onAction,
                onRequestOtherSource = state.onRequestOtherSource,
                onOpenWatchParty = state.onOpenWatchParty
            )
        }
    }
}

@Composable
private fun WebHeroTitleBlock(
    title: String,
    originalTitle: String?,
    isLoading: Boolean
) {
    Crossfade(
        targetState = isLoading,
        animationSpec = tween(HERO_CROSSFADE_MS, easing = FastOutSlowInEasing)
    ) { loading ->
        when {
            loading -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.width(360.dp).height(44.dp).shimmerPlaceholder(true, AvalonTheme.shapes.segmentThumb))
                Box(Modifier.width(220.dp).height(18.dp).shimmerPlaceholder(true, AvalonTheme.shapes.micro))
            }
            title.isNotBlank() -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AvalonText(
                    text = title,
                    style = AvalonTheme.typography.displayHero,
                    color = AvalonTheme.colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (originalTitle != null) {
                    AvalonText(
                        text = originalTitle,
                        style = AvalonTheme.typography.metadata,
                        color = AvalonTheme.colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun WebHeroDescriptionBlock(
    description: String,
    isLoading: Boolean
) {
    Crossfade(
        targetState = isLoading,
        animationSpec = tween(HERO_CROSSFADE_MS, easing = FastOutSlowInEasing)
    ) { loading ->
        when {
            loading -> Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 20.dp).widthIn(max = 560.dp).fillMaxWidth()
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(SKELETON_DESC_LINE1_WIDTH)
                        .height(14.dp)
                        .shimmerPlaceholder(true, AvalonTheme.shapes.micro)
                )
                Box(
                    Modifier
                        .fillMaxWidth(SKELETON_DESC_LINE2_WIDTH)
                        .height(14.dp)
                        .shimmerPlaceholder(true, AvalonTheme.shapes.micro)
                )
            }
            description.isNotBlank() -> Column(modifier = Modifier.padding(top = 20.dp)) {
                AvalonText(
                    text = description,
                    style = AvalonTheme.typography.bodySynopsis,
                    color = AvalonTheme.colors.textBody,
                    maxLines = SYNOPSIS_MAX_LINES,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 560.dp)
                )
            }
        }
    }
}
