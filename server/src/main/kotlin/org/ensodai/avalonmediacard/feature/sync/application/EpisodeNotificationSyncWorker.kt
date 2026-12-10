package org.ensodai.avalonmediacard.feature.sync.application

import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaCatalog
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.UserMovieItem
import org.ensodai.avalonmediacard.coroutines.AppDispatchers
import org.ensodai.avalonmediacard.coroutines.BackgroundWorkerSupervisor
import org.ensodai.avalonmediacard.feature.library.infrastructure.UserEpisodeNotificationRepository
import org.ensodai.avalonmediacard.feature.library.infrastructure.UserEpisodeRepository
import org.ensodai.avalonmediacard.feature.library.infrastructure.UserMovieRepository
import org.ensodai.avalonmediacard.feature.library.infrastructure.getOrCreateMediaId
import org.ensodai.avalonmediacard.feature.library.infrastructure.saveMovieNotification
import org.ensodai.avalonmediacard.feature.library.infrastructure.saveNotification
import org.ensodai.avalonmediacard.repository.UserRepository
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory

private const val INITIAL_SYNC_DELAY_MS = 10_000L
private const val SYNC_INTERVAL_HOURS = 3
private const val LOOKBACK_DAYS = 30
private const val PLANNED_CUTOFF_DAYS = 3
private const val LATEST_SEASONS_TO_CHECK = 2

