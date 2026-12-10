package org.ensodai.avalonmediacard.feature.library.infrastructure

import kotlin.time.Instant
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.flow
import org.ensodai.avalonmediacard.auth.WatchedProgress
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.UserEpisodeItem
import org.ensodai.avalonmediacard.contract.model.UserMediaFilter
import org.ensodai.avalonmediacard.contract.model.UserMovieItem
import org.ensodai.avalonmediacard.contract.plugins.UserMovieProvider
import org.ensodai.avalonmediacard.contract.sync.SyncServiceStatus
import org.ensodai.avalonmediacard.contract.sync.SyncStatus
import org.ensodai.avalonmediacard.contract.sync.UserMediaSyncQueueItem
import org.ensodai.avalonmediacard.database.MediaTable
import org.ensodai.avalonmediacard.database.UserMovieTable
import org.ensodai.avalonmediacard.database.dbReadQuery
import org.ensodai.avalonmediacard.feature.library.infrastructure.store.SyncTargetKey
import org.ensodai.avalonmediacard.feature.library.infrastructure.store.UserEpisodeProgressStore
import org.ensodai.avalonmediacard.feature.library.infrastructure.store.UserMediaFilterStore
import org.ensodai.avalonmediacard.feature.library.infrastructure.store.UserSyncQueueStore
import org.ensodai.avalonmediacard.feature.library.infrastructure.store.dbWriteBoolean
import org.ensodai.avalonmediacard.feature.library.infrastructure.store.findInternalMediaId
import org.ensodai.avalonmediacard.feature.library.infrastructure.store.toUserMovieItem
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory


sealed class UserMovieEvent {
    object Changed : UserMovieEvent()
}

data class CachedShowProgress(
    val progress: WatchedProgress,
    val updatedAt: Instant
)

/**
 * Фасад репозитория пользовательской библиотеки: делегирует фильтрацию, прогресс серий
 * и очередь синхронизации специализированным store-классам.
 */
@Single
class UserMovieRepository : UserMovieProvider {

    private val logger = LoggerFactory.getLogger(UserMovieRepository::class.java)
    private val _updates = MutableSharedFlow<UserMovieEvent>(extraBufferCapacity = UPDATES_BUFFER_CAPACITY)
    val updates = _updates.asSharedFlow()

    private val filterStore = UserMediaFilterStore()
    private val episodeProgressStore = UserEpisodeProgressStore(::notifyUpdate)
    private val syncQueueStore = UserSyncQueueStore(::notifyUpdate)

    override suspend fun getUserMovies(userId: Uuid): List<UserMovieItem> = dbReadQuery {
        (UserMovieTable innerJoin MediaTable)
            .selectAll()
            .where { UserMovieTable.userId eq userId }
            .orderBy(UserMovieTable.lastWatchedAt to SortOrder.DESC)
            .map { row -> row.toUserMovieItem() }
    }

    override fun observeUserMovies(userId: Uuid): Flow<List<UserMovieItem>> = flow {
        emit(getUserMovies(userId))
        updates.collect { emit(getUserMovies(userId)) }
    }

    override fun observeUserMediaKeys(userId: Uuid, filter: UserMediaFilter): Flow<List<MediaKey>> = flow {
        emit(getUserMediaKeys(userId, filter))
        updates.collect { emit(getUserMediaKeys(userId, filter)) }
    }

    override suspend fun getUserMediaKeys(userId: Uuid, filter: UserMediaFilter): List<MediaKey> =
        filterStore.getUserMediaKeys(userId, filter)

