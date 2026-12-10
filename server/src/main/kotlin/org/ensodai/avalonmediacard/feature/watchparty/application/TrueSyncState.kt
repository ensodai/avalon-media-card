package org.ensodai.avalonmediacard.feature.watchparty.application

import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.contract.model.WatchRoomEvent
import org.ensodai.avalonmediacard.feature.watchparty.domain.RoomMode
import org.slf4j.LoggerFactory


/**
 * Хранит состояние TrueSync FSM комнаты [WatchRoomSession] и управляет фоновым сохранением прогресса.
 */
internal class TrueSyncState(
    private val roomId: Uuid,
    private val scope: CoroutineScope,
    private val mutex: Mutex,
    internal val eventBus: WatchRoomEventBus,
    internal val roster: WatchRoomRoster,
    private val onProgressChanged: suspend (season: Int?, episode: Int?, positionSeconds: Long) -> Unit
) {
    private val logger = LoggerFactory.getLogger(TrueSyncState::class.java)

    var phase: RoomPhase = RoomPhase.LOBBY
        internal set(value) {
            val changed = field != value
            field = value
            if (changed) {
                if (field != RoomPhase.PLAYING_IN_SYNC) {
                    progressPersistenceJob?.cancel()
                    progressPersistenceJob = null
                }
                eventBus.notifyRoomStateChanged()
            }
        }

    val isPlaying: Boolean
        get() = phase == RoomPhase.PLAYING_IN_SYNC || phase == RoomPhase.STARTING_SCHEDULED

    val currentPositionMs: Long
        get() {
            if (phase != RoomPhase.PLAYING_IN_SYNC) return anchorPositionMs
            val elapsed = (Clock.System.now() - anchorServerTime).inWholeMilliseconds.coerceAtLeast(0L)
            return anchorPositionMs + elapsed
        }

    val currentPositionSeconds: Long
        get() = currentPositionMs / MILLIS_PER_SECOND

    val isActivelyPlaying: Boolean
        get() {
            val activePhase = phase == RoomPhase.PLAYING_IN_SYNC ||
                phase == RoomPhase.STARTING_SCHEDULED ||
                phase == RoomPhase.PARTIAL_BUFFERING
            return activePhase && roster.isAnyOnline
        }

    val activeBufferingParticipants: List<Uuid>
        get() = bufferingParticipants.filter { uid ->
            val participant = roster.get(uid)
            participant != null && participant.isOnline && !participant.isDesynced
        }

    var anchorPositionMs: Long = 0L
        internal set
    var anchorServerTime: Instant = Clock.System.now()
        internal set
    var currentSeason: Int? = null
        internal set
    var currentEpisode: Int? = null
        internal set

    val bufferingParticipants: MutableSet<Uuid> = ConcurrentHashMap.newKeySet()
    var gracePeriodJob: Job? = null
    var scheduledStartJob: Job? = null
    var preparationTimeoutJob: Job? = null
    var progressPersistenceJob: Job? = null

    fun initializePosition(season: Int?, episode: Int?, positionSeconds: Long) {
        currentSeason = season
        currentEpisode = episode
        anchorPositionMs = positionSeconds * MILLIS_PER_SECOND
    }

    fun cancelTrueSyncTimersLocked() {
        scheduledStartJob?.cancel()
        scheduledStartJob = null
        gracePeriodJob?.cancel()
        gracePeriodJob = null
        preparationTimeoutJob?.cancel()
        preparationTimeoutJob = null
    }

    fun cancelAllTimersLocked() {
        cancelTrueSyncTimersLocked()
        progressPersistenceJob?.cancel()
        progressPersistenceJob = null
    }

    fun getCurrentSyncState(triggeredByUserId: Uuid? = null): WatchRoomEvent.SyncState =
        WatchRoomEvent.SyncState(
            isPlaying = isPlaying,
            anchorPositionMs = anchorPositionMs,
            anchorServerTime = anchorServerTime,
            season = currentSeason,
            episode = currentEpisode,
            triggeredByUserId = triggeredByUserId?.let(::UserId)
        )

    fun emitCurrentSyncState(triggeredByUserId: Uuid?) {
        eventBus.tryEmitSyncState(getCurrentSyncState(triggeredByUserId), triggeredByUserId)
    }

    suspend fun persistProgressLocked(positionSeconds: Long = anchorPositionMs / MILLIS_PER_SECOND) {
        onProgressChanged(currentSeason, currentEpisode, positionSeconds)
    }

    fun persistProgressAsync() {
        scope.launch {
            onProgressChanged(currentSeason, currentEpisode, anchorPositionMs / MILLIS_PER_SECOND)
        }
    }

    fun autoPauseAndConserveLocked() {
        if (phase == RoomPhase.LOBBY) return
        anchorPositionMs = currentPositionMs
        anchorServerTime = Clock.System.now()
        cancelTrueSyncTimersLocked()
        bufferingParticipants.clear()
        phase = RoomPhase.LOBBY
        logger.info(
            "[TrueSync:Server] Room {}: All participants disconnected. " +
                "Auto-pausing at {} ms and conserving state in LOBBY.",
            roomId,
            anchorPositionMs
        )
        persistProgressAsync()
        emitCurrentSyncState(null)
    }

    fun startPeriodicProgressPersistenceLocked(mode: RoomMode) {
        if (mode != RoomMode.PARTY) return
        progressPersistenceJob?.cancel()
        progressPersistenceJob = scope.launch {
            var syncTicks = 0
            while (isActive) {
                delay(PROGRESS_PERSIST_INTERVAL_MS)
                mutex.withLock {
                    if (phase == RoomPhase.PLAYING_IN_SYNC) {
                        persistProgressLocked(currentPositionSeconds)
                        syncTicks++
                        if (syncTicks >= SUMMARY_NOTIFY_INTERVAL_TICKS) {
                            syncTicks = 0
                            eventBus.notifyRoomStateChanged()
                        }
                    }
                }
            }
        }
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1000L
        const val PROGRESS_PERSIST_INTERVAL_MS = 5000L
        const val SUMMARY_NOTIFY_INTERVAL_TICKS = 12
    }
}
