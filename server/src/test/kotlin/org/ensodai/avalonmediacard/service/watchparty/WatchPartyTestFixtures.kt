package org.ensodai.avalonmediacard.service.watchparty

import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineScope
import org.ensodai.avalonmediacard.contract.auth.AuthState
import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.contract.common.WatchRoomId
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.UserRole
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomPhase
import org.ensodai.avalonmediacard.contract.model.WatchRoomStatus
import org.ensodai.avalonmediacard.contract.model.WatchRoomSummaryDto
import org.ensodai.avalonmediacard.feature.library.infrastructure.UserEpisodeRepository
import org.ensodai.avalonmediacard.feature.library.infrastructure.UserMovieRepository
import org.ensodai.avalonmediacard.feature.watchparty.application.WatchRoomSessionManager
import org.ensodai.avalonmediacard.feature.watchparty.domain.WatchRoomRepository

internal fun createTestAuthUser(name: String, id: Uuid = Uuid.random()): AuthState.Authorized =
    AuthState.Authorized(userId = UserId(id), username = name, role = UserRole.USER)

@Suppress("LongParameterList")
internal fun createTestRoomSummary(
    roomId: Uuid,
    title: String,
    mediaId: String,
    mediaType: MediaType,
    participants: List<WatchRoomParticipantDto>,
    currentSeason: Int? = 1,
    currentEpisode: Int? = 1,
    lastPositionSeconds: Long = 0L,
    status: WatchRoomStatus = WatchRoomStatus.ACTIVE,
    isHost: Boolean = true
): WatchRoomSummaryDto = WatchRoomSummaryDto(
    id = WatchRoomId(roomId),
    title = title,
    mediaId = mediaId,
    mediaType = mediaType,
    currentSeason = currentSeason,
    currentEpisode = currentEpisode,
    lastPositionSeconds = lastPositionSeconds,
    status = status,
    phase = WatchRoomPhase.LOBBY,
    participants = participants,
    isHost = isHost
)

internal fun createTestSessionManager(
    repo: WatchRoomRepository,
    scope: CoroutineScope? = null
): WatchRoomSessionManager = if (scope != null) {
    WatchRoomSessionManager(
        watchRoomRepository = repo,
        userMovieRepository = UserMovieRepository(),
        userEpisodeRepository = UserEpisodeRepository(),
        scope = scope
    )
} else {
    WatchRoomSessionManager(
        watchRoomRepository = repo,
        userMovieRepository = UserMovieRepository(),
        userEpisodeRepository = UserEpisodeRepository()
    )
}
