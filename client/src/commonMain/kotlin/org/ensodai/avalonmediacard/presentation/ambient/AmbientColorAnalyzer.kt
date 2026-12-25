package org.ensodai.avalonmediacard.presentation.ambient

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private const val HUE_BIN_COUNT = 24
private const val DEGREES_IN_CIRCLE = 360f
private const val DEGREES_PER_BIN = DEGREES_IN_CIRCLE / HUE_BIN_COUNT
private const val MIN_ALPHA = 128
private const val MIN_LUMA_CHANNEL = 24
private const val MAX_WASHED_CHANNEL = 238
private const val MIN_CHROMA_SATURATION = 0.08f
private const val COLOR_CHANNEL_MAX = 255f
private const val ALPHA_SHIFT = 24
private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8
private const val BYTE_MASK = 0xFF
private const val LIGHTNESS_CENTER = 0.5f
private const val LIGHTNESS_PENALTY = 1.6f
private const val MIN_LIGHTNESS_WEIGHT = 0.1f
private const val MIN_SECONDARY_BIN_DISTANCE = 3
private const val SECONDARY_WEIGHT_RATIO = 0.25f
private const val SECONDARY_HUE_SHIFT_DEG = 28f
private const val MIN_AMBIENT_SATURATION = 0.28f
private const val MAX_AMBIENT_SATURATION = 0.58f
private const val MIN_AMBIENT_LIGHTNESS = 0.24f
private const val MAX_AMBIENT_LIGHTNESS = 0.36f
private const val SECONDARY_LIGHTNESS_OFFSET = -0.04f
private const val HUE_SECTOR_DEG = 60f
private const val HUE_GREEN_OFFSET = 2f
private const val HUE_BLUE_OFFSET = 4f
private const val HUE_WRAP_OFFSET = 6f
private const val NEUTRAL_PRIMARY_HUE = 220f
private const val NEUTRAL_SECONDARY_HUE = 245f
private const val NEUTRAL_SATURATION = 0.14f
private const val NEUTRAL_LIGHTNESS = 0.24f

data class AmbientPalette(
    val primary: Color,
    val secondary: Color
)

private class HueBinAccumulator {
    val weights = FloatArray(HUE_BIN_COUNT)
    val weightedHueX = FloatArray(HUE_BIN_COUNT)
    val weightedSat = FloatArray(HUE_BIN_COUNT)
    val weightedLight = FloatArray(HUE_BIN_COUNT)
}

object AmbientColorAnalyzer {

    fun analyze(pixels: IntArray): AmbientPalette? {
        if (pixels.isEmpty()) return null
        val bins = HueBinAccumulator()
        var totalWeight = 0f

        for (argb in pixels) {
            totalWeight += accumulatePixel(argb, bins)
        }

        val primaryBin = if (totalWeight > 0f) findBestBin(bins.weights, excludedBin = -1) else -1
        return if (primaryBin < 0) {
            neutralFallbackPalette()
        } else {
            val primaryHsl = extractBinHsl(bins, primaryBin)
            val secondaryHsl = resolveSecondaryHsl(bins, primaryBin, primaryHsl)
            AmbientPalette(
                primary = hslToColor(primaryHsl[0], primaryHsl[1], primaryHsl[2]),
                secondary = hslToColor(secondaryHsl[0], secondaryHsl[1], secondaryHsl[2])
            )
        }
    }

    private fun accumulatePixel(argb: Int, bins: HueBinAccumulator): Float {
        val alpha = (argb ushr ALPHA_SHIFT) and BYTE_MASK
        val r = (argb ushr RED_SHIFT) and BYTE_MASK
        val g = (argb ushr GREEN_SHIFT) and BYTE_MASK
        val b = argb and BYTE_MASK

        if (!isUsablePixel(alpha, r, g, b)) return 0f

        val hsl = rgbToHsl(r / COLOR_CHANNEL_MAX, g / COLOR_CHANNEL_MAX, b / COLOR_CHANNEL_MAX)
        if (hsl[1] < MIN_CHROMA_SATURATION) return 0f

        val lightFactor = (1f - abs(hsl[2] - LIGHTNESS_CENTER) * LIGHTNESS_PENALTY)
            .coerceAtLeast(MIN_LIGHTNESS_WEIGHT)
        val weight = hsl[1] * lightFactor
        val bin = ((hsl[0] / DEGREES_PER_BIN).toInt() % HUE_BIN_COUNT + HUE_BIN_COUNT) % HUE_BIN_COUNT

        bins.weights[bin] += weight
        bins.weightedHueX[bin] += hsl[0] * weight
        bins.weightedSat[bin] += hsl[1] * weight
        bins.weightedLight[bin] += hsl[2] * weight
        return weight
    }

