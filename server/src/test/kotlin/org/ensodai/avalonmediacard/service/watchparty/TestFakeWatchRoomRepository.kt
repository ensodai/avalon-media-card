package org.ensodai.avalonmediacard.service.watchparty

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.contract.model.CreateRoomRequest
import org.ensodai.avalonmediacard.contract.model.WatchRoomControlMode
import org.ensodai.avalonmediacard.contract.model.WatchRoomDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.ensodai.avalonmediacard.contract.model.WatchRoomStatus
import org.ensodai.avalonmediacard.contract.model.WatchRoomSummaryDto
import org.ensodai.avalonmediacard.feature.watchparty.domain.WatchRoomRepository

internal class TestFakeWatchRoomRepository(
    val rooms: MutableList<WatchRoomSummaryDto> = mutableListOf()
) : WatchRoomRepository {
    var lastSavedSeason: Int? = null
    var lastSavedEpisode: Int? = null
    var lastSavedPositionSec: Long = -1L
    var lastSavedStatus: WatchRoomStatus? = null

    override suspend fun createRoom(hostUserId: Uuid, request: CreateRoomRequest, pin: String): WatchRoomDto = TODO()

    override suspend fun findRoomById(roomId: Uuid): WatchRoomDto? {
        val room = rooms.find { it.id.value == roomId } ?: return null
        val hostUserId = room.participants
            .firstOrNull { it.role == WatchRoomParticipantRole.HOST }?.userId
            ?: UserId.generate()
        return WatchRoomDto(
            id = room.id,
            title = room.title,
            mediaId = room.mediaId,
            mediaType = room.mediaType,
            currentSeason = room.currentSeason,
            currentEpisode = room.currentEpisode,
            lastPositionSeconds = room.lastPositionSeconds,
            hostUserId = hostUserId,
            controlMode = WatchRoomControlMode.HOST_ONLY,
            status = room.status,
            joinPin = room.joinPin,
            participants = room.participants
        )
    }

    override suspend fun findRoomByPin(pin: String): WatchRoomDto? = TODO()

    override suspend fun getRoomsForMedia(
        mediaId: String,
        currentUserId: Uuid,
        limit: Int,
        offset: Long
    ): List<WatchRoomSummaryDto> =
        rooms.filter { it.mediaId == mediaId && it.status != WatchRoomStatus.ARCHIVED }

    override suspend fun getRoomsForUser(userId: Uuid, limit: Int, offset: Long): List<WatchRoomSummaryDto> = rooms

    override suspend fun updateRoomProgress(roomId: Uuid, season: Int?, episode: Int?, positionSeconds: Long) {
        lastSavedSeason = season
        lastSavedEpisode = episode
        lastSavedPositionSec = positionSeconds
        val idx = rooms.indexOfFirst { it.id.value == roomId }
        if (idx != -1) {
            rooms[idx] = rooms[idx].copy(
                currentSeason = season,
                currentEpisode = episode,
                lastPositionSeconds = positionSeconds
            )
        }
    }

    override suspend fun updateRoomSource(
        roomId: Uuid,
        sourceType: String,
        sourceId: String,
        season: Int?,
        episode: Int?
    ): Boolean {
        val idx = rooms.indexOfFirst { it.id.value == roomId }
        if (idx != -1) {
            rooms[idx] = rooms[idx].copy(
                sourceType = sourceType,
                sourceId = sourceId,
                currentSeason = season ?: rooms[idx].currentSeason,
                currentEpisode = episode ?: rooms[idx].currentEpisode
            )
        }
        return true
    }

    override suspend fun updateRoomStatus(roomId: Uuid, status: WatchRoomStatus) {
        lastSavedStatus = status
        val idx = rooms.indexOfFirst { it.id.value == roomId }
        if (idx != -1) {
            rooms[idx] = rooms[idx].copy(status = status)
        }
    }

    override suspend fun addParticipant(roomId: Uuid, userId: Uuid, role: WatchRoomParticipantRole): Boolean = true

    override suspend fun removeParticipant(roomId: Uuid, userId: Uuid): Boolean = true

    override suspend fun transferHost(roomId: Uuid, newHostUserId: Uuid): Boolean = true
}