    override suspend fun updateUserMovie(item: UserMovieItem): Boolean {
        val updated = dbWriteBoolean(logger, "updateUserMovie(${item.mediaId})") {
            MediaTable.insertIgnore {
                it[id] = Uuid.random()
                it[catalogId] = item.catalogId.ifEmpty { DEFAULT_CATALOG_ID }
                it[externalId] = item.mediaId
                it[mediaType] = if (item.mediaType.name.equals("MOVIE", ignoreCase = true)) "movie" else "tv"
            }

            val internalMediaId = findInternalMediaId(item.mediaId) ?: return@dbWriteBoolean false
            val condition = (UserMovieTable.userId eq item.userId) and
                (UserMovieTable.mediaId eq internalMediaId) and
                (UserMovieTable.mediaType eq item.mediaType)

            if (UserMovieTable.selectAll().where { condition }.any()) {
                UserMovieTable.update({ condition }) { applyUserMovieFields(it, item) }
            } else {
                UserMovieTable.insert {
                    it[id] = Uuid.random()
                    it[userId] = item.userId
                    it[mediaId] = internalMediaId
                    it[mediaType] = item.mediaType
                    applyUserMovieFields(it, item)
                }
            }
            true
        }
        if (updated) notifyUpdate()
        return updated
    }

    override suspend fun deleteUserMovie(userId: Uuid, mediaId: String): Boolean {
        val deleted = dbWriteBoolean(logger, "deleteUserMovie($mediaId)") {
            val internalMediaId = findInternalMediaId(mediaId) ?: return@dbWriteBoolean false
            UserMovieTable.deleteWhere {
                (UserMovieTable.userId eq userId) and (UserMovieTable.mediaId eq internalMediaId)
            } > 0
        }
        if (deleted) notifyUpdate()
        return deleted
    }

    override suspend fun getUserEpisodes(userId: Uuid, mediaId: String): List<UserEpisodeItem> =
        episodeProgressStore.getUserEpisodes(userId, mediaId)

    override suspend fun updateUserEpisode(item: UserEpisodeItem): Boolean =
        episodeProgressStore.updateUserEpisode(item)

    suspend fun addToSyncQueue(item: UserMediaSyncQueueItem): Boolean =
        syncQueueStore.addToSyncQueue(item)

    suspend fun getPendingSyncItems(): List<UserMediaSyncQueueItem> =
        syncQueueStore.getPendingSyncItems()

    suspend fun updateSyncItemStatus(
        id: Uuid,
        status: SyncStatus,
        attempts: Int,
        lastAttemptAt: Instant?
    ): Boolean = syncQueueStore.updateSyncItemStatus(id, status, attempts, lastAttemptAt)

    suspend fun getSyncStatuses(userId: Uuid, mediaId: String): List<SyncServiceStatus> =
        syncQueueStore.getSyncStatuses(userId, mediaId)

    suspend fun updateSyncStatus(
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

    suspend fun getCachedShowWatchedProgress(userId: Uuid, showTmdbId: Int): CachedShowProgress? =
        episodeProgressStore.getCachedShowWatchedProgress(userId, showTmdbId)

    suspend fun saveCachedShowWatchedProgress(
        userId: Uuid,
        showTmdbId: Int,
        progress: WatchedProgress?
    ) = episodeProgressStore.saveCachedShowWatchedProgress(userId, showTmdbId, progress)

    override suspend fun notifyUpdate() {
        _updates.emit(UserMovieEvent.Changed)
    }

    private companion object {
        const val UPDATES_BUFFER_CAPACITY = 64
        const val DEFAULT_CATALOG_ID = "tmdb"
    }
}

private fun applyUserMovieFields(
    statement: UpdateBuilder<*>,
    item: UserMovieItem
) {
    statement[UserMovieTable.status] = item.status
    statement[UserMovieTable.userRating] = item.userRating
    statement[UserMovieTable.progressSeconds] = item.progressSeconds
    statement[UserMovieTable.durationSeconds] = item.durationSeconds
    statement[UserMovieTable.inCollection] = item.inCollection
    statement[UserMovieTable.lastWatchedAt] = item.lastWatchedAt
    statement[UserMovieTable.lastSourceProviderId] = item.lastSourceProviderId
    statement[UserMovieTable.lastSourceId] = item.lastSourceId
    statement[UserMovieTable.lastSourcePayload] = item.lastSourcePayload
}
