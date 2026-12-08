package org.ensodai.avalonmediacard.presentation.utils

import java.util.Locale

actual object CountryNameResolver {
    actual fun resolve(code: String, languageTag: String): String {
        val normalized = code.trim().uppercase()
        if (normalized.isBlank()) return ""
        val displayLocale = Locale.forLanguageTag(languageTag).takeIf { it.language.isNotBlank() }
            ?: Locale.getDefault()
        val resolved = Locale.Builder().setRegion(normalized).build().getDisplayCountry(displayLocale)
        return resolved.takeIf { it.isNotBlank() && !it.equals(normalized, ignoreCase = true) } ?: normalized
    }
}
