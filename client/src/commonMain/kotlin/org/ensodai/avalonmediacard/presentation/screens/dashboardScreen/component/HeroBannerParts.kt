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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_btn_watch_online
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionNavigate
import org.ensodai.avalonmediacard.contract.slot.MovieCarouselItem
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder
import org.jetbrains.compose.resources.stringResource

private const val HERO_HEIGHT_DP = 480
private const val HIGHLIGHTED_SCALE = 1.04f
private const val PARALLAX_FACTOR = 0.15f
private const val V_STOP_MID = 0.45f
private const val V_STOP_NEAR_END = 0.82f
private const val V_ALPHA_NEAR_END = 0.85f
private const val H_ALPHA_START = 0.70f
private const val H_STOP_MID = 0.45f
private const val H_ALPHA_MID = 0.30f
private const val H_STOP_END = 0.75f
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
    scrollOffsetProvider: () -> Float,
    onAction: (Action) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()
    val imageScale by animateFloatAsState(
        targetValue = if (isHovered || isFocused) HIGHLIGHTED_SCALE else 1.0f,
        label = "Hero Image Scale"
    )

    Box(modifier = Modifier.fillMaxSize()) {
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
        HeroSlideInfo(
            sectionTitle = title,
            item = item,
            subtitle = subtitle,
            onAction = onAction,
            modifier = Modifier.align(Alignment.BottomStart)
        )
    }
}

@Composable
private fun HeroSlideGradients() {
    val bgCanvas = AvalonTheme.colors.bgCanvas
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color.Transparent,
                        V_STOP_MID to Color.Transparent,
                        V_STOP_NEAR_END to bgCanvas.copy(alpha = V_ALPHA_NEAR_END),
                        1.0f to bgCanvas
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
                        0.0f to bgCanvas.copy(alpha = H_ALPHA_START),
                        H_STOP_MID to bgCanvas.copy(alpha = H_ALPHA_MID),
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
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .padding(start = 32.dp, end = 120.dp, bottom = 32.dp)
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
        Spacer(modifier = Modifier.height(16.dp))
        HeroWatchButton(onClick = { onAction(ActionNavigate(Screen.Details(item.key))) })
    }
}

@Composable
private fun HeroWatchButton(onClick: () -> Unit) {
    AvalonButton(
        text = stringResource(Res.string.details_btn_watch_online),
        variant = AvalonButtonVariant.Primary,
        size = AvalonButtonSize.Standard,
        leadingIcon = {
            AvalonIcon(
                imageVector = Lucide.Play,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = AvalonTheme.colors.bgCanvas
            )
        },
        onClick = onClick
    )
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
                .shimmerPlaceholder(isLoading = true, shape = RoundedCornerShape(0.dp))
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
                .shimmerPlaceholder(isLoading = true, shape = RoundedCornerShape(4.dp))
        )
        Spacer(modifier = Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .width(360.dp)
                .height(36.dp)
                .shimmerPlaceholder(isLoading = true, shape = RoundedCornerShape(6.dp))
        )
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .width(480.dp)
                .height(16.dp)
                .shimmerPlaceholder(isLoading = true, shape = RoundedCornerShape(4.dp))
        )
    }
}
