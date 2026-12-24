@file:Suppress("DEPRECATION")

package org.ensodai.avalonmediacard.feature.sync.application.processors

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.auth.ExternalHistoryItem
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.UserEpisodeItem
import org.ensodai.avalonmediacard.contract.model.UserMovieItem
import org.ensodai.avalonmediacard.feature.library.infrastructure.UserMovieRepository
import org.slf4j.LoggerFactory

@Deprecated("Unused Trakt sync processor; disabled and excluded from Koin DI.")
class HistorySyncProcessor(
    private val userMovieRepository: UserMovieRepository
) {
    private val logger = LoggerFactory.getLogger(HistorySyncProcessor::class.java)

    suspend fun sync(
        context: SyncContext,
        localMovies: List<UserMovieItem>,
        localEpisodes: List<UserEpisodeItem>,
        externalHistory: List<ExternalHistoryItem>
    ): List<ExternalHistoryItem> {
        if (!context.settings.syncHistory) return emptyList()

        val historyToPush = mutableListOf<ExternalHistoryItem>()
        reconcileMoviesHistory(context, localMovies, externalHistory, historyToPush)
        reconcileEpisodesHistory(context, localEpisodes, externalHistory, historyToPush)
        importExternalMoviesHistory(context.userId, localMovies, externalHistory)
        return historyToPush
    }

    private suspend fun reconcileMoviesHistory(
        context: SyncContext,
        localMovies: List<UserMovieItem>,
        externalHistory: List<ExternalHistoryItem>,
        historyToPush: MutableList<ExternalHistoryItem>
    ) {
        localMovies.filter { it.mediaType == MediaType.MOVIE }.forEach { localMovie ->
            val extHistory = externalHistory.find {
                it.tmdbId == localMovie.mediaId.toIntOrNull() && it.mediaType == MediaType.MOVIE
            }
            if (extHistory != null) {
                if (localMovie.status != MediaStatus.COMPLETED) {
                    logger.info("Movie {} is watched on Trakt. Marking COMPLETED locally.", localMovie.mediaId)
                    val _ = userMovieRepository.updateUserMovie(
                        localMovie.copy(status = MediaStatus.COMPLETED, lastWatchedAt = extHistory.watchedAt)
                    )
                } else if (context.isFirstSync && localMovie.lastWatchedAt > extHistory.watchedAt) {
                    logger.info("Local watch date newer for movie {}. Pushing history.", localMovie.mediaId)
                    historyToPush.add(
                        ExternalHistoryItem(
                            localMovie.mediaId.toIntOrNull() ?: 0,
                            MediaType.MOVIE,
                            localMovie.lastWatchedAt
                        )
                    )
                }
            } else if (localMovie.status == MediaStatus.COMPLETED) {
                logger.info("Movie {} is COMPLETED locally. Pushing history.", localMovie.mediaId)
                historyToPush.add(
                    ExternalHistoryItem(
                        localMovie.mediaId.toIntOrNull() ?: 0,
                        MediaType.MOVIE,
                        localMovie.lastWatchedAt
                    )
                )
            }
        }
    }

    private suspend fun reconcileEpisodesHistory(
        context: SyncContext,
        localEpisodes: List<UserEpisodeItem>,
        externalHistory: List<ExternalHistoryItem>,
        historyToPush: MutableList<ExternalHistoryItem>
    ) {
        localEpisodes.forEach { ep ->
            reconcileSingleEpisodeHistory(context, ep, externalHistory, historyToPush)
        }
    }

    private suspend fun reconcileSingleEpisodeHistory(
        context: SyncContext,
        ep: UserEpisodeItem,
        externalHistory: List<ExternalHistoryItem>,
        historyToPush: MutableList<ExternalHistoryItem>
    ) {
        val ext = findExternalEpisodeMatch(ep, externalHistory)
        when {
            ext != null && !ep.isWatched -> {
                logger.info("Episode {} S{}E{} watched on Trakt. Marking local.", ep.mediaId, ep.season, ep.episode)
                val _ = userMovieRepository.updateUserEpisode(ep.copy(isWatched = true, lastWatchedAt = ext.watchedAt))
            }
            shouldPushEpisode(ext, context.isFirstSync, ep) -> {
                historyToPush.add(
                    ExternalHistoryItem(
                        ep.mediaId.toIntOrNull() ?: 0,
                        MediaType.TV,
                        ep.lastWatchedAt,
                        ep.season,
                        ep.episode
                    )
                )
            }
        }
    }

    private fun findExternalEpisodeMatch(
        ep: UserEpisodeItem,
        externalHistory: List<ExternalHistoryItem>
    ): ExternalHistoryItem? {
        val epTmdbId = ep.mediaId.toIntOrNull()
        return externalHistory.find {
            it.tmdbId == epTmdbId && it.mediaType == MediaType.TV &&
                it.season == ep.season && it.episode == ep.episode
        }
    }

    private fun shouldPushEpisode(
        ext: ExternalHistoryItem?,
        isFirstSync: Boolean,
        ep: UserEpisodeItem
    ): Boolean = ext == null || (isFirstSync && ep.lastWatchedAt > ext.watchedAt)

    private suspend fun importExternalMoviesHistory(
        userId: Uuid,
        localMovies: List<UserMovieItem>,
        externalHistory: List<ExternalHistoryItem>
    ) {
        externalHistory.filter { it.mediaType == MediaType.MOVIE }.forEach { extHistory ->
            val exists = localMovies.any {
                it.mediaId == extHistory.tmdbId.toString() && it.mediaType == MediaType.MOVIE
            }
            if (!exists) {
                logger.info("Importing external watch history for new movie {}", extHistory.tmdbId)
                val _ = userMovieRepository.updateUserMovie(
                    UserMovieItem(
                        id = Uuid.random(),
                        userId = userId,
                        catalogId = "tmdb",
                        mediaId = extHistory.tmdbId.toString(),
                        mediaType = MediaType.MOVIE,
                        status = MediaStatus.COMPLETED,
                        userRating = null,
                        progressSeconds = 0L,
                        durationSeconds = 0L,
                        lastWatchedAt = extHistory.watchedAt
                    )
                )
            }
        }
    }
}
