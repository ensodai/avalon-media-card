@file:Suppress("DEPRECATION")

package org.ensodai.avalonmediacard.feature.library.application

import kotlin.time.Clock
import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import org.ensodai.avalonmediacard.auth.OAuthProvider
import org.ensodai.avalonmediacard.contract.model.IntegrationService
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.UserEpisodeItem
import org.ensodai.avalonmediacard.contract.model.UserMovieItem
import org.ensodai.avalonmediacard.contract.sync.SyncAction
import org.ensodai.avalonmediacard.contract.sync.SyncStatus
import org.ensodai.avalonmediacard.contract.sync.UserMediaSyncQueueItem
import org.ensodai.avalonmediacard.feature.library.infrastructure.UserMovieRepository
import org.ensodai.avalonmediacard.feature.library.infrastructure.addToSyncQueue
import org.ensodai.avalonmediacard.feature.library.infrastructure.store.SyncTargetKey
import org.ensodai.avalonmediacard.feature.library.infrastructure.updateSyncStatus
import org.ensodai.avalonmediacard.repository.UserExternalAuthRepository
import org.slf4j.Logger

internal suspend fun enqueueActionsForConfiguredProviders(
    oauthProviders: List<OAuthProvider>,
    userExternalAuthRepository: UserExternalAuthRepository,
    userMovieRepository: UserMovieRepository,
    request: SyncEnqueueRequest,
    logger: Logger
) {
    val now = Clock.System.now()
    for (provider in oauthProviders) {
        val serviceName = provider.serviceName
        val service = IntegrationService.fromId(serviceName) ?: IntegrationService.TRAKT
        if (userExternalAuthRepository.getToken(request.userId, service) == null) continue

        request.actions.forEach { act ->
            val queueItem = UserMediaSyncQueueItem(
                id = Uuid.random(),
                userId = request.userId,
                mediaType = request.mediaType,
                mediaId = request.mediaId,
                service = serviceName,
                action = act,
                progressSeconds = request.progressSeconds,
                durationSeconds = request.durationSeconds,
                rating = request.rating,
                season = request.season,
                episode = request.episode,
                status = SyncStatus.PENDING,
                createdAt = now,
                updatedAt = now
            )
            val _ = userMovieRepository.addToSyncQueue(queueItem)
            val _ = userMovieRepository.updateSyncStatus(
                target = SyncTargetKey(request.userId, request.mediaId, request.mediaType, serviceName),
                status = SyncStatus.PENDING
            )
        }
    }
    logger.debug("Enqueued {} sync actions for mediaId={}", request.actions.size, request.mediaId)
}

internal suspend fun enqueueMovieSyncActionsSafe(
    oauthProviders: List<OAuthProvider>,
    userExternalAuthRepository: UserExternalAuthRepository,
    userMovieRepository: UserMovieRepository,
    item: UserMovieItem,
    logger: Logger
) {
    try {
        val actions = buildList {
            when {
                item.status == org.ensodai.avalonmediacard.contract.model.MediaStatus.COMPLETED -> add(SyncAction.WATCH)
                item.progressSeconds > 0 && item.durationSeconds > 0 -> add(SyncAction.PROGRESS)
            }
            if ((item.userRating ?: 0) > 0) add(SyncAction.RATE)
            add(if (item.inCollection) SyncAction.COLLECT else SyncAction.UNCOLLECT)
        }
        enqueueActionsForConfiguredProviders(
            oauthProviders = oauthProviders,
            userExternalAuthRepository = userExternalAuthRepository,
            userMovieRepository = userMovieRepository,
            request = SyncEnqueueRequest(
                userId = item.userId,
                mediaType = item.mediaType,
                mediaId = item.mediaId,
                progressSeconds = item.progressSeconds,
                durationSeconds = item.durationSeconds,
                rating = item.userRating,
                actions = actions
            ),
            logger = logger
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logger.warn("Failed to enqueue movie sync actions for mediaId={}: {}", item.mediaId, e.message)
    }
}

internal suspend fun enqueueEpisodeSyncActionsSafe(
    oauthProviders: List<OAuthProvider>,
    userExternalAuthRepository: UserExternalAuthRepository,
    userMovieRepository: UserMovieRepository,
    item: UserEpisodeItem,
    logger: Logger
) {
    try {
        val actions = buildList {
            when {
                item.isWatched -> add(SyncAction.WATCH)
                item.progressSeconds > 0 && item.durationSeconds > 0 -> add(SyncAction.PROGRESS)
            }
            add(if (item.inCollection) SyncAction.COLLECT else SyncAction.UNCOLLECT)
        }
        enqueueActionsForConfiguredProviders(
            oauthProviders = oauthProviders,
            userExternalAuthRepository = userExternalAuthRepository,
            userMovieRepository = userMovieRepository,
            request = SyncEnqueueRequest(
                userId = item.userId,
                mediaType = MediaType.TV,
                mediaId = item.mediaId,
                progressSeconds = item.progressSeconds,
                durationSeconds = item.durationSeconds,
                season = item.season,
                episode = item.episode,
                actions = actions
            ),
            logger = logger
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logger.warn("Failed to enqueue episode sync actions for mediaId={}: {}", item.mediaId, e.message)
    }
}

internal data class SyncEnqueueRequest(
    val userId: Uuid,
    val mediaType: MediaType,
    val mediaId: String,
    val progressSeconds: Long,
    val durationSeconds: Long,
    val rating: Int? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val actions: List<SyncAction>
)
