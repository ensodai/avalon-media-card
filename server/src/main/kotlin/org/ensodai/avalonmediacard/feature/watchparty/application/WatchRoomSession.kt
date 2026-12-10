package org.ensodai.avalonmediacard.feature.watchparty.application

import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.contract.model.LobbyEvent
import org.ensodai.avalonmediacard.contract.model.WatchParticipantIntent
import org.ensodai.avalonmediacard.contract.model.WatchRoomControlMode
import org.ensodai.avalonmediacard.contract.model.WatchRoomEvent
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.ensodai.avalonmediacard.contract.model.WatchRoomPhase
import org.ensodai.avalonmediacard.contract.model.WatchRoomPlaybackState
import org.ensodai.avalonmediacard.feature.watchparty.domain.RoomMode
import org.ensodai.avalonmediacard.service.TorrServerKeepAlivePinger

/**
 * Модель активного участника комнаты в оперативной памяти сервера.
 */
data class ActiveParticipant(
    val userId: Uuid,
    val username: String,
    var role: WatchRoomParticipantRole,
    var isOnline: Boolean = false,
    var playbackState: WatchRoomPlaybackState = WatchRoomPlaybackState.OFFLINE,
    var isReady: Boolean = false,
    var intent: WatchParticipantIntent = WatchParticipantIntent.WATCHING_ATTENTIVELY,
    var lastPingAt: Long = Clock.System.now().toEpochMilliseconds(),
    var isDesynced: Boolean = false
) {
    fun toDto() = WatchRoomParticipantDto(
        userId = UserId(userId),
        username = username,
        role = role,
        isOnline = isOnline,
        playbackState = playbackState,
        isReady = isReady,
        intent = intent
    )
}

typealias RoomPhase = WatchRoomPhase

/**
 * Фасад In-Memory сессии воспроизведения / Watch Party.
 * Координирует работу реестра участников, шины событий, TrueSync FSM и keep-alive TorrServer под единым [mutex].
 */
