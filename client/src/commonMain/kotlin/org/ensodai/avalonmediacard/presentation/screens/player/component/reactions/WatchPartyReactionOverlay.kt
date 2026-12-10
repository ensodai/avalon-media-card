package org.ensodai.avalonmediacard.presentation.screens.player.component.reactions

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.presentation.screens.player.model.WatchPartyReaction
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private const val MAX_ACTIVE_PARTICLES = 50
private const val PARTICLE_DURATION_MS = 2300
private const val POP_IN_END = 0.15f
private const val SETTLE_END = 0.25f
private const val SETTLE_SPAN = 0.10f
private const val FADE_OUT_START = 0.70f
private const val FADE_OUT_SPAN = 0.30f
private const val POP_START_SCALE = 0.3f
private const val POP_PEAK_MULTIPLIER = 1.15f
private const val POP_OVERSHOOT_DELTA = 0.15f

private class ReactionParticle(
    val id: Long,
    val emoji: String,
    val startXOffset: Dp,
    val maxRiseHeight: Dp,
    val swayAmplitude: Dp,
    val swayCycles: Float,
    val rotationDeg: Float,
    val targetScale: Float
)

/**
 * Оверлей всплывающих реакций эмодзи (фонтан в левом нижнем углу экрана).
 *
 * Полностью прозрачен для пользовательских жестов и кликов (не перехватывает ввод).
 * Анимирует каждую частицу аппаратно через [graphicsLayer] с плавной синусоидальной
 * траекторией, пружинящим рождением и плавным затуханием вверху экрана.
 */
@Composable
fun WatchPartyReactionOverlay(
    lastReaction: WatchPartyReaction?,
    modifier: Modifier = Modifier
) {
    val activeParticles = remember { mutableStateListOf<ReactionParticle>() }

    LaunchedEffect(lastReaction?.id) {
        if (lastReaction != null) {
            val random = Random(lastReaction.id)
            val particle = ReactionParticle(
                id = lastReaction.id,
                emoji = lastReaction.emoji,
                startXOffset = (28 + random.nextInt(48)).dp,
                maxRiseHeight = (280 + random.nextInt(120)).dp,
                swayAmplitude = (12 + random.nextInt(16)).dp * (if (random.nextBoolean()) 1f else -1f),
                swayCycles = 1.0f + random.nextFloat() * 1.0f,
                rotationDeg = (random.nextFloat() - 0.5f) * 24f,
                targetScale = 1.0f + random.nextFloat() * 0.35f
            )
            if (activeParticles.size > MAX_ACTIVE_PARTICLES) {
                activeParticles.removeAt(0)
            }
            activeParticles.add(particle)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomStart
    ) {
        activeParticles.forEach { particle ->
            key(particle.id) {
                ReactionParticleItem(
                    particle = particle,
                    onFinished = { activeParticles.removeAll { it.id == particle.id } }
                )
            }
        }
    }
}

@Composable
private fun ReactionParticleItem(
    particle: ReactionParticle,
    onFinished: () -> Unit
) {
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = PARTICLE_DURATION_MS, easing = LinearEasing)
        )
        onFinished()
    }

    val currentProgress = progress.value
    val scale = calculateParticleScale(currentProgress, particle.targetScale)
    val alpha = calculateParticleAlpha(currentProgress)
    val swayPx = sin(currentProgress * 2f * PI.toFloat() * particle.swayCycles)

    Box(
        modifier = Modifier.graphicsLayer {
            val riseDistancePx = particle.maxRiseHeight.toPx()
            val startXPx = particle.startXOffset.toPx()
            val amplitudePx = particle.swayAmplitude.toPx()

            translationY = -currentProgress * riseDistancePx - 100.dp.toPx()
            translationX = startXPx + swayPx * amplitudePx
            scaleX = scale
            scaleY = scale
            this.alpha = alpha
            rotationZ = particle.rotationDeg * currentProgress
        }
    ) {
        AvalonText(text = particle.emoji, fontSize = 32.sp)
    }
}

private fun calculateParticleScale(progress: Float, targetScale: Float): Float = when {
    progress < POP_IN_END -> {
        val pop = progress / POP_IN_END
        POP_START_SCALE + (targetScale * POP_PEAK_MULTIPLIER - POP_START_SCALE) * pop
    }
    progress < SETTLE_END -> {
        val settle = (progress - POP_IN_END) / SETTLE_SPAN
        targetScale * POP_PEAK_MULTIPLIER - (targetScale * POP_OVERSHOOT_DELTA) * settle
    }
    else -> targetScale
}

private fun calculateParticleAlpha(progress: Float): Float = if (progress < FADE_OUT_START) {
    1.0f
} else {
    (1.0f - (progress - FADE_OUT_START) / FADE_OUT_SPAN).coerceIn(0f, 1f)
}
