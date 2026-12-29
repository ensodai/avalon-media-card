package org.ensodai.avalonmediacard.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import org.ensodai.avalonmediacard.data.TokenStorage
import org.ensodai.avalonmediacard.designsystem.motion.AvalonMotion
import org.koin.compose.koinInject

private const val BACKDROP_REVEAL_MS = 280

/**
 * Full-bleed backdrop that stays on the bare canvas while decoding and then fades in cleanly
 * (alpha 0 → 1, no zoom/shimmer) so high-detail frames stay crisp on Web WasmGC and Android TV.
 */
@Composable
fun CinematicBackdropImage(
    model: String?,
    contentDescription: String?,
    alignment: Alignment,
    modifier: Modifier = Modifier
) {
    val tokenStorage = koinInject<TokenStorage>()
    val serverUrl by tokenStorage.serverUrl.collectAsState()
    val resolvedModel = remember(model, serverUrl) { resolveImageModel(model, serverUrl) }
    val reveal = remember(resolvedModel) { Animatable(0f) }
    var isLoaded by remember(resolvedModel) { mutableStateOf(false) }

    LaunchedEffect(reveal, isLoaded) {
        if (isLoaded) {
            reveal.animateTo(1f, tween(durationMillis = BACKDROP_REVEAL_MS, easing = AvalonMotion.EaseOut))
        }
    }

    AsyncImage(
        model = resolvedModel,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        alignment = alignment,
        onSuccess = { isLoaded = true },
        modifier = modifier.graphicsLayer { alpha = reveal.value }
    )
}
