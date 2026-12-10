@file:Suppress("DEPRECATION")

package org.ensodai.avalonmediacard.feature.sync.application.processors

import kotlin.time.Clock
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.auth.ExternalWatchlistItem
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.model.UserMovieItem
import org.ensodai.avalonmediacard.feature.library.infrastructure.UserMovieRepository
import org.slf4j.LoggerFactory


@Deprecated("Unused Trakt sync processor; disabled and excluded from Koin DI.")
class WatchlistSyncProcessor(
    private val userMovieRepository: UserMovieRepository
) {
    private val logger = LoggerFactory.getLogger(WatchlistSyncProcessor::class.java)

    private suspend fun pushLocalPlannedMovies(
        localMovies: List<UserMovieItem>,
        externalWatchlist: List<ExternalWatchlistItem>,
        watchlistToPush: MutableList<ExternalWatchlistItem>
    ) {
        localMovies.filter { it.status == MediaStatus.PLANNED }.forEach { localMovie ->
            val extWatchlist = externalWatchlist.find {
                it.tmdbId == localMovie.mediaId.toIntOrNull() && it.mediaType == localMovie.mediaType
            }
            if (extWatchlist == null) {
                logger.info("Media ${localMovie.mediaId} is PLANNED locally. Pushing to external watchlist.")
                watchlistToPush.add(
                    ExternalWatchlistItem(
                        tmdbId = localMovie.mediaId.toIntOrNull() ?: 0,
                        mediaType = localMovie.mediaType,
                        addedAt = localMovie.lastWatchedAt
                    )
                )
            }
        }
    }

    suspend fun sync(
        context: SyncContext,
        localMovies: List<UserMovieItem>,
        externalWatchlist: List<ExternalWatchlistItem>
    ): List<ExternalWatchlistItem> {
        if (!context.settings.syncWatchlist) return emptyList()

        val watchlistToPush = mutableListOf<ExternalWatchlistItem>()
        val userId = context.userId
        pushLocalPlannedMovies(localMovies, externalWatchlist, watchlistToPush)

        externalWatchlist.forEach { extWatchlist ->
            val localMovie = localMovies.find {
                it.mediaId == extWatchlist.tmdbId.toString() &&
                        it.mediaType == extWatchlist.mediaType
            }
            if (localMovie == null) {
                logger.info("Importing external watchlist item ${extWatchlist.tmdbId} as PLANNED")
                userMovieRepository.updateUserMovie(
                    UserMovieItem(
                        id = Uuid.random(),
                        userId = userId,
                        catalogId = "tmdb",
                        mediaId = extWatchlist.tmdbId.toString(),
                        mediaType = extWatchlist.mediaType,
                        status = MediaStatus.PLANNED,
                        userRating = null,
                        progressSeconds = 0L,
                        durationSeconds = 0L,
                        lastWatchedAt = extWatchlist.addedAt
                    )
                )
            }
        }

        return watchlistToPush
    }
}
