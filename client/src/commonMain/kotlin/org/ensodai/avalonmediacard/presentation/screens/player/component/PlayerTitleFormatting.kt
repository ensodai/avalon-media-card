package org.ensodai.avalonmediacard.presentation.screens.player.component

import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerTitleData

private const val TWO_DIGIT_PAD = 2

fun getPlayerTitleTexts(
    mediaType: EntityType,
    seriesTitle: String?,
    title: String,
    currentEpisode: MediaStream?
): PlayerTitleData {
    val isMovie = mediaType == EntityType.MOVIE
    val cleanEpName = cleanEpisodeName(currentEpisode)
    val topText = resolveTopTitle(
        isMovie = isMovie,
        seriesTitle = seriesTitle,
        title = title,
        cleanEpName = cleanEpName
    )
    val bottomText = resolveBottomTitle(
        isMovie = isMovie,
        seriesTitle = seriesTitle,
        title = title,
        cleanEpName = cleanEpName,
        currentEpisode = currentEpisode
    )
    return PlayerTitleData(topText, bottomText)
}

private fun cleanEpisodeName(currentEpisode: MediaStream?): String {
    val episode = currentEpisode?.episodeNumber
    val rawName = currentEpisode?.episodeName.orEmpty()
    val prefix = episode?.let { "$it. " }
    return if (prefix != null && rawName.startsWith(prefix)) {
        rawName.removePrefix(prefix).trim()
    } else {
        rawName
    }
}

private fun resolveTopTitle(
    isMovie: Boolean,
    seriesTitle: String?,
    title: String,
    cleanEpName: String
): String = when {
    isMovie -> ""
    !seriesTitle.isNullOrBlank() -> seriesTitle
    !title.equals(cleanEpName, ignoreCase = true) -> title
    else -> ""
}

private fun resolveBottomTitle(
    isMovie: Boolean,
    seriesTitle: String?,
    title: String,
    cleanEpName: String,
    currentEpisode: MediaStream?
): String {
    if (isMovie) {
        return seriesTitle?.takeIf { it.isNotBlank() }
            ?: cleanEpName.ifBlank { title }
    }
    val season = currentEpisode?.seasonNumber
    val episode = currentEpisode?.episodeNumber
    return if (season != null && episode != null) {
        val code = "S${season.toString().padStart(TWO_DIGIT_PAD, '0')}" +
            "E${episode.toString().padStart(TWO_DIGIT_PAD, '0')}"
        if (cleanEpName.isNotBlank()) "$code • $cleanEpName" else code
    } else {
        cleanEpName.ifBlank { title }
    }
}
