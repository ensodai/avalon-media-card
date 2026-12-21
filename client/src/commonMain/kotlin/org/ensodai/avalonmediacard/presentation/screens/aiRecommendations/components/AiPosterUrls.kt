package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

private const val PROXY_IMAGE_PREFIX = "/api/media/image"

internal object AiPosterSize {
    const val TINY = "w92"
    const val SMALL = "w185"
    const val MEDIUM = "w342"
    const val LARGE = "w500"
}

internal fun resolveAiPosterProxyUrl(posterPath: String?, size: String): String? {
    val clean = posterPath?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return when {
        clean.startsWith("http") || clean.startsWith(PROXY_IMAGE_PREFIX) -> clean
        else -> "$PROXY_IMAGE_PREFIX/$size/${clean.trimStart('/')}"
    }
}
