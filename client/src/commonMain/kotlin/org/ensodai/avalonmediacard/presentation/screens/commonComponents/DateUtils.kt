package org.ensodai.avalonmediacard.presentation.screens.commonComponents

import androidx.compose.runtime.Composable
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.stats_month_gen_1
import avalonmediacard.client.generated.resources.stats_month_gen_10
import avalonmediacard.client.generated.resources.stats_month_gen_11
import avalonmediacard.client.generated.resources.stats_month_gen_12
import avalonmediacard.client.generated.resources.stats_month_gen_2
import avalonmediacard.client.generated.resources.stats_month_gen_3
import avalonmediacard.client.generated.resources.stats_month_gen_4
import avalonmediacard.client.generated.resources.stats_month_gen_5
import avalonmediacard.client.generated.resources.stats_month_gen_6
import avalonmediacard.client.generated.resources.stats_month_gen_7
import avalonmediacard.client.generated.resources.stats_month_gen_8
import avalonmediacard.client.generated.resources.stats_month_gen_9
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val ISO_DATE_PARTS_COUNT = 3

private val genitiveMonthResources: List<StringResource> = listOf(
    Res.string.stats_month_gen_1,
    Res.string.stats_month_gen_2,
    Res.string.stats_month_gen_3,
    Res.string.stats_month_gen_4,
    Res.string.stats_month_gen_5,
    Res.string.stats_month_gen_6,
    Res.string.stats_month_gen_7,
    Res.string.stats_month_gen_8,
    Res.string.stats_month_gen_9,
    Res.string.stats_month_gen_10,
    Res.string.stats_month_gen_11,
    Res.string.stats_month_gen_12
)

@Composable
fun rememberLocalizedGenitiveMonthNames(): List<String> =
    genitiveMonthResources.map { stringResource(it) }

/**
 * Converts ISO-8601 date string ("YYYY-MM-DD") to localized human format ("D month YYYY").
 * Returns original string if not in "YYYY-MM-DD" format.
 */
@Composable
fun formatHumanDate(dateStr: String): String =
    formatHumanDateWithMonths(dateStr, rememberLocalizedGenitiveMonthNames())

fun formatHumanDateWithMonths(dateStr: String, monthNames: List<String>): String {
    val parts = dateStr.split("-")
    val month = parts.getOrNull(1)?.toIntOrNull()
    val day = parts.getOrNull(2)?.toIntOrNull()
    val monthName = if (parts.size == ISO_DATE_PARTS_COUNT && month != null) {
        monthNames.getOrNull(month - 1)
    } else {
        null
    }
    return if (monthName != null && day != null) {
        "$day $monthName ${parts[0]}"
    } else {
        dateStr
    }
}
