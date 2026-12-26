package org.ensodai.avalonmediacard.plugins.rutube.domain.usecase

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.UserEpisodeProgress
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeLanguageCode
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeMetadataLookup
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeUserMovieLookup
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeUserOwner

private const val DEFAULT_LOCALE = "ru"

internal suspend fun resolveUserLocale(
    context: PluginContext,
    user: RutubeUserOwner
): RutubeLanguageCode = when (user) {
    is RutubeUserOwner.Identified -> {
        val locale = suspendRunCatching {
            context.userGlobalSettings.getUserSettings(user.userId)?.uiLocale?.ifBlank { DEFAULT_LOCALE }
                ?: DEFAULT_LOCALE
        }.getOrElse { e ->
            context.logger.warn("Rutube: Failed to read user locale for ${user.userId}: ${e.message.orEmpty()}")
            DEFAULT_LOCALE
        }
        RutubeLanguageCode(locale)
    }
    RutubeUserOwner.Anonymous -> RutubeLanguageCode(DEFAULT_LOCALE)
}

internal suspend fun loadMediaMetadataSafe(
    context: PluginContext,
    key: MediaKey,
    language: RutubeLanguageCode
): RutubeMetadataLookup = suspendRunCatching {
    RutubeMetadataLookup.Loaded(context.catalog.getMediaDetails(key, language = language.value))
}.getOrElse { e ->
    context.logger.warn("Rutube: Failed to load metadata for ${key.id}: ${e.message.orEmpty()}")
    RutubeMetadataLookup.Missing
}

internal suspend fun loadUserMovieSafe(
    context: PluginContext,
    user: RutubeUserOwner,
    key: MediaKey
): RutubeUserMovieLookup = when (user) {
    is RutubeUserOwner.Identified -> suspendRunCatching {
        when (val movie = context.userMovies.getUserMovies(user.userId).find { it.mediaId == key.id }) {
            null -> RutubeUserMovieLookup.Missing
            else -> RutubeUserMovieLookup.Loaded(movie)
        }
    }.getOrElse { e ->
        context.logger.warn("Rutube: Failed to load user movie state for ${key.id}: ${e.message.orEmpty()}")
        RutubeUserMovieLookup.Missing
    }
    RutubeUserOwner.Anonymous -> RutubeUserMovieLookup.Missing
}

internal suspend fun loadEpisodesProgressSafe(
    context: PluginContext,
    user: RutubeUserOwner,
    key: MediaKey
): List<UserEpisodeProgress> = when (user) {
    is RutubeUserOwner.Identified -> suspendRunCatching {
        context.userEpisodes.getEpisodesProgress(user.userId, key.id)
    }.getOrElse { e ->
        context.logger.warn("Rutube: Failed to load episode progress for ${key.id}: ${e.message.orEmpty()}")
        emptyList()
    }
    RutubeUserOwner.Anonymous -> emptyList()
}

internal suspend fun loadSeasonDetailsSafe(
    context: PluginContext,
    key: MediaKey,
    seasonNum: Int,
    language: RutubeLanguageCode
): List<EpisodeItem> = suspendRunCatching {
    context.catalog.getSeasonDetails(key, seasonNum, language = language.value)
}.getOrElse { e ->
    context.logger.warn("Rutube: Failed to load TMDB season $seasonNum for ${key.id}: ${e.message.orEmpty()}")
    emptyList()
}