    private fun isUsablePixel(alpha: Int, r: Int, g: Int, b: Int): Boolean {
        if (alpha < MIN_ALPHA) return false
        val maxCh = max(r, max(g, b))
        val minCh = min(r, min(g, b))
        return maxCh >= MIN_LUMA_CHANNEL && minCh <= MAX_WASHED_CHANNEL
    }

    private fun findBestBin(weights: FloatArray, excludedBin: Int): Int {
        var bestIdx = -1
        var bestWeight = 0f
        for (i in weights.indices) {
            if (excludedBin >= 0 && circularBinDistance(i, excludedBin) < MIN_SECONDARY_BIN_DISTANCE) {
                continue
            }
            if (weights[i] > bestWeight) {
                bestWeight = weights[i]
                bestIdx = i
            }
        }
        return bestIdx
    }

    private fun circularBinDistance(a: Int, b: Int): Int {
        val diff = abs(a - b)
        return min(diff, HUE_BIN_COUNT - diff)
    }

    private fun extractBinHsl(bins: HueBinAccumulator, bin: Int): FloatArray {
        val w = bins.weights[bin]
        val hue = (bins.weightedHueX[bin] / w).coerceIn(0f, DEGREES_IN_CIRCLE)
        val sat = (bins.weightedSat[bin] / w).coerceIn(MIN_AMBIENT_SATURATION, MAX_AMBIENT_SATURATION)
        val light = (bins.weightedLight[bin] / w).coerceIn(MIN_AMBIENT_LIGHTNESS, MAX_AMBIENT_LIGHTNESS)
        return floatArrayOf(hue, sat, light)
    }

    private fun resolveSecondaryHsl(
        bins: HueBinAccumulator,
        primaryBin: Int,
        primaryHsl: FloatArray
    ): FloatArray {
        val secondaryBin = findBestBin(bins.weights, excludedBin = primaryBin)
        val hasStrongSecondary = secondaryBin >= 0 &&
            bins.weights[secondaryBin] >= bins.weights[primaryBin] * SECONDARY_WEIGHT_RATIO
        return if (hasStrongSecondary) {
            val sec = extractBinHsl(bins, secondaryBin)
            floatArrayOf(sec[0], sec[1], (sec[2] + SECONDARY_LIGHTNESS_OFFSET).coerceAtLeast(MIN_AMBIENT_LIGHTNESS))
        } else {
            val shiftedHue = (primaryHsl[0] + SECONDARY_HUE_SHIFT_DEG) % DEGREES_IN_CIRCLE
            val light = (primaryHsl[2] + SECONDARY_LIGHTNESS_OFFSET).coerceAtLeast(MIN_AMBIENT_LIGHTNESS)
            floatArrayOf(shiftedHue, primaryHsl[1], light)
        }
    }

    private fun neutralFallbackPalette(): AmbientPalette = AmbientPalette(
        primary = hslToColor(NEUTRAL_PRIMARY_HUE, NEUTRAL_SATURATION, NEUTRAL_LIGHTNESS),
        secondary = hslToColor(NEUTRAL_SECONDARY_HUE, NEUTRAL_SATURATION, NEUTRAL_LIGHTNESS)
    )

    private fun rgbToHsl(r: Float, g: Float, b: Float): FloatArray {
        val maxVal = max(r, max(g, b))
        val minVal = min(r, min(g, b))
        val delta = maxVal - minVal
        val l = (maxVal + minVal) / 2f
        if (delta == 0f) return floatArrayOf(0f, 0f, l)

        val s = delta / (1f - abs(2f * l - 1f))
        val rawHue = when (maxVal) {
            r -> ((g - b) / delta) + if (g < b) HUE_WRAP_OFFSET else 0f
            g -> ((b - r) / delta) + HUE_GREEN_OFFSET
            else -> ((r - g) / delta) + HUE_BLUE_OFFSET
        }
        return floatArrayOf((rawHue * HUE_SECTOR_DEG) % DEGREES_IN_CIRCLE, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    private fun hslToColor(h: Float, s: Float, l: Float): Color {
        val c = (1f - abs(2f * l - 1f)) * s
        val sector = (h / HUE_SECTOR_DEG) % HUE_WRAP_OFFSET
        val x = c * (1f - abs(sector % 2f - 1f))
        val m = l - c / 2f
        val (r1, g1, b1) = sectorRgb(sector.toInt(), c, x)
        return Color(
            red = (r1 + m).coerceIn(0f, 1f),
            green = (g1 + m).coerceIn(0f, 1f),
            blue = (b1 + m).coerceIn(0f, 1f),
            alpha = 1f
        )
    }

    private fun sectorRgb(sector: Int, c: Float, x: Float): Triple<Float, Float, Float> = when (sector) {
        0 -> Triple(c, x, 0f)
        1 -> Triple(x, c, 0f)
        2 -> Triple(0f, c, x)
        SECTOR_THREE -> Triple(0f, x, c)
        SECTOR_FOUR -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
}

private const val SECTOR_THREE = 3
private const val SECTOR_FOUR = 4
