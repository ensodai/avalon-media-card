@file:Suppress("DEPRECATION")

package org.ensodai.avalonmediacard.feature.sync.application.processors

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.auth.ExternalRatingItem
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.model.UserMovieItem
import org.ensodai.avalonmediacard.feature.library.infrastructure.UserMovieRepository
import org.slf4j.LoggerFactory

@Deprecated("Unused Trakt sync processor; disabled and excluded from Koin DI.")
class RatingSyncProcessor(
    private val userMovieRepository: UserMovieRepository
) {
    private val logger = LoggerFactory.getLogger(RatingSyncProcessor::class.java)

    suspend fun sync(
        context: SyncContext,
        localMovies: List<UserMovieItem>,
        externalRatings: List<ExternalRatingItem>
    ): List<ExternalRatingItem> {
        if (!context.settings.syncRatings) return emptyList()

        val ratingsToPush = mutableListOf<ExternalRatingItem>()
        reconcileLocalRatings(context, localMovies, externalRatings, ratingsToPush)
        importExternalRatings(context.userId, localMovies, externalRatings)
        return ratingsToPush
    }

    private suspend fun reconcileLocalRatings(
        context: SyncContext,
        localMovies: List<UserMovieItem>,
        externalRatings: List<ExternalRatingItem>,
        ratingsToPush: MutableList<ExternalRatingItem>
    ) {
        localMovies.forEach { localMovie ->
            val extRating = externalRatings.find {
                it.tmdbId == localMovie.mediaId.toIntOrNull() &&
                    it.mediaType == localMovie.mediaType &&
                    it.season == null
            }
            if (extRating != null) {
                reconcileMatchingRating(context.isFirstSync, localMovie, extRating, ratingsToPush)
            } else {
                val localRating = localMovie.userRating
                if (localRating != null && localRating > 0) {
                    logger.info("Pushing local rating for {} -> {}", localMovie.mediaId, localRating)
                    ratingsToPush.add(
                        ExternalRatingItem(
                            tmdbId = localMovie.mediaId.toIntOrNull() ?: 0,
                            mediaType = localMovie.mediaType,
                            rating = localRating,
                            ratedAt = localMovie.lastWatchedAt
                        )
                    )
                }
            }
        }
    }

    private suspend fun reconcileMatchingRating(
        isFirstSync: Boolean,
        localMovie: UserMovieItem,
        extRating: ExternalRatingItem,
        ratingsToPush: MutableList<ExternalRatingItem>
    ) {
        if (localMovie.userRating == extRating.rating) return
        if (isFirstSync && localMovie.lastWatchedAt > extRating.ratedAt) {
            logger.info("Local rating newer for {}. Pushing {} to Trakt.", localMovie.mediaId, localMovie.userRating)
            ratingsToPush.add(
                ExternalRatingItem(
                    tmdbId = localMovie.mediaId.toIntOrNull() ?: 0,
                    mediaType = localMovie.mediaType,
                    rating = localMovie.userRating ?: 0,
                    ratedAt = localMovie.lastWatchedAt
                )
            )
        } else {
            logger.info("Updating local rating for {} -> {}", localMovie.mediaId, extRating.rating)
            val _ = userMovieRepository.updateUserMovie(localMovie.copy(userRating = extRating.rating))
        }
    }

    private suspend fun importExternalRatings(
        userId: Uuid,
        localMovies: List<UserMovieItem>,
        externalRatings: List<ExternalRatingItem>
    ) {
        externalRatings.filter { it.season == null }.forEach { extRating ->
            val localMovie = localMovies.find {
                it.mediaId == extRating.tmdbId.toString() && it.mediaType == extRating.mediaType
            }
            if (localMovie == null) {
                logger.info(
                    "Importing external rating {} ({}) -> {}",
                    extRating.tmdbId,
                    extRating.mediaType,
                    extRating.rating
                )
                val _ = userMovieRepository.updateUserMovie(
                    UserMovieItem(
                        id = Uuid.random(),
                        userId = userId,
                        catalogId = "tmdb",
                        mediaId = extRating.tmdbId.toString(),
                        mediaType = extRating.mediaType,
                        status = MediaStatus.WATCHING,
                        userRating = extRating.rating,
                        progressSeconds = 0L,
                        durationSeconds = 0L,
                        lastWatchedAt = extRating.ratedAt
                    )
                )
            } else if (localMovie.userRating == null) {
                logger.info("Importing external rating for existing {} -> {}", extRating.tmdbId, extRating.rating)
                val _ = userMovieRepository.updateUserMovie(localMovie.copy(userRating = extRating.rating))
            }
        }
    }
}
