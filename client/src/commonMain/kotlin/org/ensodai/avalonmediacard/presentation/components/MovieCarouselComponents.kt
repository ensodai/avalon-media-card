package org.ensodai.avalonmediacard.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.contract.model.ClickstreamContext
import org.ensodai.avalonmediacard.contract.model.ClickstreamPayload
import org.ensodai.avalonmediacard.contract.model.ClickstreamTargetType
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionNavigate
import org.ensodai.avalonmediacard.contract.slot.MovieCarouselItem
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonGradients
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.telemetry.LocalTelemetryTracker
import org.ensodai.avalonmediacard.presentation.telemetry.TelemetryTracker

private const val INACTIVE_HEADER_ALPHA = 0.85f
private const val HEADER_ARROW_OFFSET_DP = 4
private const val HEADER_ICON_SPACING_DP = 6
private const val HEADER_ICON_SIZE_DP = 18
private const val POSTER_ASPECT_RATIO = 2f / 3f
private const val RESTING_VEIL_ALPHA = 0.06f
private const val HOVER_SCRIM_ALPHA = 0.88f
private const val CARD_TITLE_PADDING_DP = 10
private const val TV_CAPTION_TOP_PADDING_DP = 20
private const val TV_CAPTION_HEIGHT_DP = 24
private const val TV_CAPTION_ALPHA_MS = 180
private const val TV_CAPTION_BADGE_SPACING_DP = 8

@Composable
internal fun CarouselHeader(
    title: String,
    titleAction: Action?,
    isLoading: Boolean,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    if (titleAction != null && !isLoading) {
        InteractiveCarouselHeader(
            title = title,
            titleAction = titleAction,
            onAction = onAction,
            modifier = modifier
        )
    } else {
        AvalonText(
            text = title,
            style = AvalonTheme.typography.sectionTitle,
            color = if (isLoading) Color.Transparent else AvalonTheme.colors.textPrimary,
            modifier = modifier.shimmerPlaceholder(isLoading, AvalonTheme.shapes.micro)
        )
    }
}

@Composable
private fun InteractiveCarouselHeader(
    title: String,
    titleAction: Action,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    var isHeaderActive by remember { mutableStateOf(false) }
    val headerColor by animateColorAsState(
        targetValue = if (isHeaderActive) {
            AvalonTheme.colors.textPrimary
        } else {
            AvalonTheme.colors.textPrimary.copy(alpha = INACTIVE_HEADER_ALPHA)
        },
        label = "header_color"
    )
    val arrowOffset by animateDpAsState(
        targetValue = if (isHeaderActive) HEADER_ARROW_OFFSET_DP.dp else 0.dp,
        label = "arrow_offset"
    )

    Row(
        modifier = modifier
            .wrapContentSize()
            .avalonInteractive(
                role = AvalonInteractiveRole.Row,
                shape = AvalonTheme.shapes.control,
                onStateChange = { isHeaderActive = it },
                onClick = { onAction(titleAction) }
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = title,
            style = AvalonTheme.typography.sectionTitle,
            color = headerColor
        )
        Spacer(modifier = Modifier.width(HEADER_ICON_SPACING_DP.dp))
        AvalonIcon(
            imageVector = Lucide.ChevronRight,
            contentDescription = null,
            tint = AvalonTheme.colors.textSecondary,
            modifier = Modifier.size(HEADER_ICON_SIZE_DP.dp).offset(x = arrowOffset)
        )
    }
}

@Composable
internal fun MovieCard(
    item: MovieCarouselItem,
    carouselContext: ClickstreamContext,
    positionIndex: Int,
    cardWidth: Dp,
    onAction: (Action) -> Unit,
    showTitleOverlay: Boolean = true,
    onFocusActiveChange: (Boolean) -> Unit = {}
) {
    val telemetry = LocalTelemetryTracker.current
    var isHoveredOrFocused by remember { mutableStateOf(false) }
    val veilAlpha by animateFloatAsState(
        targetValue = if (isHoveredOrFocused) 0.0f else RESTING_VEIL_ALPHA,
        label = "veil_alpha"
    )
    val shapes = AvalonTheme.shapes

    Box(
        modifier = Modifier
            .width(cardWidth)
            .aspectRatio(POSTER_ASPECT_RATIO)
            .avalonInteractive(
                role = AvalonInteractiveRole.MediaPoster,
                shape = shapes.media,
                onStateChange = { active ->
                    isHoveredOrFocused = active
                    onFocusActiveChange(active)
                },
                onClick = { handleMovieCardClick(telemetry, item, carouselContext, positionIndex, onAction) }
            ),
        contentAlignment = Alignment.Center
    ) {
        ShimmerImage(
            model = item.posterUrl.takeIf { !it.isNullOrEmpty() && it != "placeholder" },
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            shape = shapes.media
        )
        MovieCardOverlays(item.title, veilAlpha, isHoveredOrFocused, showTitleOverlay)
    }
}