@Single
class EpisodeNotificationSyncWorker(
    private val userMovieRepository: UserMovieRepository,
    private val userEpisodeRepository: UserEpisodeRepository,
    private val userRepository: UserRepository,
    private val catalog: MediaCatalog,
    private val notificationRepository: UserEpisodeNotificationRepository,
    private val supervisor: BackgroundWorkerSupervisor,
    private val appDispatchers: AppDispatchers
) {
    private val logger = LoggerFactory.getLogger(EpisodeNotificationSyncWorker::class.java)
    private var job: Job? = null

    fun start() {
        if (job != null) return
        logger.info("Starting EpisodeNotificationSyncWorker loop...")
        job = supervisor.launchWorker("EpisodeNotificationSyncWorker", appDispatchers.pluginIo) {
            delay(INITIAL_SYNC_DELAY_MS.milliseconds)
            while (isActive) {
                try {
                    syncAllUsers()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logger.error("Error in EpisodeNotificationSyncWorker loop", e)
                }
                delay(SYNC_INTERVAL_HOURS.hours)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    suspend fun syncUser(userId: Uuid) {
        try {
            val userMovies = userMovieRepository.getUserMovies(userId)
            val allShows = userMovies.filter {
                (it.status == MediaStatus.WATCHING || it.status == MediaStatus.PLANNED) &&
                    it.mediaType == MediaType.TV
            }
            val plannedMovies = userMovies.filter {
                it.status == MediaStatus.PLANNED && it.mediaType == MediaType.MOVIE
            }
            if (allShows.isEmpty() && plannedMovies.isEmpty()) return

            val now = Clock.System.now()
            val todayStr = now.toString().substringBefore("T")
            val thirtyDaysAgoStr = (now - LOOKBACK_DAYS.days).toString().substringBefore("T")

            syncShowsForUser(userId, allShows, now, todayStr, thirtyDaysAgoStr)
            syncPlannedMoviesForUser(userId, plannedMovies, now, todayStr)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.error("Failed to sync notifications for user $userId", e)
        }
    }

    private suspend fun syncShowsForUser(
        userId: Uuid,
        shows: List<UserMovieItem>,
        now: Instant,
        todayStr: String,
        thirtyDaysAgoStr: String
    ) {
        for (show in shows) {
            val mediaKey = MediaKey(MediaProvider.Tmdb, EntityType.TV, show.mediaId)
            val catalogId = show.catalogId.ifEmpty { "tmdb" }
            val internalMediaId = notificationRepository.getOrCreateMediaId(catalogId, show.mediaId, "tv")
            val mediaDetails = suspendRunCatching {
                catalog.getMediaDetails(mediaKey, requireSeasons = true, requireVideos = false, language = "ru")
            }.getOrNull() ?: continue

            val watchedMap = userEpisodeRepository.getEpisodesProgress(userId, show.mediaId, catalogId)
                .associate { "${it.season}_${it.episode}" to it.isWatched }
            val minDateStr = computeShowMinDate(show, now, thirtyDaysAgoStr)
            val latestSeasons = mediaDetails.seasons
                .filter { it.seasonNumber > 0 }
                .sortedByDescending { it.seasonNumber }
                .take(LATEST_SEASONS_TO_CHECK)

            for (seasonSummary in latestSeasons) {
                syncSeasonEpisodes(
                    userId = userId,
                    mediaKey = mediaKey,
                    internalMediaId = internalMediaId,
                    seasonNumber = seasonSummary.seasonNumber,
                    minDateStr = minDateStr,
                    todayStr = todayStr,
                    watchedMap = watchedMap
                )
            }
        }
    }

    private fun computeShowMinDate(show: UserMovieItem, now: Instant, thirtyDaysAgoStr: String): String {
        val addedAt = if (show.createdAt != Instant.DISTANT_PAST) show.createdAt else now
        val cutoffDateStr = (addedAt - PLANNED_CUTOFF_DAYS.days).toString().substringBefore("T")
        return if (show.status == MediaStatus.PLANNED) maxOf(thirtyDaysAgoStr, cutoffDateStr) else thirtyDaysAgoStr
    }

    @Suppress("LongParameterList")
    private suspend fun syncSeasonEpisodes(
        userId: Uuid,
        mediaKey: MediaKey,
        internalMediaId: Uuid,
        seasonNumber: Int,
        minDateStr: String,
        todayStr: String,
        watchedMap: Map<String, Boolean>
    ) {
        val episodes = suspendRunCatching {
            catalog.getSeasonDetails(mediaKey, seasonNumber, language = "ru")
        }.getOrNull().orEmpty()

        for (ep in episodes) {
            val airDate = ep.airDate ?: continue
            val isWatched = watchedMap["${seasonNumber}_${ep.episodeNumber}"] == true
            val inWindow = airDate >= minDateStr && airDate <= todayStr
            if (inWindow && !isWatched) {
                notificationRepository.saveNotification(
                    userId = userId,
                    mediaId = internalMediaId,
                    seasonNumber = seasonNumber,
                    episodeNumber = ep.episodeNumber,
                    airDate = airDate
                )
            }
        }
    }

    private suspend fun syncPlannedMoviesForUser(
        userId: Uuid,
        plannedMovies: List<UserMovieItem>,
        now: Instant,
        todayStr: String
    ) {
        for (movie in plannedMovies) {
            syncSinglePlannedMovie(userId, movie, now, todayStr)
        }
    }

    private suspend fun syncSinglePlannedMovie(
        userId: Uuid,
        movie: UserMovieItem,
        now: Instant,
        todayStr: String
    ) {
        val catalogId = movie.catalogId.ifEmpty { "tmdb" }
        val internalMediaId = notificationRepository.getOrCreateMediaId(catalogId, movie.mediaId, "movie")
        val mediaKey = MediaKey(MediaProvider.Tmdb, EntityType.MOVIE, movie.mediaId)
        val mediaDetails = suspendRunCatching {
            catalog.getMediaDetails(mediaKey, requireSeasons = false, requireVideos = false, language = "ru")
        }.getOrNull() ?: return

        val releaseDate = mediaDetails.releaseDate?.takeIf { it.isNotBlank() } ?: return
        val addedAt = if (movie.createdAt != Instant.DISTANT_PAST) movie.createdAt else now
        val cutoffDateStr = (addedAt - PLANNED_CUTOFF_DAYS.days).toString().substringBefore("T")
        if (releaseDate <= todayStr && releaseDate >= cutoffDateStr) {
            notificationRepository.saveMovieNotification(userId, internalMediaId, releaseDate)
        }
    }

    private suspend fun syncAllUsers() {
        for (user in userRepository.getAllUsers()) {
            syncUser(user.id.value)
        }
    }
}
