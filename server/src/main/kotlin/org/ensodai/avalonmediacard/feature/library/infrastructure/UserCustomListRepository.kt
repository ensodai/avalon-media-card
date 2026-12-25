package org.ensodai.avalonmediacard.feature.library.infrastructure

import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.flow
import org.ensodai.avalonmediacard.auth.ExternalCustomList
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.IntegrationService
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.plugins.CustomListInfo
import org.ensodai.avalonmediacard.contract.plugins.CustomListStatus
import org.ensodai.avalonmediacard.contract.plugins.UserCustomListProvider
import org.ensodai.avalonmediacard.database.UserCustomListItemTable
import org.ensodai.avalonmediacard.database.UserCustomListTable
import org.ensodai.avalonmediacard.database.dbQuery
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.koin.core.annotation.Single

private const val CUSTOM_LIST_UPDATES_CAPACITY = 64
private const val MIN_CUSTOM_LIST_NAME_LENGTH = 3
private const val MAX_CUSTOM_LIST_ICON_LENGTH = 64

data class CustomList(
    val id: Uuid,
    val userId: Uuid,
    val service: IntegrationService,
    val externalListId: String,
    val slug: String,
    val name: String,
    val iconName: String?,
    val privacy: String,
    val itemCount: Int,
    val isSynced: Boolean,
    val createdAt: Instant,
    val updatedAt: Instant
)

data class CustomListItem(
    val id: Uuid,
    val listId: Uuid,
    val mediaId: Uuid,
    val mediaType: MediaType,
    val tmdbId: Int,
    val rank: Int,
    val listedAt: Instant?,
    val isSynced: Boolean
)

@Single(binds = [UserCustomListRepository::class, UserCustomListProvider::class])
class UserCustomListRepository : UserCustomListProvider {

    private val _updates = MutableSharedFlow<Unit>(extraBufferCapacity = CUSTOM_LIST_UPDATES_CAPACITY)
    val updates = _updates.asSharedFlow()

    override fun observeUserLists(userId: Uuid): Flow<List<CustomListInfo>> = flow {
        emit(getListsForUser(userId).map { CustomListInfo(it.id, it.name, it.itemCount, it.iconName) })
        updates.collect {
            emit(
                getListsForUser(userId).map { item ->
                    CustomListInfo(item.id, item.name, item.itemCount, item.iconName)
                }
            )
        }
    }

    override fun observeListItems(listId: Uuid): Flow<List<MediaKey>> = flow {
        suspend fun fetchKeys() = getListItems(listId).map {
            MediaKey(
                provider = MediaProvider.Tmdb,
                type = if (it.mediaType == MediaType.MOVIE) EntityType.MOVIE else EntityType.TV,
                id = it.tmdbId.toString()
            )
        }
        emit(fetchKeys())
        updates.collect { emit(fetchKeys()) }
    }

    suspend fun getListsForUser(
        userId: Uuid,
        service: IntegrationService = IntegrationService.TRAKT
    ): List<CustomList> = dbQuery { queryCustomListsForUser(userId, service) }

    suspend fun getListItems(listId: Uuid): List<CustomListItem> = dbQuery { queryCustomListItems(listId) }

    suspend fun syncLists(userId: Uuid, service: IntegrationService, lists: List<ExternalCustomList>) {
        dbQuery { syncCustomListsInTransaction(userId, service, lists) }
        _updates.emit(Unit)
    }

    suspend fun addListItem(listId: Uuid, mediaType: MediaType, tmdbId: Int) = dbQuery {
        val mediaId = resolveCustomListMediaId(tmdbId, mediaType)
        val exists = UserCustomListItemTable.selectAll()
            .where { (UserCustomListItemTable.listId eq listId) and (UserCustomListItemTable.mediaId eq mediaId) }
            .any()
        if (!exists) {
            val maxRank = UserCustomListItemTable.selectAll()
                .where { UserCustomListItemTable.listId eq listId }
                .map { it[UserCustomListItemTable.rank] }
                .maxOrNull() ?: 0
            UserCustomListItemTable.insert {
                it[id] = Uuid.random()
                it[UserCustomListItemTable.listId] = listId
                it[UserCustomListItemTable.mediaId] = mediaId
                it[rank] = maxRank + 1
                it[listedAt] = Clock.System.now()
                it[isSynced] = false
            }
        }
    }

