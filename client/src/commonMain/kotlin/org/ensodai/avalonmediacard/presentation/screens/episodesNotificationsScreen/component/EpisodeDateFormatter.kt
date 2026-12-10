package org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.component

import androidx.compose.runtime.Composable
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.month_apr_short
import avalonmediacard.client.generated.resources.month_aug_short
import avalonmediacard.client.generated.resources.month_dec_short
import avalonmediacard.client.generated.resources.month_feb_short
import avalonmediacard.client.generated.resources.month_jan_short
import avalonmediacard.client.generated.resources.month_jul_short
import avalonmediacard.client.generated.resources.month_jun_short
import avalonmediacard.client.generated.resources.month_mar_short
import avalonmediacard.client.generated.resources.month_may_short
import avalonmediacard.client.generated.resources.month_nov_short
import avalonmediacard.client.generated.resources.month_oct_short
import avalonmediacard.client.generated.resources.month_sep_short
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val DATE_PARTS_COUNT = 3

private val monthResources = listOf(
    Res.string.month_jan_short,
    Res.string.month_feb_short,
    Res.string.month_mar_short,
    Res.string.month_apr_short,
    Res.string.month_may_short,
    Res.string.month_jun_short,
    Res.string.month_jul_short,
    Res.string.month_aug_short,
    Res.string.month_sep_short,
    Res.string.month_oct_short,
    Res.string.month_nov_short,
    Res.string.month_dec_short
)

private fun parseReleaseDateParts(airDate: String?): Pair<Int, StringResource>? {
    val parts = airDate?.takeIf { it.isNotBlank() }?.split("-")
    val validParts = parts?.takeIf { it.size == DATE_PARTS_COUNT }
    val day = validParts?.get(2)?.toIntOrNull()
    val monthRes = validParts?.get(1)?.toIntOrNull()?.let { monthResources.getOrNull(it - 1) }
    return if (day != null && monthRes != null) day to monthRes else null
}

@Composable
fun formatReleaseDate(airDate: String?): String? {
    if (airDate.isNullOrBlank()) return null
    val parsed = parseReleaseDateParts(airDate)
    return if (parsed != null) {
        val monthName = stringResource(parsed.second)
        "${parsed.first} $monthName"
    } else {
        airDate
    }
}
