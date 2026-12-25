package org.ensodai.avalonmediacard.feature.library.infrastructure

import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.auth.ExternalCustomList
import org.ensodai.avalonmediacard.contract.model.IntegrationService
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.database.MediaTable
import org.ensodai.avalonmediacard.database.UserCustomListItemTable
import org.ensodai.avalonmediacard.database.UserCustomListTable
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

private const val STALE_SYNCED_LIST_GRACE_MINUTES = 5

internal fun resolveCustomListMediaId(tmdbId: Int, mediaType: MediaType): Uuid {
    val externalIdStr = tmdbId.toString()
    val mTypeStr = if (mediaType == MediaType.MOVIE) "movie" else "tv"
    val existing = MediaTable.selectAll().where {
        (MediaTable.catalogId eq "tmdb") and
            (MediaTable.externalId eq externalIdStr) and
            (MediaTable.mediaType.lowerCase() eq mTypeStr)
    }.firstOrNull()

    if (existing != null) return existing[MediaTable.id].value

    val newId = Uuid.random()
    MediaTable.insert {
        it[id] = newId
        it[catalogId] = "tmdb"
        it[externalId] = externalIdStr
        it[this.mediaType] = mTypeStr
    }
    return newId
}

/**
 * Синхронизация заголовков и элементов пользовательских списков с внешним провайдером.
 * Примечание: интеграция с Trakt объявлена устаревшей из-за низкой скорости синхронизации,
 * но сам механизм сохранён для переиспользования с будущим источником данных.
 */
internal fun syncCustomListsInTransaction(
    userId: Uuid,
    service: IntegrationService,
    incomingLists: List<ExternalCustomList>
) {
    val localLists = queryCustomListsForUser(userId, service)
    deleteRemovedSyncedLists(localLists, incomingLists)
    incomingLists.forEach { incomingList ->
        val listId = upsertSyncedListHeader(userId, service, localLists, incomingList)
        reconcileListItems(listId, incomingList)
    }
}

internal fun queryCustomListsForUser(userId: Uuid, service: IntegrationService): List<CustomList> =
    UserCustomListTable.selectAll()
        .where { (UserCustomListTable.userId eq userId) and (UserCustomListTable.service eq service) }
        .orderBy(UserCustomListTable.createdAt to org.jetbrains.exposed.v1.core.SortOrder.DESC)
        .map { row ->
            CustomList(
                id = row[UserCustomListTable.id].value,
                userId = row[UserCustomListTable.userId],
                service = row[UserCustomListTable.service],
                externalListId = row[UserCustomListTable.externalListId],
                slug = row[UserCustomListTable.slug],
                name = row[UserCustomListTable.name],
                iconName = row[UserCustomListTable.iconName],
                privacy = row[UserCustomListTable.privacy],
                itemCount = row[UserCustomListTable.itemCount],
                isSynced = row[UserCustomListTable.isSynced],
                createdAt = row[UserCustomListTable.createdAt],
                updatedAt = row[UserCustomListTable.updatedAt]
            )
        }

internal fun queryCustomListItems(listId: Uuid): List<CustomListItem> =
    (UserCustomListItemTable innerJoin MediaTable).selectAll()
        .where { UserCustomListItemTable.listId eq listId }
        .orderBy(UserCustomListItemTable.rank)
        .map { row ->
            val type = if (row[MediaTable.mediaType].equals("movie", ignoreCase = true)) {
                MediaType.MOVIE
            } else {
                MediaType.TV
            }
            CustomListItem(
                id = row[UserCustomListItemTable.id].value,
                listId = row[UserCustomListItemTable.listId],
                mediaId = row[MediaTable.id].value,
                mediaType = type,
                tmdbId = row[MediaTable.externalId].toIntOrNull() ?: 0,
                rank = row[UserCustomListItemTable.rank],
                listedAt = row[UserCustomListItemTable.listedAt],
                isSynced = row[UserCustomListItemTable.isSynced]
            )
        }

