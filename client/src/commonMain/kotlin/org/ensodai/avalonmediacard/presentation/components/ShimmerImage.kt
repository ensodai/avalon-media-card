package org.ensodai.avalonmediacard.presentation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImagePainter
import coil3.compose.SubcomposeAsyncImage
import coil3.compose.SubcomposeAsyncImageContent
import coil3.compose.SubcomposeAsyncImageScope
import com.composables.icons.lucide.Film
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.core.player.StreamUrlResolver
import org.ensodai.avalonmediacard.data.TokenStorage
import org.ensodai.avalonmediacard.data.platformServerUrl
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.koin.compose.koinInject

private const val IMAGE_TRANSITION_MS = 400
private const val ERROR_ICON_SIZE_DP = 32

@Suppress("LongParameterList")
@Composable
fun ShimmerImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    alignment: Alignment = Alignment.Center,
    shape: Shape = RectangleShape,
    isLoading: Boolean = false,
    errorIcon: ImageVector = Lucide.Film,
    errorIconTint: Color? = null,
    errorBackground: Color? = null,
    colorFilter: ColorFilter? = null
) {
    val tokenStorage = koinInject<TokenStorage>()
    val serverUrlState by tokenStorage.serverUrl.collectAsState()
    val actualErrorTint = errorIconTint ?: AvalonTheme.colors.textMuted
    val actualErrorBg = errorBackground ?: AvalonTheme.colors.bgElevated

    if (isLoading) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .clip(shape)
                .shimmerPlaceholder(isLoading = true, shape = shape)
        )
        return
    }

    val resolvedModel = remember(model, serverUrlState) {
        resolveImageModel(model, serverUrlState)
    }
    ShimmerAsyncImageBody(
        resolvedModel = resolvedModel,
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = contentScale,
        alignment = alignment,
        shape = shape,
        errorIcon = errorIcon,
        errorIconTint = actualErrorTint,
        errorBackground = actualErrorBg,
        colorFilter = colorFilter
    )
}

private fun resolveImageModel(model: Any?, serverUrlState: String?): Any? =
    if (model is String && model.startsWith("/")) {
        val base = serverUrlState?.takeIf { it.isNotBlank() } ?: platformServerUrl
        StreamUrlResolver.resolveAbsoluteUrl(model, base)
    } else {
        model
    }

@Suppress("LongParameterList")
@Composable
private fun ShimmerAsyncImageBody(
    resolvedModel: Any?,
    contentDescription: String?,
    modifier: Modifier,
    contentScale: ContentScale,
    alignment: Alignment,
    shape: Shape,
    errorIcon: ImageVector,
    errorIconTint: Color,
    errorBackground: Color,
    colorFilter: ColorFilter? = null
) {
    SubcomposeAsyncImage(
        model = resolvedModel,
        contentDescription = contentDescription,
        modifier = modifier.clip(shape),
        contentScale = contentScale,
        alignment = alignment
    ) {
        val state by painter.state.collectAsState()
        AnimatedContent(
            targetState = state,
            transitionSpec = {
                fadeIn(tween(IMAGE_TRANSITION_MS)).togetherWith(fadeOut(tween(IMAGE_TRANSITION_MS)))
            },
            label = "ImageLoadTransition"
        ) { targetState ->
            ShimmerAsyncImageStateContent(targetState, shape, errorIcon, errorIconTint, errorBackground, colorFilter)
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun SubcomposeAsyncImageScope.ShimmerAsyncImageStateContent(
    targetState: AsyncImagePainter.State,
    shape: Shape,
    errorIcon: ImageVector,
    errorIconTint: Color,
    errorBackground: Color,
    colorFilter: ColorFilter? = null
) {
    when (targetState) {
        is AsyncImagePainter.State.Loading -> Box(
            modifier = Modifier.fillMaxSize().shimmerPlaceholder(isLoading = true, shape = shape)
        )
        is AsyncImagePainter.State.Error -> Box(
            modifier = Modifier.fillMaxSize().background(errorBackground),
            contentAlignment = Alignment.Center
        ) {
            AvalonIcon(
                imageVector = errorIcon,
                contentDescription = null,
                tint = errorIconTint,
                modifier = Modifier.size(ERROR_ICON_SIZE_DP.dp)
            )
        }
        is AsyncImagePainter.State.Success,
        AsyncImagePainter.State.Empty -> SubcomposeAsyncImageContent(colorFilter = colorFilter)
    }
}
