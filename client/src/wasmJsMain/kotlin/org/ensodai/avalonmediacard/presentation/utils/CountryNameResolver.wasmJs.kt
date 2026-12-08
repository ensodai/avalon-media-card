package org.ensodai.avalonmediacard.presentation.utils

actual object CountryNameResolver {
    actual fun resolve(code: String, languageTag: String): String {
        val normalized = code.trim().uppercase()
        if (normalized.isBlank()) return ""
        val lang = languageTag.trim().ifBlank { "ru" }
        val resolved = resolveRegionDisplayName(normalized, lang)
        return resolved.takeIf { it.isNotBlank() } ?: normalized
    }
}

private fun resolveRegionDisplayName(regionCode: String, languageTag: String): String = js(
    """
    {
        try {
            const dn = new Intl.DisplayNames([languageTag], { type: 'region' });
            return dn.of(regionCode) || regionCode;
        } catch (e) {
            return regionCode;
        }
    }
    """
)
