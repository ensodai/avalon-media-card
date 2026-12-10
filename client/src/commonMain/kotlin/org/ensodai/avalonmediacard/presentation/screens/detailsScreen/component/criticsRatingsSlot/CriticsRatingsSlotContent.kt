package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.criticsRatingsSlot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.contract.slot.MediaRatingItem
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

private const val RATING_ROUND_FACTOR = 10
private const val RATING_SCALE_DIVISOR = 10.0
private const val HIGH_RATING_THRESHOLD = 7.0
private const val MEDIUM_RATING_THRESHOLD = 5.0

@Composable
fun CriticsRatingsSlotContent(
    data: SlotData.Header,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    val ratingVal = data.rating
    val ratingsList = when {
        data.ratings.isNotEmpty() -> data.ratings
        ratingVal != null && ratingVal > 0.0 -> {
            val ratingText = ((ratingVal * RATING_ROUND_FACTOR).toInt() / RATING_SCALE_DIVISOR).toString()
            listOf(MediaRatingItem(source = "TMDB", value = ratingText))
        }
        else -> emptyList()
    }

    if (ratingsList.isNotEmpty() || isLoading) {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isLoading) {
                RatingPill(source = "IMDb", value = "8.5", tint = Color.Transparent, isLoading = true)
                RatingPill(source = "KP", value = "8.0", tint = Color.Transparent, isLoading = true)
            } else {
                ratingsList.forEach { rating ->
                    val ratingColor = getRatingColor(rating.source, rating.value)
                    RatingPill(source = rating.source, value = rating.value, tint = ratingColor, isLoading = false)
                }
            }
        }
    }
}

@Composable
fun getRatingColor(source: String, value: String): Color {
    val cleanValue = value.replace("%", "").replace(",", ".").trim()
    val num = cleanValue.toDoubleOrNull() ?: return AvalonTheme.colors.accentGold

    val is100Scale = value.contains("%") ||
        source.equals("Rotten Tomatoes", ignoreCase = true) ||
        source.equals("Metacritic", ignoreCase = true)

    val normalized = if (is100Scale) num / RATING_SCALE_DIVISOR else num

    return when {
        normalized >= HIGH_RATING_THRESHOLD -> AvalonTheme.colors.statusLive
        normalized >= MEDIUM_RATING_THRESHOLD -> AvalonTheme.colors.accentGold
        else -> AvalonTheme.colors.statusDanger
    }
}
