package org.ensodai.avalonmediacard.presentation.screens.commonComponents

/**
 * Converts ISO-8601 date string ("YYYY-MM-DD") to natural Russian format ("D месяца YYYY").
 * Example: "2001-09-26" -> "26 сентября 2001".
 * Returns original string if not in "YYYY-MM-DD" format.
 */
fun formatHumanDate(dateStr: String): String {
    val parts = dateStr.split("-")
    if (parts.size != 3) return dateStr
    val year = parts[0]
    val month = parts[1].toIntOrNull() ?: return dateStr
    val day = parts[2].toIntOrNull() ?: return dateStr

    val monthName = when (month) {
        1 -> "января"
        2 -> "февраля"
        3 -> "марта"
        4 -> "апреля"
        5 -> "мая"
        6 -> "июня"
        7 -> "июля"
        8 -> "августа"
        9 -> "сентября"
        10 -> "октября"
        11 -> "ноября"
        12 -> "декабря"
        else -> return dateStr
    }
    return "$day $monthName $year"
}
