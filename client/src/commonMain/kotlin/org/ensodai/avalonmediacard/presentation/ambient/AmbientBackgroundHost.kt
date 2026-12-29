package org.ensodai.avalonmediacard.presentation.ambient

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Scale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.ensodai.avalonmediacard.core.player.StreamUrlResolver
import org.ensodai.avalonmediacard.data.TokenStorage
import org.ensodai.avalonmediacard.data.platformServerUrl
import org.ensodai.avalonmediacard.designsystem.motion.AvalonMotion
import org.ensodai.avalonmediacard.designsystem.theme.AvalonGradients
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.designsystem.theme.LocalAvalonAmbientTint
import org.ensodai.avalonmediacard.designsystem.theme.LocalAvalonColors
import org.ensodai.avalonmediacard.designsystem.theme.withAmbientTint
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.koin.compose.koinInject
import kotlin.math.max

private const val SAMPLE_SIZE_PX = 24
private const val FOCUS_DEBOUNCE_MS = 180L
private const val AMBIENT_TRANSITION_MS = 580
private const val MAX_CACHE_SIZE = 128
private const val PRIMARY_GLOW_MAX_ALPHA = 0.30f
private const val SECONDARY_GLOW_MAX_ALPHA = 0.16f
private const val PRIMARY_CENTER_X = 0.22f
private const val PRIMARY_CENTER_Y = 0.16f
private const val PRIMARY_RADIUS_FACTOR = 0.95f
private const val SECONDARY_CENTER_X = 0.84f
private const val SECONDARY_CENTER_Y = 0.52f
private const val SECONDARY_RADIUS_FACTOR = 0.78f

@Composable
fun AmbientBackgroundHost(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val controller = remember { AmbientController() }
    val paletteCache = remember { LinkedHashMap<String, AmbientPalette>() }
    val tokenStorage = koinInject<TokenStorage>()
    val serverUrl by tokenStorage.serverUrl.collectAsState()
    val isTv = LocalDeviceTarget.current.isTv

    val effectiveSource = controller.effectiveSource(isTv)
    val isFocusDriven = controller.isUsingFocusOverride(isTv)
    var activePalette by remember { mutableStateOf<AmbientPalette?>(null) }

    AmbientPaletteLoaderEffect(
        source = effectiveSource,
        isFocusDriven = isFocusDriven,
        serverUrl = serverUrl,
        paletteCache = paletteCache,
        onPaletteResolved = { activePalette = it }
    )

    val (animatedPrimary, animatedSecondary) = rememberAnimatedAmbientColors(activePalette)
    val baseColors = AvalonTheme.colors
    val tintedColors = remember(baseColors, animatedPrimary) {
        baseColors.withAmbientTint(animatedPrimary)
    }

    CompositionLocalProvider(
        LocalAmbientController provides controller,
        LocalAvalonAmbientTint provides animatedPrimary,
        LocalAvalonColors provides tintedColors
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(baseColors.bgCanvas)
                .drawAmbientGlow(primary = animatedPrimary, secondary = animatedSecondary),
            content = content
        )
    }
}

@Composable
private fun rememberAnimatedAmbientColors(palette: AmbientPalette?): Pair<Color, Color> {
    val primary by animateColorAsState(
        targetValue = palette?.primary ?: Color.Transparent,
        animationSpec = tween(durationMillis = AMBIENT_TRANSITION_MS, easing = AvalonMotion.EaseOut),
        label = "AmbientPrimaryColor"
    )
    val secondary by animateColorAsState(
        targetValue = palette?.secondary ?: Color.Transparent,
        animationSpec = tween(durationMillis = AMBIENT_TRANSITION_MS, easing = AvalonMotion.EaseOut),
        label = "AmbientSecondaryColor"
    )
    return primary to secondary
}

