package org.ensodai.avalonmediacard.feature.watchparty.infrastructure

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.contract.common.WatchRoomId
import org.ensodai.avalonmediacard.contract.model.CreateRoomRequest
import org.ensodai.avalonmediacard.contract.model.MediaImageType
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.WatchRoomDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.ensodai.avalonmediacard.contract.model.WatchRoomPlaybackState
import org.ensodai.avalonmediacard.contract.model.WatchRoomStatus
import org.ensodai.avalonmediacard.contract.model.WatchRoomSummaryDto
import org.ensodai.avalonmediacard.contract.utils.toProxyImageUrl
import org.ensodai.avalonmediacard.database.MediaImageTable
import org.ensodai.avalonmediacard.database.MediaTable
import org.ensodai.avalonmediacard.database.MediaTranslationTable
import org.ensodai.avalonmediacard.database.UserTable
import org.ensodai.avalonmediacard.database.WatchRoomParticipantTable
import org.ensodai.avalonmediacard.database.WatchRoomTable
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.selectAll

internal fun insertWatchRoomAndHost(
    newRoomId: Uuid,
    roomTitle: String,
    internalMediaId: Uuid,
    hostUserId: Uuid,
    pin: String,
    request: CreateRoomRequest
): WatchRoomParticipantDto {
    WatchRoomTable.insert {
        it[id] = newRoomId
        it[title] = roomTitle
        it[mediaId] = internalMediaId
        it[mediaType] = request.mediaType
        it[currentSeason] = request.season
        it[currentEpisode] = request.episode
        it[lastPositionSeconds] = request.startPositionSeconds
        it[this.hostUserId] = hostUserId
        it[sourceType] = request.sourceType
        it[sourceId] = request.sourceId
        it[joinPin] = pin
        it[controlMode] = request.controlMode
        it[status] = WatchRoomStatus.ACTIVE
        it[isPrivate] = request.isPrivate
    }
    WatchRoomParticipantTable.insertIgnore {
        it[id] = Uuid.random()
        it[roomId] = newRoomId
        it[userId] = hostUserId
        it[role] = WatchRoomParticipantRole.HOST
    }
    val hostUsername = UserTable.selectAll()
        .where { UserTable.id eq hostUserId }
        .map { it[UserTable.username] }
        .singleOrNull() ?: "Хост"
    return WatchRoomParticipantDto(
        userId = UserId(hostUserId),
        username = hostUsername,
        role = WatchRoomParticipantRole.HOST,
        isOnline = true,
        playbackState = WatchRoomPlaybackState.READY
    )
}

internal fun ensureMediaRecord(request: CreateRoomRequest): Uuid {
    val existing = MediaTable.selectAll()
        .where { MediaTable.externalId eq request.mediaId }
        .limit(1)
        .map { it[MediaTable.id].value }
        .singleOrNull()
    if (existing != null) return existing

    MediaTable.insertIgnore {
        it[id] = Uuid.random()
        it[catalogId] = "tmdb"
        it[externalId] = request.mediaId
        it[mediaType] = if (request.mediaType == MediaType.MOVIE) "movie" else "tv"
    }
    return MediaTable.selectAll()
        .where { MediaTable.externalId eq request.mediaId }
        .limit(1)
        .map { it[MediaTable.id].value }
        .single()
}

internal fun ensureDefaultMediaTranslation(internalMediaId: Uuid, reqMediaTitle: String?, existingTitle: String?) {
    if (reqMediaTitle.isNullOrBlank() || existingTitle != null) return
    MediaTranslationTable.insertIgnore {
        it[id] = Uuid.random()
        it[mediaId] = internalMediaId
        it[language] = "ru"
        it[title] = reqMediaTitle
    }
}

internal fun loadWatchRoomParticipants(roomId: Uuid, isOnline: Boolean): List<WatchRoomParticipantDto> =
    (WatchRoomParticipantTable innerJoin UserTable)
        .selectAll()
        .where { WatchRoomParticipantTable.roomId eq roomId }
        .map { row ->
            WatchRoomParticipantDto(
                userId = UserId(row[WatchRoomParticipantTable.userId]),
                username = row[UserTable.username],
                role = row[WatchRoomParticipantTable.role],
                isOnline = isOnline,
                playbackState = WatchRoomPlaybackState.READY
            )
        }

