@file:Suppress("DEPRECATION")

package org.ensodai.avalonmediacard.feature.sync.application.processors

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.auth.ExternalCollectionItem
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.UserEpisodeItem
import org.ensodai.avalonmediacard.contract.model.UserMovieItem
import org.ensodai.avalonmediacard.feature.library.infrastructure.UserMovieRepository
import org.slf4j.LoggerFactory

@Deprecated("Unused Trakt sync processor; disabled and excluded from Koin DI.")
class CollectionSyncProcessor(
    private val userMovieRepository: UserMovieRepository
) {
    private val logger = LoggerFactory.getLogger(CollectionSyncProcessor::class.java)

    suspend fun sync(
        context: SyncContext,
        localMovies: List<UserMovieItem>,
        localEpisodes: List<UserEpisodeItem>,
        externalCollection: List<ExternalCollectionItem>
    ): List<ExternalCollectionItem> {
        if (!context.settings.syncCollection) return emptyList()

        val collectionToPush = mutableListOf<ExternalCollectionItem>()
        syncMoviesCollection(localMovies, externalCollection, collectionToPush)
        syncEpisodesCollection(localEpisodes, externalCollection, collectionToPush)
        importMissingCollectionMovies(context.userId, localMovies, externalCollection)
        return collectionToPush
    }

    private suspend fun syncMoviesCollection(
        localMovies: List<UserMovieItem>,
        externalCollection: List<ExternalCollectionItem>,
        collectionToPush: MutableList<ExternalCollectionItem>
    ) {
        localMovies.filter { it.mediaType == MediaType.MOVIE }.forEach { localMovie ->
            val ext = externalCollection.find {
                it.tmdbId == localMovie.mediaId.toIntOrNull() && it.mediaType == MediaType.MOVIE
            }
            if (ext != null && !localMovie.inCollection) {
                logger.info("Movie {} is in Trakt collection. Marking locally.", localMovie.mediaId)
                val _ = userMovieRepository.updateUserMovie(localMovie.copy(inCollection = true))
            } else if (ext == null && localMovie.inCollection) {
                logger.info("Movie {} is in local collection. Pushing to Trakt.", localMovie.mediaId)
                collectionToPush.add(
                    ExternalCollectionItem(
                        localMovie.mediaId.toIntOrNull() ?: 0,
                        MediaType.MOVIE,
                        localMovie.lastWatchedAt
                    )
                )
            }
        }
    }

    private suspend fun syncEpisodesCollection(
        localEpisodes: List<UserEpisodeItem>,
        externalCollection: List<ExternalCollectionItem>,
        collectionToPush: MutableList<ExternalCollectionItem>
    ) {
        localEpisodes.forEach { ep ->
            val ext = externalCollection.find {
                it.tmdbId == ep.mediaId.toIntOrNull() &&
                    it.mediaType == MediaType.TV &&
                    it.season == ep.season &&
                    it.episode == ep.episode
            }
            if (ext != null && !ep.inCollection) {
                logger.info("Episode {} S{}E{} is in Trakt collection.", ep.mediaId, ep.season, ep.episode)
                val _ = userMovieRepository.updateUserEpisode(ep.copy(inCollection = true))
            } else if (ext == null && ep.inCollection) {
                collectionToPush.add(
                    ExternalCollectionItem(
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

    private suspend fun importMissingCollectionMovies(
        userId: Uuid,
        localMovies: List<UserMovieItem>,
        externalCollection: List<ExternalCollectionItem>
    ) {
        externalCollection.filter { it.mediaType == MediaType.MOVIE }.forEach { extCollection ->
            val exists = localMovies.any {
                it.mediaId == extCollection.tmdbId.toString() && it.mediaType == MediaType.MOVIE
            }
            if (!exists) {
                logger.info("Importing external collection item {}", extCollection.tmdbId)
                val _ = userMovieRepository.updateUserMovie(
                    UserMovieItem(
                        id = Uuid.random(),
                        userId = userId,
                        catalogId = "tmdb",
                        mediaId = extCollection.tmdbId.toString(),
                        mediaType = MediaType.MOVIE,
                        status = MediaStatus.NONE,
                        inCollection = true,
                        progressSeconds = 0L,
                        durationSeconds = 0L,
                        lastWatchedAt = extCollection.addedAt
                    )
                )
            }
        }
    }
}
