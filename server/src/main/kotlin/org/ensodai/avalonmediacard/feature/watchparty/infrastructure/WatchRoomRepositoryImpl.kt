package org.ensodai.avalonmediacard.feature.watchparty.infrastructure

import kotlin.time.Clock
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.contract.common.WatchRoomId
import org.ensodai.avalonmediacard.contract.model.CreateRoomRequest
import org.ensodai.avalonmediacard.contract.model.WatchRoomDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.ensodai.avalonmediacard.contract.model.WatchRoomStatus
import org.ensodai.avalonmediacard.contract.model.WatchRoomSummaryDto
import org.ensodai.avalonmediacard.database.MediaTable
import org.ensodai.avalonmediacard.database.WatchRoomParticipantTable
import org.ensodai.avalonmediacard.database.WatchRoomTable
import org.ensodai.avalonmediacard.database.dbQuery
import org.ensodai.avalonmediacard.feature.watchparty.domain.OptionalEpisodeIndex
import org.ensodai.avalonmediacard.feature.watchparty.domain.RoomMediaId
import org.ensodai.avalonmediacard.feature.watchparty.domain.RoomPin
import org.ensodai.avalonmediacard.feature.watchparty.domain.RoomSourceId
import org.ensodai.avalonmediacard.feature.watchparty.domain.RoomSourceType
import org.ensodai.avalonmediacard.feature.watchparty.domain.WatchRoomLookup
import org.ensodai.avalonmediacard.feature.watchparty.domain.WatchRoomRepository
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory

@Single
internal class WatchRoomRepositoryImpl : WatchRoomRepository {

    private val logger = LoggerFactory.getLogger(WatchRoomRepositoryImpl::class.java)

    override suspend fun createRoom(
        hostUserId: Uuid,
        request: CreateRoomRequest,
        pin: RoomPin
    ): WatchRoomDto = dbQuery {
        val newRoomId = Uuid.random()
        val internalMediaId = ensureMediaRecord(request)
        val roomTitle = request.title?.trim()?.takeIf { it.isNotEmpty() } ?: "Комната просмотра"
        val hostParticipant =
            insertWatchRoomAndHost(newRoomId, roomTitle, internalMediaId, hostUserId, pin.value, request)
        logger.info("Watch party room created: id={}, pin={}, mediaId={}", newRoomId, pin.value, request.mediaId)

        val (backdrops, titles) = loadWatchRoomMediaMeta(listOf(internalMediaId))
        val reqMediaTitle = request.mediaTitle
        ensureDefaultMediaTranslation(internalMediaId, reqMediaTitle, titles[internalMediaId])

        WatchRoomDto(
            id = WatchRoomId(newRoomId),
            title = roomTitle,
            mediaId = request.mediaId,
            mediaType = request.mediaType,
            currentSeason = request.season,
            currentEpisode = request.episode,
            lastPositionSeconds = request.startPositionSeconds,
            hostUserId = UserId(hostUserId),
            sourceType = request.sourceType,
            sourceId = request.sourceId,
            joinPin = pin.value,
            controlMode = request.controlMode,
            status = WatchRoomStatus.ACTIVE,
            isPrivate = request.isPrivate,
            participants = listOf(hostParticipant),
            backdropUrl = backdrops[internalMediaId],
            mediaTitle = titles[internalMediaId] ?: reqMediaTitle?.takeIf { it.isNotBlank() }
        )
    }

    override suspend fun findRoomById(roomId: Uuid): WatchRoomLookup = dbQuery {
        val row = (WatchRoomTable innerJoin MediaTable)
            .selectAll()
            .where { WatchRoomTable.id eq roomId }
            .singleOrNull() ?: return@dbQuery WatchRoomLookup.NotFound
        val participants = loadWatchRoomParticipants(roomId, isOnline = true)
        val internalMediaId = row[WatchRoomTable.mediaId].value
        val (backdrops, titles) = loadWatchRoomMediaMeta(listOf(internalMediaId))
        WatchRoomLookup.Found(
            mapToWatchRoomDto(row, participants, backdrops[internalMediaId], titles[internalMediaId])
        )
    }

