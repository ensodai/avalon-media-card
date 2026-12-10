package org.ensodai.avalonmediacard.plugins.rutube.domain.usecase

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.model.UserMovieItem
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.UserEpisodeProgress
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import kotlin.uuid.Uuid

private const val DEFAULT_LOCALE = "ru"

internal suspend fun resolveUserLocale(context: PluginContext, userId: Uuid?): String = if (userId != null) {
    suspendRunCatching {
        context.userGlobalSettings.getUserSettings(userId)?.uiLocale?.ifBlank { DEFAULT_LOCALE }
            ?: DEFAULT_LOCALE
    }.getOrElse { e ->
        context.logger.warn("Rutube: Failed to read user locale for $userId: ${e.message}")
        DEFAULT_LOCALE
    }
} else {
    DEFAULT_LOCALE
}

internal suspend fun loadMediaMetadataSafe(
    context: PluginContext,
    key: MediaKey,
    language: String
): MediaMetadata? = suspendRunCatching {
    context.catalog.getMediaDetails(key, language = language)
}.getOrElse { e ->
    context.logger.warn("Rutube: Failed to load metadata for ${key.id}: ${e.message}")
    null
}

internal suspend fun loadUserMovieSafe(
    context: PluginContext,
    userId: Uuid?,
    key: MediaKey
): UserMovieItem? = if (userId != null) {
    suspendRunCatching {
        context.userMovies.getUserMovies(userId).find { it.mediaId == key.id }
    }.getOrElse { e ->
        context.logger.warn("Rutube: Failed to load user movie state for ${key.id}: ${e.message}")
        null
    }
} else {
    null
}

internal suspend fun loadEpisodesProgressSafe(
    context: PluginContext,
    userId: Uuid?,
    key: MediaKey
): List<UserEpisodeProgress> = if (userId != null) {
    suspendRunCatching {
        context.userEpisodes.getEpisodesProgress(userId, key.id)
    }.getOrElse { e ->
        context.logger.warn("Rutube: Failed to load episode progress for ${key.id}: ${e.message}")
        emptyList()
    }
} else {
    emptyList()
}

internal suspend fun loadSeasonDetailsSafe(
    context: PluginContext,
    key: MediaKey,
    seasonNum: Int,
    language: String
): List<EpisodeItem> = suspendRunCatching {
    context.catalog.getSeasonDetails(key, seasonNum, language = language)
}.getOrElse { e ->
    context.logger.warn("Rutube: Failed to load TMDB season $seasonNum for ${key.id}: ${e.message}")
    emptyList()
}
