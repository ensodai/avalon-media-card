package org.ensodai.avalonmediacard.feature.watchparty.domain

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.CreateRoomRequest
import org.ensodai.avalonmediacard.contract.model.WatchRoomDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.ensodai.avalonmediacard.contract.model.WatchRoomStatus
import org.ensodai.avalonmediacard.contract.model.WatchRoomSummaryDto

/**
 * Репозиторий для управления комнатами совместного просмотра и участниками в БД.
 */
interface WatchRoomRepository {
    suspend fun createRoom(
        hostUserId: Uuid,
        request: CreateRoomRequest,
        pin: String
    ): WatchRoomDto

    suspend fun findRoomById(roomId: Uuid): WatchRoomDto?

    suspend fun findRoomByPin(pin: String): WatchRoomDto?

    suspend fun getRoomsForMedia(
        mediaId: String,
        currentUserId: Uuid,
        limit: Int = 50,
        offset: Long = 0
    ): List<WatchRoomSummaryDto>

    suspend fun getRoomsForUser(
        userId: Uuid,
        limit: Int = 50,
        offset: Long = 0
    ): List<WatchRoomSummaryDto>

    suspend fun updateRoomProgress(
        roomId: Uuid,
        season: Int?,
        episode: Int?,
        positionSeconds: Long
    )

    suspend fun updateRoomSource(
        roomId: Uuid,
        sourceType: String,
        sourceId: String,
        season: Int?,
        episode: Int?
    ): Boolean

    suspend fun updateRoomStatus(roomId: Uuid, status: WatchRoomStatus)

    suspend fun addParticipant(
        roomId: Uuid,
        userId: Uuid,
        role: WatchRoomParticipantRole = WatchRoomParticipantRole.MEMBER
    ): Boolean

    suspend fun removeParticipant(roomId: Uuid, userId: Uuid): Boolean

    suspend fun transferHost(roomId: Uuid, newHostUserId: Uuid): Boolean
}
