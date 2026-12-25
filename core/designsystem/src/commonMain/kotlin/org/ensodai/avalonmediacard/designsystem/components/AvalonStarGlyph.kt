package org.ensodai.avalonmediacard.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val STAR_POINTS = 5
private const val STAR_VERTICES = STAR_POINTS * 2
private const val STAR_OUTER_RADIUS_FACTOR = 0.44f
private const val STAR_INNER_RADIUS_FACTOR = 0.20f
private const val STAR_START_ANGLE_RAD = -PI / 2.0

@Composable
internal fun FilledStarGlyph(color: Color, size: Dp) {
    Canvas(modifier = Modifier.size(size)) {
        val path = buildStarPath(this.size.width / 2f, this.size.height / 2f, this.size.minDimension)
        drawPath(path = path, color = color)
    }
}

private fun buildStarPath(cx: Float, cy: Float, minDim: Float): Path {
    val outerR = minDim * STAR_OUTER_RADIUS_FACTOR
    val innerR = minDim * STAR_INNER_RADIUS_FACTOR
    val step = PI / STAR_POINTS
    return Path().apply {
        for (v in 0 until STAR_VERTICES) {
            val radius = if (v % 2 == 0) outerR else innerR
            val angle = STAR_START_ANGLE_RAD + v * step
            val x = cx + (radius * cos(angle)).toFloat()
            val y = cy + (radius * sin(angle)).toFloat()
            if (v == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}