    suspend fun removeListItem(listId: Uuid, mediaType: MediaType, tmdbId: Int) {
        dbQuery<Unit> {
            val mediaId = resolveCustomListMediaId(tmdbId, mediaType)
            UserCustomListItemTable.deleteWhere {
                (UserCustomListItemTable.listId eq listId) and (UserCustomListItemTable.mediaId eq mediaId)
            }
        }
    }

    suspend fun createCustomList(
        userId: Uuid,
        name: String,
        externalListId: String,
        slug: String,
        service: IntegrationService = IntegrationService.TRAKT,
        isSynced: Boolean = false
    ): Uuid {
        val listId = dbQuery {
            val id = Uuid.random()
            val now = Clock.System.now()
            UserCustomListTable.insert {
                it[UserCustomListTable.id] = id
                it[UserCustomListTable.userId] = userId
                it[UserCustomListTable.service] = service
                it[UserCustomListTable.externalListId] = externalListId
                it[UserCustomListTable.slug] = slug
                it[UserCustomListTable.name] = name
                it[privacy] = "private"
                it[itemCount] = 0
                it[UserCustomListTable.isSynced] = isSynced
                it[createdAt] = now
                it[updatedAt] = now
            }
            id
        }
        _updates.emit(Unit)
        return listId
    }

    override suspend fun getCustomListsWithStatus(userId: Uuid, mediaKey: MediaKey): List<CustomListStatus> {
        val tmdbId = mediaKey.id.toIntOrNull() ?: return emptyList()
        return getListsForUser(userId).map { list ->
            val isAdded = getListItems(list.id).any { it.tmdbId == tmdbId }
            CustomListStatus(list.id.toString(), list.name, isAdded, list.iconName)
        }
    }

    override suspend fun toggleList(userId: Uuid, listId: String, mediaKey: MediaKey) {
        val uuid = Uuid.parse(listId)
        val tmdbId = mediaKey.id.toIntOrNull() ?: return
        val mediaType = if (mediaKey.type.name.equals("MOVIE", ignoreCase = true)) MediaType.MOVIE else MediaType.TV
        val exists = getListItems(uuid).any { it.tmdbId == tmdbId }
        if (exists) removeListItem(uuid, mediaType, tmdbId) else addListItem(uuid, mediaType, tmdbId)
        _updates.emit(Unit)
    }

    override suspend fun createList(userId: Uuid, listName: String, mediaKey: MediaKey) {
        val tmdbId = mediaKey.id.toIntOrNull() ?: return
        val mediaType = if (mediaKey.type.name.equals("MOVIE", ignoreCase = true)) MediaType.MOVIE else MediaType.TV
        val listId = createCustomList(
            userId = userId,
            name = listName,
            externalListId = "local_${Uuid.random()}",
            slug = listName.lowercase().replace(" ", "-"),
            service = IntegrationService.TRAKT,
            isSynced = false
        )
        addListItem(listId, mediaType, tmdbId)
        _updates.emit(Unit)
    }

    override suspend fun updateList(
        userId: Uuid,
        listId: Uuid,
        name: String,
        iconName: String?
    ): Boolean {
        val trimmedName = name.trim()
        if (trimmedName.length < MIN_CUSTOM_LIST_NAME_LENGTH) return false
        val normalizedIcon = iconName?.trim()?.takeIf { it.isNotEmpty() && it.length <= MAX_CUSTOM_LIST_ICON_LENGTH }
        val updatedRows = dbQuery {
            UserCustomListTable.update({
                (UserCustomListTable.id eq listId) and (UserCustomListTable.userId eq userId)
            }) {
                it[UserCustomListTable.name] = trimmedName
                it[UserCustomListTable.iconName] = normalizedIcon
                it[updatedAt] = Clock.System.now()
            }
        }
        if (updatedRows > 0) {
            _updates.emit(Unit)
            return true
        }
        return false
    }
}
