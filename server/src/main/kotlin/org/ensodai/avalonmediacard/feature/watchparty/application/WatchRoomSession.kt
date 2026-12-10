package org.ensodai.avalonmediacard.feature.watchparty.application

import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.ensodai.avalonmediacard.contract.auth.AuthState
import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.contract.model.LobbyEvent
import org.ensodai.avalonmediacard.contract.model.RoomPlaybackCommand
import org.ensodai.avalonmediacard.contract.model.WatchParticipantIntent
import org.ensodai.avalonmediacard.contract.model.WatchRoomChatMessageDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomControlMode
import org.ensodai.avalonmediacard.contract.model.WatchRoomEvent
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.ensodai.avalonmediacard.contract.model.WatchRoomPhase
import org.ensodai.avalonmediacard.contract.model.WatchRoomPlaybackState
import org.ensodai.avalonmediacard.contract.model.WatchRoomStatus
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
    private val onHostMigrated: suspend (newHostUserId: Uuid) -> Unit = {},
    val onRoomStateChanged: (roomId: Uuid) -> Unit = {},
    val mode: RoomMode = RoomMode.PARTY,
    torrServerPinger: TorrServerKeepAlivePinger? = null
) {
    private val mutex = Mutex()

    var sourceType: String? = initialSourceType
        private set
    var sourceId: String? = initialSourceId
        private set

    private val chatStore = WatchRoomChatStore()
    private val roster = WatchRoomRoster(roomId, mode)
    private val eventBus = WatchRoomEventBus(roomId, mode, onRoomStateChanged)
    private val syncState = TrueSyncState(roomId, scope, mutex, eventBus, roster, onProgressChanged)
    private val bufferingCoordinator = TrueSyncBufferingCoordinator(roomId, mode, scope, mutex, syncState)
    private val commandHandler = TrueSyncCommandHandler(roomId, mode, syncState, bufferingCoordinator, chatStore)
    private val torrServerTracker = TorrServerKeepAliveTracker(roomId, mode, scope, mutex, torrServerPinger)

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

    fun createEventsFlow(
        user: AuthState.Authorized,
        @Suppress("UNUSED_PARAMETER") connectionId: Uuid
    ): Flow<WatchRoomEvent> = eventBus.createEventsFlow(
        user = user,
        syncStateProvider = ::getCurrentSyncState,
        participantsProvider = ::getParticipantList,
        chatSnapshotProvider = {
            WatchRoomEvent.ChatHistorySnapshot(
                season = currentSeason,
                episode = currentEpisode,
                messages = getChatHistory(currentSeason, currentEpisode)
            )
        }
    )

    fun subscribeLobby(): Flow<LobbyEvent> = eventBus.subscribeLobby(
        snapshotProvider = {
            LobbyEvent.InitialSnapshot(
                roomStatus = WatchRoomStatus.ACTIVE,
                participants = getParticipantList(),
                sourceType = sourceType,
                sourceId = sourceId,
                season = currentSeason,
                episode = currentEpisode
            )
        },
        transitionProvider = {
            if (phase == RoomPhase.PLAYING_IN_SYNC || phase == RoomPhase.STARTING_SCHEDULED) {
                LobbyEvent.TransitionToPlayer(
                    playAtServerTime = Clock.System.now(),
                    season = currentSeason,
                    episode = currentEpisode,
                    startPositionSeconds = getCurrentPositionSeconds()
                )
            } else {
                null
            }
        }
    )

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

    suspend fun handleClientDisconnected(
        userId: Uuid,
        connectionId: Uuid? = null
    ) = mutex.withLock {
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

    suspend fun setLobbyStatus(
        userId: Uuid,
        intent: WatchParticipantIntent,
        isReady: Boolean
    ): Boolean = mutex.withLock {
        if (mode != RoomMode.PARTY) return@withLock true
        val participant = roster.get(userId) ?: return@withLock false
        participant.intent = intent
        participant.isReady = isReady

        eventBus.emitLobbyEvent(LobbyEvent.ParticipantUpdated(participant.toDto()))
        eventBus.emitRoomEvent(WatchRoomEvent.ParticipantsUpdated(roster.participantDtos))
        true
    }

    suspend fun triggerStartPlayback(userId: Uuid): Boolean = mutex.withLock {
        commandHandler.triggerStartPlaybackLocked(userId, controlMode)
    }

    fun getCurrentPositionMs(): Long = syncState.currentPositionMs

    fun isActivelyPlaying(): Boolean = syncState.isActivelyPlaying

    fun getOnlineCount(): Int = roster.onlineCount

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

    suspend fun markParticipantOffline(userId: Uuid) = handleClientDisconnected(userId)

    suspend fun removeParticipant(userId: Uuid) = mutex.withLock {
        roster.removeLocked(userId)
        syncState.bufferingParticipants.remove(userId)
        bufferingCoordinator.reconcileBufferingAfterChangeLocked()
        refreshTorrServerKeepAliveLocked()

        if (mode == RoomMode.PARTY) {
            eventBus.emitLobbyEvent(LobbyEvent.ParticipantRemoved(UserId(userId)))
            eventBus.emitRoomEvent(WatchRoomEvent.ParticipantsUpdated(roster.participantDtos))
            eventBus.notifyRoomStateChanged()

            if (userId == hostUserId) {
                checkHostMigrationLocked()
            }
            if (!roster.isAnyOnline) {
                syncState.autoPauseAndConserveLocked()
            }
        }
    }

    suspend fun handleCommand(userId: Uuid, command: RoomPlaybackCommand): Boolean = mutex.withLock {
        commandHandler.handleCommandLocked(userId, controlMode, command)
    }

    suspend fun sendReaction(userId: Uuid, emoji: String): Boolean {
        if (mode != RoomMode.PARTY) return true
        val participant = roster.get(userId) ?: return false
        eventBus.emitRoomEvent(
            WatchRoomEvent.ReactionTriggered(
                userId = UserId(userId),
                username = participant.username,
                emoji = emoji
            )
        )
        return true
    }

    suspend fun sendChatMessage(
        userId: Uuid,
        text: String,
        playbackPositionMs: Long
    ): Boolean = mutex.withLock {
        if (mode != RoomMode.PARTY) return false
        val participant = roster.get(userId) ?: return false
        val cleanText = text.trim()
        if (cleanText.isBlank() || cleanText.length > MAX_CHAT_MESSAGE_LENGTH) return false

        val message = chatStore.addMessage(
            roomId = roomId,
            senderUserId = userId,
            senderUsername = participant.username,
            senderAvatarUrl = null,
            text = cleanText,
            playbackPositionMs = playbackPositionMs,
            season = currentSeason,
            episode = currentEpisode
        )
        eventBus.emitRoomEvent(WatchRoomEvent.ChatMessageReceived(message))
        return true
    }

    fun getChatHistory(season: Int?, episode: Int?): List<WatchRoomChatMessageDto> =
        chatStore.getHistory(season, episode)

    fun getParticipantList(): List<WatchRoomParticipantDto> = roster.participantDtos

    fun getCurrentSyncState(): WatchRoomEvent.SyncState = syncState.getCurrentSyncState()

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

    private fun refreshTorrServerKeepAliveLocked() {
        torrServerTracker.updateLocked(
            sourceType = sourceType,
            sourceId = sourceId,
            hostUserId = hostUserId,
            isAnyoneOnline = roster::isAnyOnline
        )
    }

    private suspend fun checkHostMigrationLocked() {
        val nextHost = roster.tryMigrateHostLocked(hostUserId) ?: return
        hostUserId = nextHost.userId
        eventBus.emitRoomEvent(WatchRoomEvent.SystemNotice("${nextHost.username} теперь ведущий комнаты."))
        eventBus.emitRoomEvent(WatchRoomEvent.ParticipantsUpdated(roster.participantDtos))
        onHostMigrated(nextHost.userId)
    }

    companion object {
        const val PREPARATION_TIMEOUT_MS = 120_000L
        const val GRACE_PERIOD_MS = 10_000L
        const val START_LEAD_TIME_MS = 1500L
        const val SEEK_LEAD_TIME_MS = 2000L
        const val RESUME_LEAD_TIME_MS = 500L
        private const val MAX_CHAT_MESSAGE_LENGTH = 1000
    }
}
