package org.ensodai.avalonmediacard.plugins.mediadetails.domain

import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.model.TmdbMovieDto
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem

interface MediaDetailsRepository {
    suspend fun getRecommendations(key: MediaKey, page: Int, language: DetailsLanguageCode): List<TmdbMovieDto>
    suspend fun getSimilar(key: MediaKey, page: Int, language: DetailsLanguageCode): List<TmdbMovieDto>
    suspend fun getMediaDetails(
        key: MediaKey,
        requireSeasons: Boolean,
        requireVideos: Boolean,
        language: DetailsLanguageCode
    ): MediaMetadata

    suspend fun getSeasonDetails(
        key: MediaKey,
        seasonNumber: Int,
        language: DetailsLanguageCode
    ): List<EpisodeItem>
}

class MediaDetailsRepositoryImpl(
    private val context: PluginContext
) : MediaDetailsRepository {
    override suspend fun getRecommendations(
        key: MediaKey,
        page: Int,
        language: DetailsLanguageCode
    ): List<TmdbMovieDto> = context.catalog.getRecommendations(key, page, language.value)

    override suspend fun getSimilar(
        key: MediaKey,
        page: Int,
        language: DetailsLanguageCode
    ): List<TmdbMovieDto> = context.catalog.getSimilar(key, page, language.value)

    override suspend fun getMediaDetails(
        key: MediaKey,
        requireSeasons: Boolean,
        requireVideos: Boolean,
        language: DetailsLanguageCode
    ): MediaMetadata = context.catalog.getMediaDetails(key, requireSeasons, requireVideos, language.value)

    override suspend fun getSeasonDetails(
        key: MediaKey,
        seasonNumber: Int,
        language: DetailsLanguageCode
    ): List<EpisodeItem> = context.catalog.getSeasonDetails(key, seasonNumber, language.value)
}
