package org.ensodai.avalonmediacard.feature.library.infrastructure

import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import org.ensodai.avalonmediacard.contract.plugins.EpisodeNotificationItemDto
import org.ensodai.avalonmediacard.contract.plugins.UserEpisodeNotificationProvider
import org.ensodai.avalonmediacard.database.MediaTable
import org.ensodai.avalonmediacard.database.UserEpisodeNotificationTable
import org.ensodai.avalonmediacard.database.dbQuery
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.koin.core.annotation.Single

private const val NOTIF_EVENTS_BUFFER_CAPACITY = 64

@Single
class UserEpisodeNotificationRepository : UserEpisodeNotificationProvider {

    private val changeEvents = MutableSharedFlow<Uuid>(extraBufferCapacity = NOTIF_EVENTS_BUFFER_CAPACITY)

    fun notifyUpdate(userId: Uuid) {
        changeEvents.tryEmit(userId)
    }

    override fun observeUnreadCount(userId: Uuid): Flow<Int> =
        changeEvents.filter { it == userId }
            .onStart { emit(userId) }
            .map { getUnreadCount(userId) }

    suspend fun getUnreadCount(userId: Uuid): Int = dbQuery {
        UserEpisodeNotificationTable
            .selectAll()
            .where {
                (UserEpisodeNotificationTable.userId eq userId) and
                    (UserEpisodeNotificationTable.isRead eq false) and
                    (UserEpisodeNotificationTable.isDismissed eq false)
            }
            .count()
            .toInt()
    }

    override suspend fun getNotifications(userId: Uuid, limit: Int): List<EpisodeNotificationItemDto> = dbQuery {
        (UserEpisodeNotificationTable innerJoin MediaTable)
            .selectAll()
            .where {
                (UserEpisodeNotificationTable.userId eq userId) and
                    (UserEpisodeNotificationTable.isDismissed eq false)
            }
            .orderBy(
                UserEpisodeNotificationTable.airDate to SortOrder.DESC_NULLS_LAST,
                UserEpisodeNotificationTable.createdAt to SortOrder.DESC
            )
            .limit(limit)
            .map { toEpisodeNotificationDto(it) }
    }

    override suspend fun markAllAsRead(userId: Uuid) {
        dbQuery<Unit> {
            UserEpisodeNotificationTable.update({
                (UserEpisodeNotificationTable.userId eq userId) and
                    (UserEpisodeNotificationTable.isRead eq false)
            }) {
                it[isRead] = true
            }
        }
        notifyUpdate(userId)
    }

    override suspend fun markAsRead(userId: Uuid, notificationId: Uuid) {
        dbQuery<Unit> {
            UserEpisodeNotificationTable.update({
                (UserEpisodeNotificationTable.userId eq userId) and
                    (UserEpisodeNotificationTable.id eq notificationId)
            }) {
                it[isRead] = true
            }
        }
        notifyUpdate(userId)
    }

    override suspend fun dismiss(userId: Uuid, notificationId: Uuid) {
        dbQuery<Unit> {
            UserEpisodeNotificationTable.update({
                (UserEpisodeNotificationTable.userId eq userId) and
                    (UserEpisodeNotificationTable.id eq notificationId)
            }) {
                it[isDismissed] = true
            }
        }
        notifyUpdate(userId)
    }

    override suspend fun markWatched(
        userId: Uuid,
        catalogId: String,
        externalId: String,
        seasonNumber: Int,
        episodeNumber: Int
    ) {
        val catId = catalogId.ifEmpty { "tmdb" }
        val targetKey = "s${seasonNumber}_e$episodeNumber"
        dbQuery {
            val internalMediaId = MediaTable.selectAll()
                .where {
                    (MediaTable.catalogId eq catId) and
                        (MediaTable.externalId eq externalId) and
                        (MediaTable.mediaType.lowerCase() eq "tv")
                }
                .firstOrNull()?.get(MediaTable.id)?.value ?: return@dbQuery

            UserEpisodeNotificationTable.update({
                (UserEpisodeNotificationTable.userId eq userId) and
                    (UserEpisodeNotificationTable.mediaId eq internalMediaId) and
                    (UserEpisodeNotificationTable.targetKey eq targetKey)
            }) {
                it[isRead] = true
                it[isDismissed] = true
            }
        }
        notifyUpdate(userId)
    }

    override suspend fun markMovieWatched(userId: Uuid, catalogId: String, externalId: String) {
        val catId = catalogId.ifEmpty { "tmdb" }
        dbQuery {
            val internalMediaId = MediaTable.selectAll()
                .where {
                    (MediaTable.catalogId eq catId) and
                        (MediaTable.externalId eq externalId) and
                        (MediaTable.mediaType.lowerCase() eq "movie")
                }
                .firstOrNull()?.get(MediaTable.id)?.value ?: return@dbQuery

            UserEpisodeNotificationTable.update({
                (UserEpisodeNotificationTable.userId eq userId) and
                    (UserEpisodeNotificationTable.mediaId eq internalMediaId) and
                    (UserEpisodeNotificationTable.targetKey eq "movie")
            }) {
                it[isRead] = true
                it[isDismissed] = true
            }
        }
        notifyUpdate(userId)
    }

    override suspend fun syncNotifications(userId: Uuid) {
        // Handled by sync worker
    }
}
