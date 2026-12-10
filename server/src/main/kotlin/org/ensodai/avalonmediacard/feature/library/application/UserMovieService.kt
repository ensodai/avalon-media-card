package org.ensodai.avalonmediacard.feature.library.application

import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.auth.ExternalShowProgressProvider
import org.ensodai.avalonmediacard.auth.OAuthProvider
import org.ensodai.avalonmediacard.auth.WatchedProgress
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.IntegrationService
import org.ensodai.avalonmediacard.contract.model.MediaCatalog
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.UserEpisodeItem
import org.ensodai.avalonmediacard.contract.model.UserMovieItem
import org.ensodai.avalonmediacard.coroutines.AppDispatchers
import org.ensodai.avalonmediacard.coroutines.BackgroundWorkerSupervisor
import org.ensodai.avalonmediacard.feature.library.infrastructure.UserMovieRepository
import org.ensodai.avalonmediacard.feature.library.infrastructure.addToSyncQueue
import org.ensodai.avalonmediacard.feature.library.infrastructure.getCachedShowWatchedProgress
import org.ensodai.avalonmediacard.feature.library.infrastructure.saveCachedShowWatchedProgress
import org.ensodai.avalonmediacard.feature.library.infrastructure.updateSyncStatus
import org.ensodai.avalonmediacard.repository.UserExternalAuthRepository
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory

private const val WATCHED_PROGRESS_CACHE_MINUTES = 5

@Single
class UserMovieService(
    private val userMovieRepository: UserMovieRepository,
    private val userExternalAuthRepository: UserExternalAuthRepository,
    private val oauthProviders: List<OAuthProvider>,
    private val progressProviders: List<ExternalShowProgressProvider>,
    private val mediaCatalog: MediaCatalog,
    private val supervisor: BackgroundWorkerSupervisor,
    private val appDispatchers: AppDispatchers
) {
    private val logger = LoggerFactory.getLogger(UserMovieService::class.java)

    private val traktSyncProvider: ExternalShowProgressProvider?
        get() = progressProviders.find { it.serviceName.equals("trakt", ignoreCase = true) }

    suspend fun getShowWatchedProgress(userId: Uuid, showTmdbId: Int): WatchedProgress? {
        val cached = userMovieRepository.getCachedShowWatchedProgress(userId, showTmdbId)
        val now = Clock.System.now()
        val needsUpdate = cached == null || (now - cached.updatedAt) >= WATCHED_PROGRESS_CACHE_MINUTES.minutes
        if (needsUpdate) {
            supervisor.scope.launch(appDispatchers.pluginIo) {
                try {
                    val token = userExternalAuthRepository.getToken(userId, IntegrationService.TRAKT)?.accessToken
                    if (token != null) {
                        val progress = traktSyncProvider?.getShowWatchedProgress(token, showTmdbId)
                        userMovieRepository.saveCachedShowWatchedProgress(userId, showTmdbId, progress)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logger.warn("Failed to refresh show watched progress for show={}: {}", showTmdbId, e.message)
                }
            }
        }
        return cached?.progress
    }

    suspend fun getUserMovies(userId: Uuid): List<UserMovieItem> = userMovieRepository.getUserMovies(userId)

    suspend fun getUserEpisodes(userId: Uuid, mediaId: String): List<UserEpisodeItem> =
        userMovieRepository.getUserEpisodes(userId, mediaId)

    suspend fun deleteUserMovie(userId: Uuid, mediaId: String): Boolean =
        userMovieRepository.deleteUserMovie(userId, mediaId)

    suspend fun updateUserMovie(item: UserMovieItem): Boolean {
        val saved = userMovieRepository.updateUserMovie(item)
        if (!saved) return false

        enqueueBackgroundMetadataPrefetch(item)
        enqueueMovieSyncActionsSafe(
            oauthProviders = oauthProviders,
            userExternalAuthRepository = userExternalAuthRepository,
            userMovieRepository = userMovieRepository,
            item = item,
            logger = logger
        )
        return true
    }

    private fun enqueueBackgroundMetadataPrefetch(item: UserMovieItem) {
        supervisor.scope.launch(appDispatchers.pluginIo) {
            try {
                val entityType = if (item.mediaType == MediaType.MOVIE) EntityType.MOVIE else EntityType.TV
                val provider =
                    if (item.catalogId == "tmdb") MediaProvider.Tmdb else MediaProvider.Custom(item.catalogId)
                mediaCatalog.getMediaDetails(MediaKey(provider, entityType, item.mediaId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.debug("Background metadata prefetch failed for mediaId={}: {}", item.mediaId, e.message)
            }
        }
    }

    suspend fun updateUserEpisode(item: UserEpisodeItem): Boolean {
        val saved = userMovieRepository.updateUserEpisode(item)
        if (!saved) return false

        enqueueEpisodeSyncActionsSafe(
            oauthProviders = oauthProviders,
            userExternalAuthRepository = userExternalAuthRepository,
            userMovieRepository = userMovieRepository,
            item = item,
            logger = logger
        )
        return true
    }

    suspend fun setRating(userId: Uuid, mediaId: String, rating: Int) {
        val existing = userMovieRepository.getUserMovies(userId).firstOrNull { it.mediaId == mediaId }
        val now = Clock.System.now()
        val item = existing?.copy(userRating = rating, lastWatchedAt = now)
            ?: UserMovieItem(
                id = Uuid.random(),
                userId = userId,
                catalogId = "",
                mediaId = mediaId,
                mediaType = MediaType.MOVIE,
                status = MediaStatus.NONE,
                userRating = rating,
                lastWatchedAt = now
            )
        updateUserMovie(item)
    }

    suspend fun setStatus(userId: Uuid, mediaId: String, status: MediaStatus) {
        val existing = userMovieRepository.getUserMovies(userId).firstOrNull { it.mediaId == mediaId }
        val now = Clock.System.now()
        val item = existing?.copy(status = status, lastWatchedAt = now)
            ?: UserMovieItem(
                id = Uuid.random(),
                userId = userId,
                catalogId = "",
                mediaId = mediaId,
                mediaType = MediaType.MOVIE,
                status = status,
                lastWatchedAt = now
            )
        updateUserMovie(item)
    }

    suspend fun setInCollection(userId: Uuid, mediaId: String, inCollection: Boolean) {
        val existing = userMovieRepository.getUserMovies(userId).firstOrNull { it.mediaId == mediaId }
        val now = Clock.System.now()
        val item = existing?.copy(inCollection = inCollection, lastWatchedAt = now)
            ?: UserMovieItem(
                id = Uuid.random(),
                userId = userId,
                catalogId = "tmdb",
                mediaId = mediaId,
                mediaType = MediaType.MOVIE,
                status = MediaStatus.NONE,
                userRating = null,
                progressSeconds = 0,
                durationSeconds = 0,
                inCollection = inCollection,
                lastWatchedAt = now
            )
        updateUserMovie(item)
    }
}