    override suspend fun findRoomByPin(pin: RoomPin): WatchRoomLookup = dbQuery {
        val row = (WatchRoomTable innerJoin MediaTable)
            .selectAll()
            .where { (WatchRoomTable.joinPin eq pin.value) and (WatchRoomTable.status neq WatchRoomStatus.ARCHIVED) }
            .singleOrNull() ?: return@dbQuery WatchRoomLookup.NotFound
        val roomId = row[WatchRoomTable.id].value
        val participants = loadWatchRoomParticipants(roomId, isOnline = true)
        val internalMediaId = row[WatchRoomTable.mediaId].value
        val (backdrops, titles) = loadWatchRoomMediaMeta(listOf(internalMediaId))
        WatchRoomLookup.Found(
            mapToWatchRoomDto(row, participants, backdrops[internalMediaId], titles[internalMediaId])
        )
    }

    override suspend fun getRoomsForMedia(
        mediaId: RoomMediaId,
        currentUserId: Uuid,
        limit: Int,
        offset: Long
    ): List<WatchRoomSummaryDto> = dbQuery {
        val internalMediaId = MediaTable.selectAll()
            .where { MediaTable.externalId eq mediaId.value }
            .limit(1)
            .map { it[MediaTable.id].value }
            .singleOrNull() ?: return@dbQuery emptyList()

        val rooms = (WatchRoomTable innerJoin MediaTable)
            .selectAll()
            .where {
                (WatchRoomTable.mediaId eq internalMediaId) and (WatchRoomTable.status neq WatchRoomStatus.ARCHIVED)
            }
            .orderBy(WatchRoomTable.updatedAt, SortOrder.DESC)
            .limit(limit)
            .offset(offset)
            .toList()
        if (rooms.isEmpty()) return@dbQuery emptyList()

        val (backdrops, titles) = loadWatchRoomMediaMeta(rooms.map { it[WatchRoomTable.mediaId].value }.distinct())
        val participantsByRoom = loadParticipantsByRoom(rooms.map { it[WatchRoomTable.id].value })

        rooms.mapNotNull { row ->
            val roomId = row[WatchRoomTable.id].value
            val isHost = row[WatchRoomTable.hostUserId] == currentUserId
            val participants = participantsByRoom[roomId].orEmpty()
            val canSee = !row[WatchRoomTable.isPrivate] || isHost ||
                participants.any { it.userId.value == currentUserId }
            if (!canSee) return@mapNotNull null
            val mId = row[WatchRoomTable.mediaId].value
            mapToWatchRoomSummaryDto(row, participants, isHost, backdrops[mId], titles[mId])
        }
    }

    override suspend fun getRoomsForUser(
        userId: Uuid,
        limit: Int,
        offset: Long
    ): List<WatchRoomSummaryDto> = dbQuery {
        val participantRoomIds = WatchRoomParticipantTable.selectAll()
            .where { WatchRoomParticipantTable.userId eq userId }
            .map { it[WatchRoomParticipantTable.roomId].value }
            .toSet()

        val whereOp = if (participantRoomIds.isNotEmpty()) {
            (WatchRoomTable.status neq WatchRoomStatus.ARCHIVED) and
                ((WatchRoomTable.hostUserId eq userId) or (WatchRoomTable.id inList participantRoomIds))
        } else {
            (WatchRoomTable.status neq WatchRoomStatus.ARCHIVED) and (WatchRoomTable.hostUserId eq userId)
        }

        val rooms = (WatchRoomTable innerJoin MediaTable)
            .selectAll()
            .where { whereOp }
            .orderBy(WatchRoomTable.updatedAt, SortOrder.DESC)
            .limit(limit)
            .offset(offset)
            .toList()
        if (rooms.isEmpty()) return@dbQuery emptyList()

        val (backdrops, titles) = loadWatchRoomMediaMeta(rooms.map { it[WatchRoomTable.mediaId].value }.distinct())
        val participantsByRoom = loadParticipantsByRoom(rooms.map { it[WatchRoomTable.id].value })

        rooms.map { row ->
            val roomId = row[WatchRoomTable.id].value
            val mId = row[WatchRoomTable.mediaId].value
            mapToWatchRoomSummaryDto(
                row = row,
                participants = participantsByRoom[roomId].orEmpty(),
                isHost = row[WatchRoomTable.hostUserId] == userId,
                backdropUrl = backdrops[mId],
                mediaTitle = titles[mId]
            )
        }
    }

