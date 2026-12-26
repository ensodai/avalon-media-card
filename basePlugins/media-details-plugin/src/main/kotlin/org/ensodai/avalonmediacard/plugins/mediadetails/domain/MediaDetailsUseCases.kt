package org.ensodai.avalonmediacard.plugins.mediadetails.domain

import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.model.TmdbMovieDto
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem

class GetRecommendationsUseCase(private val repository: MediaDetailsRepository) {
    suspend operator fun invoke(key: MediaKey, page: Int, language: DetailsLanguageCode): List<TmdbMovieDto> =
        repository.getRecommendations(key, page, language)
}

class GetSimilarUseCase(private val repository: MediaDetailsRepository) {
    suspend operator fun invoke(key: MediaKey, page: Int, language: DetailsLanguageCode): List<TmdbMovieDto> =
        repository.getSimilar(key, page, language)
}

class GetMediaDetailsUseCase(private val repository: MediaDetailsRepository) {
    suspend operator fun invoke(key: MediaKey, language: DetailsLanguageCode): MediaMetadata =
        repository.getMediaDetails(key, requireSeasons = true, requireVideos = true, language = language)
}

class GetSeasonDetailsUseCase(private val repository: MediaDetailsRepository) {
    suspend operator fun invoke(
        key: MediaKey,
        seasonNumber: Int,
        language: DetailsLanguageCode
    ): List<EpisodeItem> = repository.getSeasonDetails(key, seasonNumber, language)
}
