package org.ensodai.avalonmediacard.feature.library.infrastructure

import kotlin.time.Instant
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.auth.WatchedProgress
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.sync.SyncServiceStatus
import org.ensodai.avalonmediacard.contract.sync.SyncStatus
import org.ensodai.avalonmediacard.contract.sync.UserMediaSyncQueueItem
import org.ensodai.avalonmediacard.feature.library.infrastructure.store.SyncTargetKey

suspend fun UserMovieRepository.addToSyncQueue(item: UserMediaSyncQueueItem): Boolean =
    syncQueueStore.addToSyncQueue(item)

suspend fun UserMovieRepository.getPendingSyncItems(): List<UserMediaSyncQueueItem> =
    syncQueueStore.getPendingSyncItems()

suspend fun UserMovieRepository.updateSyncItemStatus(
    id: Uuid,
    status: SyncStatus,
    attempts: Int,
    lastAttemptAt: Instant?
): Boolean = syncQueueStore.updateSyncItemStatus(id, status, attempts, lastAttemptAt)

suspend fun UserMovieRepository.getSyncStatuses(userId: Uuid, mediaId: String): List<SyncServiceStatus> =
    syncQueueStore.getSyncStatuses(userId, mediaId)

suspend fun UserMovieRepository.updateSyncStatus(
    userId: Uuid,
    mediaId: String,
    mediaType: MediaType,
    service: String,
    status: SyncStatus,
    lastSyncedAt: Instant? = null,
    errorMessage: String? = null
): Boolean = syncQueueStore.updateSyncStatus(
    target = SyncTargetKey(userId, mediaId, mediaType, service),
    status = status,
    lastSyncedAt = lastSyncedAt,
    errorMessage = errorMessage
)

suspend fun UserMovieRepository.getCachedShowWatchedProgress(userId: Uuid, showTmdbId: Int): CachedShowProgress? =
    episodeProgressStore.getCachedShowWatchedProgress(userId, showTmdbId)

suspend fun UserMovieRepository.saveCachedShowWatchedProgress(
    userId: Uuid,
    showTmdbId: Int,
    progress: WatchedProgress?
) = episodeProgressStore.saveCachedShowWatchedProgress(userId, showTmdbId, progress)
