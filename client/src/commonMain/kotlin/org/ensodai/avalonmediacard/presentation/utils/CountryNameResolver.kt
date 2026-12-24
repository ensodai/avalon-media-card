package org.ensodai.avalonmediacard.presentation.utils

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLocale

expect object CountryNameResolver {
    fun resolve(code: String, languageTag: String): String
}

@Composable
fun rememberResolvedCountryName(code: String): String {
    val languageTag = LocalLocale.current.toLanguageTag()
    return CountryNameResolver.resolve(code, languageTag)
}

@Composable
fun rememberResolvedCountryNames(codes: List<String>, maxCount: Int = 2): String? {
    if (codes.isEmpty()) return null
    val languageTag = LocalLocale.current.toLanguageTag()
    val resolved = codes
        .map { it.trim().uppercase() }
        .filter { it.isNotBlank() }
        .distinct()
        .take(maxCount)
        .map { CountryNameResolver.resolve(it, languageTag) }
        .filter { it.isNotBlank() }
    return if (resolved.isEmpty()) null else resolved.joinToString(", ")
}
