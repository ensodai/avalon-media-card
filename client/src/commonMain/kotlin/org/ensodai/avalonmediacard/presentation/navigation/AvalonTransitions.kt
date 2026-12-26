package org.ensodai.avalonmediacard.presentation.navigation

import androidx.compose.animation.core.CubicBezierEasing

private const val DEFAULT_X1 = 0.25f
private const val DEFAULT_Y1 = 0.1f
private const val DEFAULT_X2 = 0.25f
private const val DEFAULT_Y2 = 1f
private const val QUINT_X1 = 0.23f
private const val QUINT_Y1 = 1f
private const val QUINT_X2 = 0.32f
private const val QUINT_Y2 = 1f

object TelegramEasings {
    val Default = CubicBezierEasing(DEFAULT_X1, DEFAULT_Y1, DEFAULT_X2, DEFAULT_Y2)
    val EaseOutQuint = CubicBezierEasing(QUINT_X1, QUINT_Y1, QUINT_X2, QUINT_Y2)
}

object AvalonTransitions {
    const val PARALLAX_FACTOR = 0.1f
    const val BASE_DURATION_MS = 300
}
