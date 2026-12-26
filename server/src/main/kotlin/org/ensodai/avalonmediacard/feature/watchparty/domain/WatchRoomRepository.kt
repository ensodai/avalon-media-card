package org.ensodai.avalonmediacard.feature.watchparty.domain

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.CreateRoomRequest
import org.ensodai.avalonmediacard.contract.model.WatchRoomDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.ensodai.avalonmediacard.contract.model.WatchRoomStatus
import org.ensodai.avalonmediacard.contract.model.WatchRoomSummaryDto

@JvmInline
value class RoomPin(val value: String)

@JvmInline
value class RoomMediaId(val value: String)

@JvmInline
value class RoomSourceType(val value: String)

@JvmInline
value class RoomSourceId(val value: String)

sealed interface WatchRoomLookup {
    data object NotFound : WatchRoomLookup
    data class Found(val room: WatchRoomDto) : WatchRoomLookup
}

sealed interface OptionalEpisodeIndex {
    data object Unset : OptionalEpisodeIndex
    data class Value(val number: Int) : OptionalEpisodeIndex
}

object WatchRoomQueryDefaults {
    const val DEFAULT_LIMIT = 50
    const val DEFAULT_OFFSET = 0L
}

/**
 * Репозиторий для управления комнатами совместного просмотра и участниками в БД.
 */
interface WatchRoomRepository {
    suspend fun createRoom(
        hostUserId: Uuid,
        request: CreateRoomRequest,
        pin: RoomPin
    ): WatchRoomDto

    suspend fun findRoomById(roomId: Uuid): WatchRoomLookup

    suspend fun findRoomByPin(pin: RoomPin): WatchRoomLookup

    suspend fun getRoomsForMedia(
        mediaId: RoomMediaId,
        currentUserId: Uuid,
        limit: Int,
        offset: Long
    ): List<WatchRoomSummaryDto>

    suspend fun getRoomsForUser(
        userId: Uuid,
        limit: Int,
        offset: Long
    ): List<WatchRoomSummaryDto>

    suspend fun updateRoomProgress(
        roomId: Uuid,
        season: OptionalEpisodeIndex,
        episode: OptionalEpisodeIndex,
        positionSeconds: Long
    )

    suspend fun updateRoomSource(
        roomId: Uuid,
        sourceType: RoomSourceType,
        sourceId: RoomSourceId,
        season: OptionalEpisodeIndex,
        episode: OptionalEpisodeIndex
    ): Boolean

    suspend fun updateRoomStatus(roomId: Uuid, status: WatchRoomStatus)

    suspend fun addParticipant(
        roomId: Uuid,
        userId: Uuid,
        role: WatchRoomParticipantRole
    ): Boolean

    suspend fun removeParticipant(roomId: Uuid, userId: Uuid): Boolean

    suspend fun transferHost(roomId: Uuid, newHostUserId: Uuid): Boolean
}