class WatchRoomSession(
    val roomId: Uuid,
    val mediaId: String,
    val title: String,
    var hostUserId: Uuid,
    var controlMode: WatchRoomControlMode = WatchRoomControlMode.HOST_ONLY,
    initialSeason: Int? = null,
    initialEpisode: Int? = null,
    initialPositionSeconds: Long = 0L,
    val initialSourceType: String? = null,
    val initialSourceId: String? = null,
    scope: CoroutineScope,
    onProgressChanged: suspend (season: Int?, episode: Int?, positionSeconds: Long) -> Unit = { _, _, _ -> },
    internal val onHostMigrated: suspend (newHostUserId: Uuid) -> Unit = {},
    val onRoomStateChanged: (roomId: Uuid) -> Unit = {},
    val mode: RoomMode = RoomMode.PARTY,
    torrServerPinger: TorrServerKeepAlivePinger? = null
) {
    internal val mutex = Mutex()

    var sourceType: String? = initialSourceType
        private set
    var sourceId: String? = initialSourceId
        private set

    internal val chatStore = WatchRoomChatStore()
    internal val roster = WatchRoomRoster(roomId, mode)
    internal val eventBus = WatchRoomEventBus(roomId, mode, onRoomStateChanged)
    internal val syncState = TrueSyncState(roomId, scope, mutex, eventBus, roster, onProgressChanged)
    internal val bufferingCoordinator = TrueSyncBufferingCoordinator(roomId, mode, scope, mutex, syncState)
    internal val commandHandler = TrueSyncCommandHandler(roomId, mode, syncState, bufferingCoordinator, chatStore)
    internal val torrServerTracker = TorrServerKeepAliveTracker(roomId, mode, scope, mutex, torrServerPinger)

    val phase: RoomPhase
        get() = syncState.phase
    val isPlaying: Boolean
        get() = syncState.isPlaying
    val anchorPositionMs: Long
        get() = syncState.anchorPositionMs
    val anchorServerTime: Instant
        get() = syncState.anchorServerTime
    val currentSeason: Int?
        get() = syncState.currentSeason
    val currentEpisode: Int?
        get() = syncState.currentEpisode
    val events: Flow<WatchRoomEvent>
        get() = eventBus.events
    val lobbyEvents: Flow<LobbyEvent>
        get() = eventBus.lobbyEvents

    init {
        syncState.initializePosition(initialSeason, initialEpisode, initialPositionSeconds)
        if (mode == RoomMode.PARTY) {
            syncState.emitCurrentSyncState(null)
        }
    }

    suspend fun updateSource(
        newSourceType: String,
        newSourceId: String,
        newSourceName: String? = null,
        newSeason: Int? = null,
        newEpisode: Int? = null
    ) = mutex.withLock {
        sourceType = newSourceType
        sourceId = newSourceId
        if (newSeason != null) syncState.currentSeason = newSeason
        if (newEpisode != null) syncState.currentEpisode = newEpisode
        refreshTorrServerKeepAliveLocked()

        if (mode == RoomMode.PARTY) {
            eventBus.emitLobbyEvent(
                LobbyEvent.SourceUpdated(
                    sourceType = newSourceType,
                    sourceId = newSourceId,
                    sourceName = newSourceName,
                    season = newSeason ?: currentSeason,
                    episode = newEpisode ?: currentEpisode
                )
            )
            eventBus.notifyRoomStateChanged()
        }
    }

    suspend fun handleClientConnected(
        userId: Uuid,
        username: String,
        role: WatchRoomParticipantRole,
        connectionId: Uuid = Uuid.random()
    ): WatchRoomParticipantDto = mutex.withLock {
        val outcome = roster.markOnlineConnectedLocked(userId, username, role, connectionId, phase)
        if (outcome.shouldMarkBuffering) {
            syncState.bufferingParticipants.add(userId)
        }
        refreshTorrServerKeepAliveLocked()

        val dto = outcome.participant.toDto()
        if (mode == RoomMode.PARTY) {
            eventBus.emitLobbyEvent(LobbyEvent.ParticipantUpdated(dto))
            eventBus.emitRoomEvent(WatchRoomEvent.ParticipantsUpdated(roster.participantDtos))
            eventBus.notifyRoomStateChanged()
        }
        dto
    }

    suspend fun handleClientDisconnected(userId: Uuid, connectionId: Uuid? = null) = mutex.withLock {
        val disconnected = roster.disconnectLocked(userId, connectionId) ?: return@withLock
        if (phase != RoomPhase.PREPARING) {
            syncState.bufferingParticipants.remove(userId)
        }
        if (mode == RoomMode.PARTY) {
            bufferingCoordinator.reconcileBufferingAfterChangeLocked()
            eventBus.emitLobbyEvent(LobbyEvent.ParticipantUpdated(disconnected.toDto()))
            eventBus.emitRoomEvent(WatchRoomEvent.ParticipantsUpdated(roster.participantDtos))
            eventBus.notifyRoomStateChanged()
        }

        refreshTorrServerKeepAliveLocked()
        if (!roster.isAnyOnline && mode == RoomMode.PARTY) {
            syncState.autoPauseAndConserveLocked()
        }
    }

    fun getCurrentPositionSeconds(): Long = syncState.currentPositionSeconds

    suspend fun addOrUpdateParticipant(
        userId: Uuid,
        username: String,
        role: WatchRoomParticipantRole,
        isOnline: Boolean = false
    ): List<WatchRoomParticipantDto> = mutex.withLock {
        val participant = roster.upsertLocked(userId, username, role, isOnline)
        refreshTorrServerKeepAliveLocked()
        val dtoList = roster.participantDtos
        if (mode == RoomMode.PARTY) {
            participant?.let { eventBus.emitLobbyEvent(LobbyEvent.ParticipantUpdated(it.toDto())) }
            eventBus.emitRoomEvent(WatchRoomEvent.ParticipantsUpdated(dtoList))
            eventBus.notifyRoomStateChanged()
        }
        dtoList
    }

    suspend fun removeParticipant(userId: Uuid) = mutex.withLock {
        roster.removeLocked(userId)
        syncState.bufferingParticipants.remove(userId)
        bufferingCoordinator.reconcileBufferingAfterChangeLocked()
        refreshTorrServerKeepAliveLocked()
        if (mode == RoomMode.PARTY) {
            eventBus.emitLobbyEvent(LobbyEvent.ParticipantRemoved(UserId(userId)))
            eventBus.emitRoomEvent(WatchRoomEvent.ParticipantsUpdated(roster.participantDtos))
            eventBus.notifyRoomStateChanged()
            if (userId == hostUserId) checkHostMigrationLocked()
            if (!roster.isAnyOnline) syncState.autoPauseAndConserveLocked()
        }
    }

    fun getParticipantList(): List<WatchRoomParticipantDto> = roster.participantDtos

    suspend fun flushProgress() = mutex.withLock {
        syncState.persistProgressLocked(getCurrentPositionSeconds())
    }

    suspend fun close() = mutex.withLock {
        torrServerTracker.closeLocked()
        syncState.cancelAllTimersLocked()
        roster.clearConnectionsLocked()
        chatStore.clearAll()
        eventBus.emitClosedNotices()
    }

    companion object {
        const val PREPARATION_TIMEOUT_MS = 120_000L
        const val GRACE_PERIOD_MS = 10_000L
        const val START_LEAD_TIME_MS = 1500L
        const val SEEK_LEAD_TIME_MS = 2000L
        const val RESUME_LEAD_TIME_MS = 500L
    }
}
