package org.ensodai.avalonmediacard.presentation.screens.dashboardScreen.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.contract.slot.MovieCarouselItem
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.LocalSidebarInset
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder

private const val HERO_HEIGHT_DP = 480
private const val HIGHLIGHTED_SCALE = 1.04f
private const val PARALLAX_FACTOR = 0.15f
private const val V_STOP_MID = 0.40f
private const val V_STOP_NEAR_END = 0.78f
private const val V_ALPHA_NEAR_END = 0.52f
private const val V_ALPHA_END = 0.65f
private const val H_ALPHA_START = 0.60f
private const val H_STOP_MID = 0.24f
private const val H_ALPHA_MID = 0.28f
private const val H_STOP_END = 0.58f
private const val HERO_MASK_SOLID_END = 0.56f
private const val HERO_MASK_SOFT_MID = 0.84f
private const val HERO_MASK_SOFT_ALPHA = 0.40f
private const val HERO_INFO_START_PADDING_DP = 32
private const val HERO_INFO_END_PADDING_DP = 120
private const val HERO_INFO_BOTTOM_PADDING_DP = 40
private const val INFO_WIDTH_FRACTION = 0.70f
private const val SKELETON_INFO_WIDTH_FRACTION = 0.75f
private const val SKELETON_MID_STOP = 0.5f
private const val SKELETON_MID_ALPHA = 0.4f
private const val SKELETON_NEAR_END_STOP = 0.85f
private const val SKELETON_NEAR_END_ALPHA = 0.85f

@Composable
internal fun HeroPagerSlide(
    title: String,
    subtitle: String?,
    item: MovieCarouselItem,
    scrollOffsetProvider: () -> Float
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()
    val imageScale by animateFloatAsState(
        targetValue = if (isHovered || isFocused) HIGHLIGHTED_SCALE else 1.0f,
        label = "Hero Image Scale"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize().heroBackdropAlphaMask()) {
            ShimmerImage(
                model = item.backdropUrl ?: item.posterUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = imageScale
                        scaleY = imageScale
                        translationY = scrollOffsetProvider() * PARALLAX_FACTOR
                    }
            )
            HeroSlideGradients()
        }
        HeroSlideInfo(
            sectionTitle = title,
            item = item,
            subtitle = subtitle,
            modifier = Modifier.align(Alignment.BottomStart)
        )
    }
}

private fun Modifier.heroBackdropAlphaMask(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.Black,
                    HERO_MASK_SOLID_END to Color.Black,
                    HERO_MASK_SOFT_MID to Color.Black.copy(alpha = HERO_MASK_SOFT_ALPHA),
                    1.0f to Color.Transparent
                )
            ),
            blendMode = BlendMode.DstIn
        )
    }

@Composable
private fun HeroSlideGradients() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color.Transparent,
                        V_STOP_MID to Color.Transparent,
                        V_STOP_NEAR_END to Color.Black.copy(alpha = V_ALPHA_NEAR_END),
                        1.0f to Color.Black.copy(alpha = V_ALPHA_END)
                    )
                )
            )
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.0f to Color.Black.copy(alpha = H_ALPHA_START),
                        H_STOP_MID to Color.Black.copy(alpha = H_ALPHA_MID),
                        H_STOP_END to Color.Transparent
                    )
                )
            )
    )
}

@Composable
private fun HeroSlideInfo(
    sectionTitle: String,
    item: MovieCarouselItem,
    subtitle: String?,
    modifier: Modifier = Modifier
) {
    val sidebarInset = LocalSidebarInset.current
    Column(
        modifier = modifier
            .padding(
                start = sidebarInset + HERO_INFO_START_PADDING_DP.dp,
                end = HERO_INFO_END_PADDING_DP.dp,
                bottom = HERO_INFO_BOTTOM_PADDING_DP.dp
            )
            .fillMaxWidth(INFO_WIDTH_FRACTION)
    ) {
        AvalonText(
            text = sectionTitle,
            color = AvalonTheme.colors.textSecondary,
            style = AvalonTheme.typography.uiLabel
        )
        Spacer(modifier = Modifier.height(6.dp))
        AvalonText(
            text = item.title,
            color = AvalonTheme.colors.textPrimary,
            style = AvalonTheme.typography.displayHero
        )
        subtitle?.let {
            Spacer(modifier = Modifier.height(6.dp))
            AvalonText(
                text = it,
                color = AvalonTheme.colors.textSecondary,
                style = AvalonTheme.typography.bodySynopsis,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun HeroBannerSkeleton(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(HERO_HEIGHT_DP.dp)
            .clipToBounds()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .shimmerPlaceholder(isLoading = true, shape = RectangleShape)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            SKELETON_MID_STOP to Color.Black.copy(alpha = SKELETON_MID_ALPHA),
                            SKELETON_NEAR_END_STOP to Color.Black.copy(alpha = SKELETON_NEAR_END_ALPHA),
                            1.0f to Color.Black
                        )
                    )
                )
        )
        HeroSkeletonInfoBlock()
    }
}

@Composable
private fun BoxScope.HeroSkeletonInfoBlock() {
    Column(
        modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(start = 32.dp, end = 120.dp, bottom = 40.dp)
            .fillMaxWidth(SKELETON_INFO_WIDTH_FRACTION)
    ) {
        Box(
            modifier = Modifier
                .width(140.dp)
                .height(14.dp)
                .shimmerPlaceholder(isLoading = true, shape = AvalonTheme.shapes.micro)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .width(360.dp)
                .height(36.dp)
                .shimmerPlaceholder(isLoading = true, shape = AvalonTheme.shapes.micro)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .width(480.dp)
                .height(16.dp)
                .shimmerPlaceholder(isLoading = true, shape = AvalonTheme.shapes.micro)
        )
    }
}