internal fun loadParticipantsByRoom(roomIds: List<Uuid>): Map<Uuid, List<WatchRoomParticipantDto>> =
    (WatchRoomParticipantTable innerJoin UserTable)
        .selectAll()
        .where { WatchRoomParticipantTable.roomId inList roomIds }
        .groupBy { it[WatchRoomParticipantTable.roomId].value }
        .mapValues { (_, rows) ->
            rows.map { partRow ->
                WatchRoomParticipantDto(
                    userId = UserId(partRow[WatchRoomParticipantTable.userId]),
                    username = partRow[UserTable.username],
                    role = partRow[WatchRoomParticipantTable.role],
                    isOnline = false,
                    playbackState = WatchRoomPlaybackState.READY
                )
            }
        }

internal fun loadWatchRoomMediaMeta(internalMediaIds: Collection<Uuid>): Pair<Map<Uuid, String>, Map<Uuid, String>> {
    if (internalMediaIds.isEmpty()) return emptyMap<Uuid, String>() to emptyMap<Uuid, String>()
    val backdrops = MediaImageTable.selectAll()
        .where {
            (MediaImageTable.mediaId inList internalMediaIds) and
                (MediaImageTable.imageType inList listOf(MediaImageType.BACKDROP, MediaImageType.POSTER))
        }
        .groupBy { it[MediaImageTable.mediaId].value }
        .mapValues { (_, images) ->
            val backdrop = images.firstOrNull { it[MediaImageTable.imageType] == MediaImageType.BACKDROP }
            val poster = images.firstOrNull { it[MediaImageTable.imageType] == MediaImageType.POSTER }
            (backdrop ?: poster)?.get(MediaImageTable.url)?.toProxyImageUrl("w1280").orEmpty()
        }
        .filterValues { it.isNotBlank() }

    val titles = MediaTranslationTable.selectAll()
        .where { MediaTranslationTable.mediaId inList internalMediaIds }
        .groupBy { it[MediaTranslationTable.mediaId].value }
        .mapValues { (_, trans) ->
            trans.firstOrNull { it[MediaTranslationTable.language] == "ru" }?.get(MediaTranslationTable.title)
                ?: trans.firstOrNull()?.get(MediaTranslationTable.title).orEmpty()
        }
        .filterValues { it.isNotBlank() }

    return backdrops to titles
}

internal fun mapToWatchRoomDto(
    row: ResultRow,
    participants: List<WatchRoomParticipantDto>,
    backdropUrl: String? = null,
    mediaTitle: String? = null
): WatchRoomDto = WatchRoomDto(
    id = WatchRoomId(row[WatchRoomTable.id].value),
    title = row[WatchRoomTable.title],
    mediaId = row[MediaTable.externalId],
    mediaType = row[WatchRoomTable.mediaType],
    currentSeason = row[WatchRoomTable.currentSeason],
    currentEpisode = row[WatchRoomTable.currentEpisode],
    lastPositionSeconds = row[WatchRoomTable.lastPositionSeconds],
    hostUserId = UserId(row[WatchRoomTable.hostUserId]),
    sourceType = row[WatchRoomTable.sourceType],
    sourceId = row[WatchRoomTable.sourceId],
    joinPin = row[WatchRoomTable.joinPin],
    controlMode = row[WatchRoomTable.controlMode],
    status = row[WatchRoomTable.status],
    isPrivate = row[WatchRoomTable.isPrivate],
    participants = participants,
    backdropUrl = backdropUrl,
    mediaTitle = mediaTitle
)

internal fun mapToWatchRoomSummaryDto(
    row: ResultRow,
    participants: List<WatchRoomParticipantDto>,
    isHost: Boolean,
    backdropUrl: String?,
    mediaTitle: String?
): WatchRoomSummaryDto = WatchRoomSummaryDto(
    id = WatchRoomId(row[WatchRoomTable.id].value),
    title = row[WatchRoomTable.title],
    mediaId = row[MediaTable.externalId],
    mediaType = row[WatchRoomTable.mediaType],
    currentSeason = row[WatchRoomTable.currentSeason],
    currentEpisode = row[WatchRoomTable.currentEpisode],
    lastPositionSeconds = row[WatchRoomTable.lastPositionSeconds],
    joinPin = if (isHost) row[WatchRoomTable.joinPin] else null,
    participants = participants,
    isHost = isHost,
    status = row[WatchRoomTable.status],
    sourceType = row[WatchRoomTable.sourceType],
    sourceId = row[WatchRoomTable.sourceId],
    backdropUrl = backdropUrl,
    mediaTitle = mediaTitle
)