@Composable
private fun AmbientPaletteLoaderEffect(
    source: AmbientSource,
    isFocusDriven: Boolean,
    serverUrl: String?,
    paletteCache: LinkedHashMap<String, AmbientPalette>,
    onPaletteResolved: (AmbientPalette?) -> Unit,
    dispatcher: CoroutineDispatcher = Dispatchers.Default
) {
    val platformContext = LocalPlatformContext.current
    LaunchedEffect(source, serverUrl) {
        val rawUrl = (source as? AmbientSource.ImageUrl)?.url
        if (rawUrl == null) {
            onPaletteResolved(null)
            return@LaunchedEffect
        }
        val palette = resolveOrExtractPalette(
            rawUrl = rawUrl,
            isFocusDriven = isFocusDriven,
            serverUrl = serverUrl,
            platformContext = platformContext,
            paletteCache = paletteCache,
            dispatcher = dispatcher
        )
        if (palette != null) {
            onPaletteResolved(palette)
        }
    }
}

private suspend fun resolveOrExtractPalette(
    rawUrl: String,
    isFocusDriven: Boolean,
    serverUrl: String?,
    platformContext: PlatformContext,
    paletteCache: LinkedHashMap<String, AmbientPalette>,
    dispatcher: CoroutineDispatcher
): AmbientPalette? {
    if (isFocusDriven) {
        delay(FOCUS_DEBOUNCE_MS)
    }
    val resolvedUrl = resolveAmbientUrl(rawUrl, serverUrl)
    val cached = paletteCache[resolvedUrl]
    if (cached != null) return cached

    val extracted = extractPaletteFromUrl(platformContext, resolvedUrl, dispatcher)
    if (extracted != null) {
        cachePalette(paletteCache, resolvedUrl, extracted)
    }
    return extracted
}

private fun resolveAmbientUrl(url: String, serverUrl: String?): String =
    if (url.startsWith("/")) {
        val base = serverUrl?.takeIf { it.isNotBlank() } ?: platformServerUrl
        StreamUrlResolver.resolveAbsoluteUrl(url, base)
    } else {
        url
    }

private suspend fun extractPaletteFromUrl(
    context: PlatformContext,
    url: String,
    dispatcher: CoroutineDispatcher
): AmbientPalette? = withContext(dispatcher) {
    val request = ImageRequest.Builder(context)
        .data(url)
        .size(SAMPLE_SIZE_PX, SAMPLE_SIZE_PX)
        .scale(Scale.FILL)
        .configureAmbientDecode()
        .build()
    val result = SingletonImageLoader.get(context).execute(request) as? SuccessResult
    val pixels = result?.image?.let(::extractAmbientPixels) ?: return@withContext null
    AmbientColorAnalyzer.analyze(pixels)
}

private fun cachePalette(
    cache: LinkedHashMap<String, AmbientPalette>,
    key: String,
    palette: AmbientPalette
) {
    if (cache.size >= MAX_CACHE_SIZE) {
        val oldestKey = cache.keys.firstOrNull()
        if (oldestKey != null) {
            cache.remove(oldestKey)
        }
    }
    cache[key] = palette
}

private fun Modifier.drawAmbientGlow(primary: Color, secondary: Color): Modifier = drawBehind {
    val maxDim = max(size.width, size.height)
    if (maxDim <= 0f) return@drawBehind

    if (primary.alpha > 0f) {
        val primaryStops = AvalonGradients.larsenStops(
            color = primary,
            maxAlpha = primary.alpha * PRIMARY_GLOW_MAX_ALPHA,
            isReversed = true
        )
        drawRect(
            brush = Brush.radialGradient(
                colorStops = primaryStops,
                center = Offset(size.width * PRIMARY_CENTER_X, size.height * PRIMARY_CENTER_Y),
                radius = maxDim * PRIMARY_RADIUS_FACTOR
            )
        )
    }

    if (secondary.alpha > 0f) {
        val secondaryStops = AvalonGradients.larsenStops(
            color = secondary,
            maxAlpha = secondary.alpha * SECONDARY_GLOW_MAX_ALPHA,
            isReversed = true
        )
        drawRect(
            brush = Brush.radialGradient(
                colorStops = secondaryStops,
                center = Offset(size.width * SECONDARY_CENTER_X, size.height * SECONDARY_CENTER_Y),
                radius = maxDim * SECONDARY_RADIUS_FACTOR
            )
        )
    }
}
