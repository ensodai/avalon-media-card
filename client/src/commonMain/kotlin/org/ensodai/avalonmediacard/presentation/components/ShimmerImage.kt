package org.ensodai.avalonmediacard.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.graphicsLayer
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
import org.ensodai.avalonmediacard.designsystem.motion.AvalonMotion
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.koin.compose.koinInject

private const val IMAGE_DISSOLVE_MS = 180
private const val ERROR_ICON_SIZE_DP = 32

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
                .shimmerPlaceholder(isLoading = true, shape = shape)
        )
        return
    }

    val resolvedModel = remember(model, serverUrlState) {
        resolveImageModel(model, serverUrlState)
    }
    if (resolvedModel == null) {
        ShimmerImageErrorBox(modifier, shape, errorIcon, actualErrorTint, actualErrorBg)
        return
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

internal fun resolveImageModel(model: Any?, serverUrlState: String?): Any? =
    if (model is String && model.startsWith("/")) {
        val base = serverUrlState?.takeIf { it.isNotBlank() } ?: platformServerUrl
        StreamUrlResolver.resolveAbsoluteUrl(model, base)
    } else {
        model
    }

@Composable
private fun ShimmerAsyncImageBody(
    resolvedModel: Any,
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
        ShimmerAsyncImageOverlay(
            resolvedModel = resolvedModel,
            state = state,
            shape = shape,
            errorIcon = errorIcon,
            errorIconTint = errorIconTint,
            errorBackground = errorBackground,
            colorFilter = colorFilter
        )
    }
}

@Composable
private fun SubcomposeAsyncImageScope.ShimmerAsyncImageOverlay(
    resolvedModel: Any,
    state: AsyncImagePainter.State,
    shape: Shape,
    errorIcon: ImageVector,
    errorIconTint: Color,
    errorBackground: Color,
    colorFilter: ColorFilter?
) {
    if (state is AsyncImagePainter.State.Error) {
        ShimmerImageErrorBox(Modifier.fillMaxSize(), shape, errorIcon, errorIconTint, errorBackground)
        return
    }
    val isSuccess = state is AsyncImagePainter.State.Success
    val imageAlpha = remember(resolvedModel) { Animatable(if (isSuccess) 1f else 0f) }

    LaunchedEffect(isSuccess, imageAlpha) {
        if (isSuccess && imageAlpha.value < 1f) {
            imageAlpha.animateTo(1f, tween(durationMillis = IMAGE_DISSOLVE_MS, easing = AvalonMotion.EaseOut))
        }
    }

    if (!isSuccess || imageAlpha.value < 1f) {
        Box(modifier = Modifier.fillMaxSize().shimmerPlaceholder(isLoading = true, shape = shape))
    }
    if (isSuccess) {
        SubcomposeAsyncImageContent(
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = imageAlpha.value },
            colorFilter = colorFilter
        )
    }
}

@Composable
private fun ShimmerImageErrorBox(
    modifier: Modifier,
    shape: Shape,
    errorIcon: ImageVector,
    errorIconTint: Color,
    errorBackground: Color
) {
    Box(
        modifier = modifier.clip(shape).background(errorBackground),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = errorIcon,
            contentDescription = null,
            tint = errorIconTint,
            modifier = Modifier.size(ERROR_ICON_SIZE_DP.dp)
        )
    }
}
