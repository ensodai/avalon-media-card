package org.ensodai.avalonmediacard.feature.watchparty.application

import kotlin.time.Clock
import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.UserMovieItem
import org.ensodai.avalonmediacard.contract.model.WatchRoomDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantDto
import org.ensodai.avalonmediacard.feature.watchparty.domain.OptionalEpisodeIndex
import org.ensodai.avalonmediacard.feature.watchparty.domain.RoomMode

internal const val DEFAULT_EPISODE_INDEX = 1

internal fun WatchRoomSessionManager.createPartySession(
    roomDto: WatchRoomDto,
    hostUserId: Uuid
): WatchRoomSession {
    return WatchRoomSession(
        roomId = roomDto.id.value,
        mediaId = roomDto.mediaId,
        title = roomDto.title,
        hostUserId = hostUserId,
        controlMode = roomDto.controlMode,
        initialSeason = roomDto.currentSeason,
        initialEpisode = roomDto.currentEpisode,
        initialPositionSeconds = roomDto.lastPositionSeconds,
        initialSourceType = roomDto.sourceType,
        initialSourceId = roomDto.sourceId,
        scope = scope,
        onProgressChanged = { season, episode, posSec ->
            watchRoomRepository.updateRoomProgress(
                roomDto.id.value,
                season?.let(OptionalEpisodeIndex::Value) ?: OptionalEpisodeIndex.Unset,
                episode?.let(OptionalEpisodeIndex::Value) ?: OptionalEpisodeIndex.Unset,
                posSec
            )
            launchParticipantProgressSync(
                roomId = roomDto.id.value,
                mediaId = roomDto.mediaId,
                mediaType = roomDto.mediaType,
                season = season,
                episode = episode,
                posSec = posSec
            )
        },
        onHostMigrated = { newHostId ->
            val _ = watchRoomRepository.transferHost(roomDto.id.value, newHostId)
        },
        onRoomStateChanged = { updatedRoomId -> notifyRoomUpdated(updatedRoomId) },
        mode = RoomMode.PARTY,
        torrServerPinger = torrServerPinger
    )
}

internal fun WatchRoomSessionManager.launchParticipantProgressSync(
    roomId: Uuid,
    mediaId: String,
    mediaType: MediaType,
    season: Int?,
    episode: Int?,
    posSec: Long
) {
    val session = sessions[roomId] ?: return
    val currentParticipants = session.getParticipantList()
    scope.launch {
        try {
            persistParticipantProgress(currentParticipants, mediaId, mediaType, season, episode, posSec)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.warn("Failed to sync watch progress to participants for room {}: {}", roomId, e.message)
        }
    }
}

private suspend fun WatchRoomSessionManager.persistParticipantProgress(
    participants: List<WatchRoomParticipantDto>,
    mediaId: String,
    mediaType: MediaType,
    season: Int?,
    episode: Int?,
    posSec: Long
) {
    val now = Clock.System.now()
    if (mediaType == MediaType.MOVIE) {
        participants.forEach { p ->
            val _ = userMovieRepository.updateUserMovie(
                UserMovieItem(
                    id = Uuid.random(),
                    userId = p.userId.value,
                    catalogId = "tmdb",
                    mediaId = mediaId,
                    mediaType = MediaType.MOVIE,
                    status = MediaStatus.WATCHING,
                    progressSeconds = posSec,
                    durationSeconds = 0L,
                    lastWatchedAt = now,
                    updatedAt = now
                )
            )
        }
    } else {
        val targetSeason = season ?: DEFAULT_EPISODE_INDEX
        val targetEpisode = episode ?: DEFAULT_EPISODE_INDEX
        participants.forEach { p ->
            userEpisodeRepository.saveEpisodeProgress(
                userId = p.userId.value,
                catalogId = "tmdb",
                mediaId = mediaId,
                season = targetSeason,
                episode = targetEpisode,
                progressSeconds = posSec,
                durationSeconds = 0L,
                isWatched = false
            )
        }
    }
}
