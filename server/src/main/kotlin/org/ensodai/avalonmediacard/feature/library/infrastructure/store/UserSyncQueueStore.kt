package org.ensodai.avalonmediacard.feature.library.infrastructure.store

import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.sync.SyncServiceStatus
import org.ensodai.avalonmediacard.contract.sync.SyncStatus
import org.ensodai.avalonmediacard.contract.sync.UserMediaSyncQueueItem
import org.ensodai.avalonmediacard.database.MediaEpisodeTable
import org.ensodai.avalonmediacard.database.MediaSeasonTable
import org.ensodai.avalonmediacard.database.MediaTable
import org.ensodai.avalonmediacard.database.UserMediaSyncQueueTable
import org.ensodai.avalonmediacard.database.UserMediaSyncStatusTable
import org.ensodai.avalonmediacard.database.dbReadQuery
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.slf4j.LoggerFactory


/**
 * Ключ цели внешней синхронизации медиа для [UserSyncQueueStore].
 */
internal data class SyncTargetKey(
    val userId: Uuid,
    val mediaId: String,
    val mediaType: MediaType,
    val service: String
)

/**
 * Хранилище очереди задач синхронизации и статусов внешней синхронизации по медиа.
 */
internal class UserSyncQueueStore(
    private val notifyChanged: suspend () -> Unit
) {
    private val logger = LoggerFactory.getLogger(UserSyncQueueStore::class.java)

    suspend fun addToSyncQueue(item: UserMediaSyncQueueItem): Boolean =
        dbWriteBoolean(logger, "addToSyncQueue(${item.mediaId})") {
            val internalMediaId = findInternalMediaId(item.mediaId) ?: return@dbWriteBoolean false
            val episodeId = findEpisodeId(internalMediaId, item.season, item.episode)

            UserMediaSyncQueueTable.insert {
                it[id] = item.id
                it[userId] = item.userId
                it[mediaType] = item.mediaType
                it[mediaId] = internalMediaId
                it[service] = item.service
                it[action] = item.action
                it[progressSeconds] = item.progressSeconds
                it[durationSeconds] = item.durationSeconds
                it[rating] = item.rating
                it[this.episodeId] = episodeId
                it[status] = item.status
                it[attempts] = item.attempts
                it[lastAttemptAt] = item.lastAttemptAt
            }
            true
        }

    suspend fun getPendingSyncItems(): List<UserMediaSyncQueueItem> = dbReadQuery {
        (UserMediaSyncQueueTable innerJoin MediaTable leftJoin MediaEpisodeTable leftJoin MediaSeasonTable)
            .selectAll()
            .where {
                (UserMediaSyncQueueTable.status eq SyncStatus.PENDING) or
                    (
                        (UserMediaSyncQueueTable.status eq SyncStatus.FAILED) and
                            (UserMediaSyncQueueTable.attempts less MAX_SYNC_ATTEMPTS)
                        )
            }
            .map(::toSyncQueueItem)
    }

    suspend fun updateSyncItemStatus(
        id: Uuid,
        status: SyncStatus,
        attempts: Int,
        lastAttemptAt: Instant?
    ): Boolean = dbWriteBoolean(logger, "updateSyncItemStatus($id)") {
        val rows = UserMediaSyncQueueTable.update({ UserMediaSyncQueueTable.id eq id }) {
            it[UserMediaSyncQueueTable.status] = status
            it[UserMediaSyncQueueTable.attempts] = attempts
            it[UserMediaSyncQueueTable.lastAttemptAt] = lastAttemptAt
            it[updatedAt] = Clock.System.now()
        }
        rows > 0
    }

    suspend fun getSyncStatuses(userId: Uuid, mediaId: String): List<SyncServiceStatus> = dbReadQuery {
        val internalMediaId = findInternalMediaId(mediaId) ?: return@dbReadQuery emptyList()

        UserMediaSyncStatusTable.selectAll()
            .where {
                (UserMediaSyncStatusTable.userId eq userId) and
                    (UserMediaSyncStatusTable.mediaId eq internalMediaId)
            }
            .map {
                SyncServiceStatus(
                    service = it[UserMediaSyncStatusTable.service],
                    status = it[UserMediaSyncStatusTable.status],
                    lastSyncedAt = it[UserMediaSyncStatusTable.lastSyncedAt],
                    errorMessage = it[UserMediaSyncStatusTable.errorMessage]
                )
            }
    }

    suspend fun updateSyncStatus(
        target: SyncTargetKey,
        status: SyncStatus,
        lastSyncedAt: Instant?,
        errorMessage: String?
    ): Boolean {
        val updated = dbWriteBoolean(logger, "updateSyncStatus(${target.mediaId})") {
            val internalMediaId = findInternalMediaId(target.mediaId) ?: return@dbWriteBoolean false
            val condition = (UserMediaSyncStatusTable.userId eq target.userId) and
                (UserMediaSyncStatusTable.mediaId eq internalMediaId) and
                (UserMediaSyncStatusTable.service eq target.service)

            if (UserMediaSyncStatusTable.selectAll().where { condition }.any()) {
                UserMediaSyncStatusTable.update({ condition }) {
                    it[UserMediaSyncStatusTable.status] = status
                    it[UserMediaSyncStatusTable.lastSyncedAt] = lastSyncedAt
                    it[UserMediaSyncStatusTable.errorMessage] = errorMessage
                    it[updatedAt] = Clock.System.now()
                }
            } else {
                UserMediaSyncStatusTable.insert {
                    it[id] = Uuid.random()
                    it[UserMediaSyncStatusTable.userId] = target.userId
                    it[UserMediaSyncStatusTable.mediaType] = target.mediaType
                    it[UserMediaSyncStatusTable.mediaId] = internalMediaId
                    it[UserMediaSyncStatusTable.service] = target.service
                    it[UserMediaSyncStatusTable.status] = status
                    it[UserMediaSyncStatusTable.lastSyncedAt] = lastSyncedAt
                    it[UserMediaSyncStatusTable.errorMessage] = errorMessage
                }
            }
            true
        }
        if (updated) {
            notifyChanged()
        }
        return updated
    }

    private fun findEpisodeId(internalMediaId: Uuid, seasonNumber: Int?, episodeNumber: Int?): Uuid? {
        if (seasonNumber == null || episodeNumber == null) return null
        return (MediaEpisodeTable innerJoin MediaSeasonTable)
            .selectAll()
            .where {
                (MediaSeasonTable.mediaId eq internalMediaId) and
                    (MediaSeasonTable.seasonNumber eq seasonNumber) and
                    (MediaEpisodeTable.episodeNumber eq episodeNumber)
            }
            .singleOrNull()
            ?.get(MediaEpisodeTable.id)
            ?.value
    }

    private fun toSyncQueueItem(row: ResultRow): UserMediaSyncQueueItem = UserMediaSyncQueueItem(
        id = row[UserMediaSyncQueueTable.id].value,
        userId = row[UserMediaSyncQueueTable.userId],
        mediaType = row[UserMediaSyncQueueTable.mediaType],
        mediaId = row[MediaTable.externalId],
        service = row[UserMediaSyncQueueTable.service],
        action = row[UserMediaSyncQueueTable.action],
        progressSeconds = row[UserMediaSyncQueueTable.progressSeconds],
        durationSeconds = row[UserMediaSyncQueueTable.durationSeconds],
        rating = row[UserMediaSyncQueueTable.rating],
        season = row.getOrNull(MediaSeasonTable.seasonNumber),
        episode = row.getOrNull(MediaEpisodeTable.episodeNumber),
        status = row[UserMediaSyncQueueTable.status],
        attempts = row[UserMediaSyncQueueTable.attempts],
        lastAttemptAt = row[UserMediaSyncQueueTable.lastAttemptAt],
        createdAt = row[UserMediaSyncQueueTable.createdAt],
        updatedAt = row[UserMediaSyncQueueTable.updatedAt]
    )

    private companion object {
        const val MAX_SYNC_ATTEMPTS = 5
    }
}
