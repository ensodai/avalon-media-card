package org.ensodai.avalonmediacard.presentation.screens.commonComponents

private const val ISO_DATE_PARTS_COUNT = 3

private val russianMonthNames = listOf(
    "января",
    "февраля",
    "марта",
    "апреля",
    "мая",
    "июня",
    "июля",
    "августа",
    "сентября",
    "октября",
    "ноября",
    "декабря"
)

/**
 * Converts ISO-8601 date string ("YYYY-MM-DD") to natural Russian format ("D месяца YYYY").
 * Example: "2001-09-26" -> "26 сентября 2001".
 * Returns original string if not in "YYYY-MM-DD" format.
 */
fun formatHumanDate(dateStr: String): String {
    val parts = dateStr.split("-")
    val month = parts.getOrNull(1)?.toIntOrNull()
    val day = parts.getOrNull(2)?.toIntOrNull()
    val monthName = if (parts.size == ISO_DATE_PARTS_COUNT && month != null) {
        russianMonthNames.getOrNull(month - 1)
    } else {
        null
    }
    return if (monthName != null && day != null) {
        "$day $monthName ${parts[0]}"
    } else {
        dateStr
    }
}
