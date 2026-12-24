@file:Suppress("DEPRECATION")

package org.ensodai.avalonmediacard.feature.sync.application

import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.ensodai.avalonmediacard.auth.ExternalDataSyncProvider
import org.ensodai.avalonmediacard.auth.SyncMediaTarget
import org.ensodai.avalonmediacard.auth.SyncProgress
import org.ensodai.avalonmediacard.auth.OAuthProvider
import org.ensodai.avalonmediacard.contract.model.IntegrationService
import org.ensodai.avalonmediacard.contract.sync.SyncStatus
import org.ensodai.avalonmediacard.contract.sync.UserMediaSyncQueueItem
import org.ensodai.avalonmediacard.coroutines.AppDispatchers
import org.ensodai.avalonmediacard.coroutines.BackgroundWorkerSupervisor
import org.ensodai.avalonmediacard.feature.library.infrastructure.UserMovieRepository
import org.ensodai.avalonmediacard.feature.library.infrastructure.getPendingSyncItems
import org.ensodai.avalonmediacard.feature.library.infrastructure.store.SyncTargetKey
import org.ensodai.avalonmediacard.feature.library.infrastructure.updateSyncItemStatus
import org.ensodai.avalonmediacard.feature.library.infrastructure.updateSyncStatus
import org.ensodai.avalonmediacard.repository.UserExternalAuthRepository
import org.slf4j.LoggerFactory


private const val MAX_SYNC_ATTEMPTS = 5

@Deprecated("Unused Trakt background sync worker; disabled and excluded from Koin DI.")
class SyncWorker(
    private val userMovieRepository: UserMovieRepository,
    private val userExternalAuthRepository: UserExternalAuthRepository,
    private val oauthProviders: List<OAuthProvider>,
    private val syncProviders: List<ExternalDataSyncProvider>,
    private val supervisor: BackgroundWorkerSupervisor,
    private val appDispatchers: AppDispatchers
) {
    private val logger = LoggerFactory.getLogger(SyncWorker::class.java)
    private var job: Job? = null

    fun start() {
        if (job != null) return
        logger.info("Starting SyncWorker background loop...")
        job = supervisor.launchWorker("SyncWorker", appDispatchers.pluginIo) {
            while (isActive) {
                try {
                    processQueue()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logger.error("Error in sync queue processing loop", e)
                }
                delay(30_000.milliseconds) // Запуск каждые 30 секунд
            }
        }
    }

    fun stop() {
        logger.info("Stopping SyncWorker...")
        job?.cancel()
        job = null
    }

    private suspend fun processQueue() {
        val pendingItems = userMovieRepository.getPendingSyncItems()
        if (pendingItems.isEmpty()) return

        logger.info("Found ${pendingItems.size} pending items in sync queue.")
        for (item in pendingItems) {
            processQueueEntry(item)
        }
    }

    private suspend fun processQueueEntry(item: UserMediaSyncQueueItem) {
        try {
            val success = processSyncItem(item)
            val now = Clock.System.now()
            if (success) {
                recordQueueSuccess(item, now)
            } else {
                val nextAttempts = item.attempts + 1
                if (nextAttempts >= MAX_SYNC_ATTEMPTS) {
                    logger.warn(
                        "Sync queue item ${item.id} exceeded maximum attempts ($MAX_SYNC_ATTEMPTS). Setting to FAILED."
                    )
                }
                recordQueueFailure(item, nextAttempts, now, "Failed after $nextAttempts attempts.")
            }
        } catch (e: Exception) {
            logger.error("Exception processing sync queue item ${item.id}", e)
            recordQueueFailure(item, item.attempts + 1, Clock.System.now(), e.message ?: "Unknown error")
        }
    }

    private suspend fun recordQueueSuccess(item: UserMediaSyncQueueItem, now: kotlin.time.Instant) {
        logger.info("Successfully synced queue item ${item.id}")
        val _ = userMovieRepository.updateSyncItemStatus(item.id, SyncStatus.SUCCESS, item.attempts + 1, now)
        val _ = userMovieRepository.updateSyncStatus(
            target = SyncTargetKey(item.userId, item.mediaId, item.mediaType, item.service),
            status = SyncStatus.SUCCESS,
            lastSyncedAt = now
        )
    }

    private suspend fun recordQueueFailure(
        item: UserMediaSyncQueueItem,
        attempts: Int,
        now: kotlin.time.Instant,
        errorMessage: String
    ) {
        val _ = userMovieRepository.updateSyncItemStatus(item.id, SyncStatus.FAILED, attempts, now)
        val _ = userMovieRepository.updateSyncStatus(
            target = SyncTargetKey(item.userId, item.mediaId, item.mediaType, item.service),
            status = SyncStatus.FAILED,
            lastSyncedAt = now,
            errorMessage = errorMessage
        )
    }

    private suspend fun processSyncItem(item: UserMediaSyncQueueItem): Boolean {
        val oauthProvider = oauthProviders.find { it.serviceName.equals(item.service, ignoreCase = true) }
        val syncProvider = syncProviders.find { it.serviceName.equals(item.service, ignoreCase = true) }
        val service = oauthProvider?.let { IntegrationService.fromId(it.serviceName) ?: IntegrationService.TRAKT }
        val auth = service?.let { userExternalAuthRepository.getToken(item.userId, it) }
        val accessToken = if (oauthProvider != null && syncProvider != null && auth != null) {
            getOrRefreshAccessToken(oauthProvider, auth)
        } else {
            logger.warn("Missing provider or credentials for service ${item.service} and user ${item.userId}")
            null
        }
        if (accessToken == null || syncProvider == null) return false

        return syncProvider.syncMediaItem(
            accessToken = accessToken,
            action = item.action,
            target = SyncMediaTarget(
                mediaType = item.mediaType,
                mediaId = item.mediaId,
                season = item.season,
                episode = item.episode
            ),
            progress = SyncProgress(
                progressSeconds = item.progressSeconds,
                durationSeconds = item.durationSeconds
            ),
            rating = item.rating
        )
    }

    private suspend fun getOrRefreshAccessToken(
        provider: OAuthProvider,
        auth: org.ensodai.avalonmediacard.repository.UserExternalAuth
    ): String? {
        val now = Clock.System.now()
        val expiresIn = auth.expiresIn ?: 0L
        val expiryTime = auth.updatedAt.plus(expiresIn.seconds)

        // Если токен истекает менее чем через 1 день (86400 секунд), то обновляем его
        val threshold = now.plus(86400.seconds)
        if (expiryTime < threshold && auth.refreshToken != null) {
            logger.info(
                "Token is expiring soon for user ${auth.userId} on service ${provider.serviceName}. Refreshing..."
            )
            return try {
                val tokenResponse = provider.refreshToken(auth.refreshToken)
                val _ = userExternalAuthRepository.saveToken(
                    userId = auth.userId,
                    service = IntegrationService.fromId(provider.serviceName) ?: IntegrationService.TRAKT,
                    accessToken = tokenResponse.accessToken,
                    refreshToken = tokenResponse.refreshToken,
                    expiresIn = tokenResponse.expiresIn
                )
                logger.info("Successfully refreshed token for user ${auth.userId} on service ${provider.serviceName}")
                tokenResponse.accessToken
            } catch (e: Exception) {
                logger.error("Failed to refresh token for user ${auth.userId} on service ${provider.serviceName}", e)
                // Если не получилось обновить, пробуем использовать старый (вдруг еще работает)
                auth.accessToken
            }
        }
        return auth.accessToken
    }
}