private fun deleteRemovedSyncedLists(localLists: List<CustomList>, incomingLists: List<ExternalCustomList>) {
    val incomingIds = incomingLists.map { it.externalListId }.toSet()
    val threshold = Clock.System.now() - STALE_SYNCED_LIST_GRACE_MINUTES.minutes
    localLists
        .filter { it.isSynced && it.externalListId !in incomingIds && it.updatedAt < threshold }
        .forEach { stale ->
            UserCustomListItemTable.deleteWhere { UserCustomListItemTable.listId eq stale.id }
            UserCustomListTable.deleteWhere { UserCustomListTable.id eq stale.id }
        }
}

private fun upsertSyncedListHeader(
    userId: Uuid,
    service: IntegrationService,
    localLists: List<CustomList>,
    incomingList: ExternalCustomList
): Uuid {
    val existing = localLists.find { it.externalListId == incomingList.externalListId }
    val now = Clock.System.now()
    return if (existing != null) {
        // iconName не перезаписывается при внешней синхронизации, чтобы сохранить выбор пользователя
        UserCustomListTable.update({ UserCustomListTable.id eq existing.id }) {
            it[name] = incomingList.name
            it[slug] = incomingList.slug
            it[privacy] = incomingList.privacy
            it[itemCount] = incomingList.items.size
            it[isSynced] = true
            it[updatedAt] = now
        }
        existing.id
    } else {
        val newId = Uuid.random()
        UserCustomListTable.insert {
            it[id] = newId
            it[UserCustomListTable.userId] = userId
            it[UserCustomListTable.service] = service
            it[externalListId] = incomingList.externalListId
            it[slug] = incomingList.slug
            it[name] = incomingList.name
            it[privacy] = incomingList.privacy
            it[itemCount] = incomingList.items.size
            it[isSynced] = true
            it[createdAt] = now
            it[updatedAt] = now
        }
        newId
    }
}

private fun reconcileListItems(listId: Uuid, incomingList: ExternalCustomList) {
    val localItems = queryCustomListItems(listId)
    val incomingTmdbIds = incomingList.items.map { it.tmdbId }.toSet()
    localItems
        .filter { it.isSynced && it.tmdbId !in incomingTmdbIds }
        .forEach { deleted ->
            UserCustomListItemTable.deleteWhere {
                (UserCustomListItemTable.listId eq listId) and (UserCustomListItemTable.id eq deleted.id)
            }
        }

    incomingList.items.forEach { incomingItem ->
        val existing = localItems.find { it.tmdbId == incomingItem.tmdbId }
        if (existing != null) {
            if (existing.isSynced) {
                UserCustomListItemTable.update({ UserCustomListItemTable.id eq existing.id }) {
                    it[rank] = incomingItem.rank
                    it[listedAt] = incomingItem.listedAt
                }
            }
        } else {
            val mediaId = resolveCustomListMediaId(incomingItem.tmdbId, incomingItem.mediaType)
            UserCustomListItemTable.insert {
                it[id] = Uuid.random()
                it[UserCustomListItemTable.listId] = listId
                it[UserCustomListItemTable.mediaId] = mediaId
                it[rank] = incomingItem.rank
                it[listedAt] = incomingItem.listedAt
                it[isSynced] = true
            }
        }
    }
}

internal suspend fun UserCustomListRepository.markCustomListSynced(
    listId: Uuid,
    externalListId: String,
    slug: String
) = org.ensodai.avalonmediacard.database.dbQuery {
    UserCustomListTable.update({ UserCustomListTable.id eq listId }) {
        it[UserCustomListTable.externalListId] = externalListId
        it[UserCustomListTable.slug] = slug
        it[isSynced] = true
        it[updatedAt] = Clock.System.now()
    }
}

internal suspend fun UserCustomListRepository.markCustomListItemSynced(
    listId: Uuid,
    mediaType: MediaType,
    tmdbId: Int
) = org.ensodai.avalonmediacard.database.dbQuery {
    val mediaId = resolveCustomListMediaId(tmdbId, mediaType)
    val cond = (UserCustomListItemTable.listId eq listId) and (UserCustomListItemTable.mediaId eq mediaId)
    UserCustomListItemTable.update({ cond }) { it[isSynced] = true }
}
