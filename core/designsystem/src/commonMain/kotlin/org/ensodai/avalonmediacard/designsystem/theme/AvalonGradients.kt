package org.ensodai.avalonmediacard.designsystem.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

private const val POS_10 = 0.100f
private const val ALPHA_10 = 0.015f
private const val POS_20 = 0.200f
private const val ALPHA_20 = 0.040f
private const val POS_30 = 0.300f
private const val ALPHA_30 = 0.085f
private const val POS_40 = 0.400f
private const val ALPHA_40 = 0.155f
private const val POS_50 = 0.500f
private const val ALPHA_50 = 0.250f
private const val POS_60 = 0.600f
private const val ALPHA_60 = 0.370f
private const val POS_70 = 0.700f
private const val ALPHA_70 = 0.515f
private const val POS_80 = 0.800f
private const val ALPHA_80 = 0.675f
private const val POS_87 = 0.875f
private const val ALPHA_87 = 0.805f
private const val POS_93 = 0.935f
private const val ALPHA_93 = 0.910f
private const val POS_97 = 0.975f
private const val ALPHA_97 = 0.970f

/**
 * Obsidian Cinema - Easing Scrims (Law 6).
 * Multi-stop Larsen curves to avoid Mach bands and create smooth cinematic scrims
 * melting backdrops into bgCanvas without visible seams.
 */
object AvalonGradients {

    // 13-point canonical Larsen curve easing stops: [position, alphaFactor]
    private val LARSEN_STOPS = floatArrayOf(
        0.000f, 0.000f,
        POS_10, ALPHA_10,
        POS_20, ALPHA_20,
        POS_30, ALPHA_30,
        POS_40, ALPHA_40,
        POS_50, ALPHA_50,
        POS_60, ALPHA_60,
        POS_70, ALPHA_70,
        POS_80, ALPHA_80,
        POS_87, ALPHA_87,
        POS_93, ALPHA_93,
        POS_97, ALPHA_97,
        1.000f, 1.000f
    )

    fun larsenStops(
        color: Color,
        maxAlpha: Float = 1.0f,
        isReversed: Boolean = false
    ): Array<Pair<Float, Color>> {
        val count = LARSEN_STOPS.size / 2
        return Array(count) { i ->
            val stopIndex = if (isReversed) (count - 1 - i) else i
            val progress = LARSEN_STOPS[i * 2]
            val alphaFactor = LARSEN_STOPS[stopIndex * 2 + 1]
            val alpha = (alphaFactor * maxAlpha).coerceIn(0f, 1f)
            progress to color.copy(alpha = alpha)
        }
    }

    /**
     * Vertical scrim dissolving image into background color from top (transparent) to bottom (scrim).
     */
    fun larsenVerticalScrim(
        color: Color,
        maxAlpha: Float = 1.0f,
        startY: Float = 0.0f,
        endY: Float = Float.POSITIVE_INFINITY
    ): Brush {
        val stops = larsenStops(color = color, maxAlpha = maxAlpha, isReversed = false)
        return Brush.verticalGradient(
            colorStops = stops,
            startY = startY,
            endY = endY
        )
    }

    /**
     * Horizontal scrim dissolving edge.
     */
    fun larsenHorizontalScrim(
        color: Color,
        maxAlpha: Float = 1.0f,
        isReversed: Boolean = false,
        startX: Float = 0.0f,
        endX: Float = Float.POSITIVE_INFINITY
    ): Brush {
        val stops = larsenStops(color = color, maxAlpha = maxAlpha, isReversed = isReversed)
        return Brush.horizontalGradient(
            colorStops = stops,
            startX = startX,
            endX = endX
        )
    }
}