    override suspend fun updateRoomSource(
        roomId: Uuid,
        sourceType: RoomSourceType,
        sourceId: RoomSourceId,
        season: OptionalEpisodeIndex,
        episode: OptionalEpisodeIndex
    ): Boolean = dbQuery {
        WatchRoomTable.update({ WatchRoomTable.id eq roomId }) {
            it[this.sourceType] = sourceType.value
            it[this.sourceId] = sourceId.value
            if (season is OptionalEpisodeIndex.Value) it[currentSeason] = season.number
            if (episode is OptionalEpisodeIndex.Value) it[currentEpisode] = episode.number
        } > 0
    }

    override suspend fun updateRoomProgress(
        roomId: Uuid,
        season: OptionalEpisodeIndex,
        episode: OptionalEpisodeIndex,
        positionSeconds: Long
    ) {
        dbQuery<Unit> {
            WatchRoomTable.update({ WatchRoomTable.id eq roomId }) {
                it[currentSeason] = (season as? OptionalEpisodeIndex.Value)?.number
                it[currentEpisode] = (episode as? OptionalEpisodeIndex.Value)?.number
                it[lastPositionSeconds] = positionSeconds
                it[updatedAt] = Clock.System.now()
            }
        }
    }

    override suspend fun updateRoomStatus(roomId: Uuid, status: WatchRoomStatus) {
        dbQuery<Unit> {
            WatchRoomTable.update({ WatchRoomTable.id eq roomId }) {
                it[this.status] = status
                if (status == WatchRoomStatus.ARCHIVED) {
                    it[joinPin] = null
                }
            }
        }
    }

    override suspend fun addParticipant(
        roomId: Uuid,
        userId: Uuid,
        role: WatchRoomParticipantRole
    ): Boolean = dbQuery {
        val exists = WatchRoomParticipantTable.selectAll()
            .where { (WatchRoomParticipantTable.roomId eq roomId) and (WatchRoomParticipantTable.userId eq userId) }
            .any()
        if (exists) {
            WatchRoomParticipantTable.update({
                (WatchRoomParticipantTable.roomId eq roomId) and (WatchRoomParticipantTable.userId eq userId)
            }) { it[this.role] = role }
        } else {
            WatchRoomParticipantTable.insertIgnore {
                it[id] = Uuid.random()
                it[this.roomId] = roomId
                it[this.userId] = userId
                it[this.role] = role
            }
        }
        true
    }

    override suspend fun removeParticipant(roomId: Uuid, userId: Uuid): Boolean = dbQuery {
        WatchRoomParticipantTable.deleteWhere {
            (WatchRoomParticipantTable.roomId eq roomId) and (WatchRoomParticipantTable.userId eq userId)
        } > 0
    }

    override suspend fun transferHost(roomId: Uuid, newHostUserId: Uuid): Boolean = dbQuery {
        WatchRoomTable.update({ WatchRoomTable.id eq roomId }) { it[hostUserId] = newHostUserId }
        WatchRoomParticipantTable.update({
            (WatchRoomParticipantTable.roomId eq roomId) and
                (WatchRoomParticipantTable.role eq WatchRoomParticipantRole.HOST)
        }) { it[role] = WatchRoomParticipantRole.MEMBER }
        WatchRoomParticipantTable.update({
            (WatchRoomParticipantTable.roomId eq roomId) and (WatchRoomParticipantTable.userId eq newHostUserId)
        }) { it[role] = WatchRoomParticipantRole.HOST }
        true
    }
}