private fun handleMovieCardClick(
    telemetry: TelemetryTracker,
    item: MovieCarouselItem,
    carouselContext: ClickstreamContext,
    positionIndex: Int,
    onAction: (Action) -> Unit
) {
    telemetry.logClick(
        targetType = when (item.key.type) {
            EntityType.PERSON -> ClickstreamTargetType.PERSON
            EntityType.TV -> ClickstreamTargetType.MEDIA_TV
            else -> ClickstreamTargetType.MEDIA_MOVIE
        },
        targetId = item.key.id,
        context = carouselContext,
        payload = ClickstreamPayload.CarouselInteraction(positionIndex)
    )
    val action = if (item.key.type == EntityType.PERSON) {
        ActionNavigate(Screen.Person(key = item.key, personName = item.title))
    } else {
        ActionNavigate(Screen.Details(key = item.key))
    }
    onAction(action)
}

@Composable
private fun BoxScope.MovieCardOverlays(
    title: String,
    veilAlpha: Float,
    isHoveredOrFocused: Boolean,
    showTitleOverlay: Boolean
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    if (veilAlpha > 0f) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shapes.media)
                .background(colors.mediaRestingVeil.copy(alpha = veilAlpha))
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .border(AvalonTheme.elevation.borderWidth, colors.mediaHairline, shapes.media)
    )
    if (showTitleOverlay) {
        MovieCardHoverOverlay(title = title, visible = isHoveredOrFocused)
    }
}

@Composable
internal fun TvCarouselFocusedCaption(
    focusedItem: MovieCarouselItem?,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    var lastShownItem by remember { mutableStateOf<MovieCarouselItem?>(null) }
    if (focusedItem != null) {
        lastShownItem = focusedItem
    }
    val captionAlpha by animateFloatAsState(
        targetValue = if (focusedItem != null) 1f else 0f,
        animationSpec = tween(durationMillis = TV_CAPTION_ALPHA_MS),
        label = "tv_carousel_caption_alpha"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = TV_CAPTION_TOP_PADDING_DP.dp)
            .height(TV_CAPTION_HEIGHT_DP.dp)
            .alpha(captionAlpha),
        contentAlignment = Alignment.CenterStart
    ) {
        val item = lastShownItem ?: return@Box
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TV_CAPTION_BADGE_SPACING_DP.dp)
        ) {
            AvalonText(
                item.title, color = colors.textPrimary, style = AvalonTheme.typography.cardTitle,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (item.badges.isNotEmpty()) {
                val badges = item.badges.joinToString(" · ")
                AvalonText(badges, color = colors.textSecondary, style = AvalonTheme.typography.metadata, maxLines = 1)
            }
        }
    }
}

@Composable
private fun BoxScope.MovieCardHoverOverlay(title: String, visible: Boolean) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize().clip(shapes.media)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AvalonGradients.larsenVerticalScrim(colors.bgCanvas, maxAlpha = HOVER_SCRIM_ALPHA))
        )
    }
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically { it / 2 } + fadeIn(),
        exit = slideOutVertically { it / 2 } + fadeOut(),
        modifier = Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .padding(CARD_TITLE_PADDING_DP.dp)
    ) {
        AvalonText(
            text = title,
            color = colors.textPrimary,
            style = AvalonTheme.typography.cardTitle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun MovieSkeletonCard(cardWidth: Dp) {
    Box(
        modifier = Modifier
            .width(cardWidth)
            .aspectRatio(POSTER_ASPECT_RATIO)
            .shimmerPlaceholder(true, AvalonTheme.shapes.media)
    )
}
