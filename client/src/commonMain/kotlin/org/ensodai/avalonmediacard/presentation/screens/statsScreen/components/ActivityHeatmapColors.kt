package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import org.ensodai.avalonmediacard.designsystem.theme.AvalonColors

private const val TIER_1_LERP_FRACTION = 0.10f
private const val TIER_3_LERP_FRACTION = 0.61f

internal fun heatmapTier1Color(colors: AvalonColors): Color =
    lerp(colors.chartTrack, colors.chartBarPeak, TIER_1_LERP_FRACTION)

internal fun heatmapTier3Color(colors: AvalonColors): Color =
    lerp(colors.chartTrack, colors.chartBarPeak, TIER_3_LERP_FRACTION)
