package org.ensodai.avalonmediacard.feature.watchparty.application

import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.ensodai.avalonmediacard.contract.model.WatchRoomEvent
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.slf4j.LoggerFactory


/**
 * Управляет таймаутами подготовки видео и grace-period буферизации участников TrueSync.
 * Все методы с суффиксом Locked вызываются под [mutex] сессии.
 */
internal class TrueSyncWatchdog(
    private val roomId: Uuid,
    private val scope: CoroutineScope,
    private val mutex: Mutex,
    private val state: TrueSyncState,
    private val schedulePrerollLocked: (targetStart: Instant, targetPosMs: Long, causedByUserId: Uuid?) -> Unit
) {
    private val logger = LoggerFactory.getLogger(TrueSyncWatchdog::class.java)

    suspend fun reconcileBufferingAfterChangeLocked() {
        if (state.phase == RoomPhase.PREPARING) {
            checkMediaPreparationResolvedLocked()
        } else {
            checkBufferingResolvedLocked()
        }
    }

    suspend fun checkMediaPreparationResolvedLocked() {
        if (state.phase != RoomPhase.PREPARING) return

        if (state.roster.isAnyOnline && state.bufferingParticipants.isEmpty()) {
            state.preparationTimeoutJob?.cancel()
            state.preparationTimeoutJob = null
            val targetStart = Clock.System.now() + WatchRoomSession.START_LEAD_TIME_MS.milliseconds
            logger.info(
                "[TrueSync:Server] Room {}: All participants READY in PREPARING phase! " +
                    "Scheduling synchronized start at {}",
                roomId,
                targetStart
            )
            schedulePrerollLocked(targetStart, state.anchorPositionMs, null)
            state.eventBus.emitRoomEvent(
                WatchRoomEvent.SystemNotice("Все участники готовы! Старт воспроизведения через 1.5 секунды.")
            )
            state.eventBus.emitRoomEvent(WatchRoomEvent.ParticipantsUpdated(state.roster.participantDtos))
            return
        }

        val total = state.roster.activeNotDesyncedCount
        val readyCount = (total - state.bufferingParticipants.size).coerceAtLeast(0)
        val unreadyNames = state.roster.namesFor(state.bufferingParticipants)
        logger.info(
            "[TrueSync:Server] Room {}: Media preparation in progress: {}/{} ready. Waiting for: {}",
            roomId,
            readyCount,
            total,
            unreadyNames
        )
        state.eventBus.emitRoomEvent(
            WatchRoomEvent.SystemNotice("Подготовка видео: $readyCount/$total готовы ($unreadyNames загружает...)")
        )
        state.eventBus.emitRoomEvent(WatchRoomEvent.ParticipantsUpdated(state.roster.participantDtos))
    }

    fun startPreparationTimeoutLocked() {
        state.preparationTimeoutJob?.cancel()
        state.preparationTimeoutJob = scope.launch {
            delay(WatchRoomSession.PREPARATION_TIMEOUT_MS)
            mutex.withLock {
                onPreparationTimeoutExpiredLocked()
            }
        }
    }

    private suspend fun onPreparationTimeoutExpiredLocked() {
        if (state.phase != RoomPhase.PREPARING) return
        if (!state.roster.isAnyOnline) {
            state.autoPauseAndConserveLocked()
        } else {
            val unready = state.bufferingParticipants.filter { uid ->
                val participant = state.roster.get(uid)
                participant != null && !participant.isDesynced
            }
            if (unready.isNotEmpty()) {
                markUnreadyPreparationTimeoutLocked(unready)
            }
        }
    }

    private suspend fun markUnreadyPreparationTimeoutLocked(unready: List<Uuid>) {
        val names = state.roster.namesFor(unready)
        logger.warn(
            "[TrueSync:Server] Room {}: Preparation watchdog timeout ({}s) expired for: {}. Marking desynced.",
            roomId,
            WatchRoomSession.PREPARATION_TIMEOUT_MS / MILLIS_PER_SECOND,
            names
        )
        unready.forEach { uid -> state.roster.get(uid)?.isDesynced = true }
        state.bufferingParticipants.clear()
        state.preparationTimeoutJob = null

        val targetStart = Clock.System.now() + WatchRoomSession.START_LEAD_TIME_MS.milliseconds
        schedulePrerollLocked(targetStart, state.anchorPositionMs, null)
        state.eventBus.emitRoomEvent(
            WatchRoomEvent.SystemNotice("Старт воспроизведения. $names продолжит просмотр после завершения загрузки.")
        )
        state.eventBus.emitRoomEvent(WatchRoomEvent.ParticipantsUpdated(state.roster.participantDtos))
    }

    suspend fun checkBufferingResolvedLocked() {
        if (state.phase != RoomPhase.PARTIAL_BUFFERING) return
        if (state.activeBufferingParticipants.isNotEmpty()) return

        logger.info(
            "[TrueSync:Server] Room {}: All buffering participants ready in PARTIAL_BUFFERING. Resuming playback!",
            roomId
        )
        state.gracePeriodJob?.cancel()
        state.gracePeriodJob = null
        state.bufferingParticipants.clear()

        val targetStart = Clock.System.now() + WatchRoomSession.RESUME_LEAD_TIME_MS.milliseconds
        schedulePrerollLocked(targetStart, state.anchorPositionMs, null)
        state.eventBus.emitRoomEvent(
            WatchRoomEvent.SystemNotice("Все зрители готовы. Возобновляем воспроизведение!")
        )
    }

    fun startGracePeriodTimerLocked() {
        state.gracePeriodJob?.cancel()
        state.gracePeriodJob = scope.launch {
            delay(WatchRoomSession.GRACE_PERIOD_MS)
            mutex.withLock {
                onGracePeriodExpiredLocked()
            }
        }
    }

    private suspend fun onGracePeriodExpiredLocked() {
        if (state.phase != RoomPhase.PARTIAL_BUFFERING) return
        val activeBuffering = state.activeBufferingParticipants
        if (activeBuffering.isEmpty()) return

        val bufferingHost = activeBuffering
            .mapNotNull { state.roster.get(it) }
            .firstOrNull { it.role == WatchRoomParticipantRole.HOST }
        if (bufferingHost != null) {
            holdGraceForHostLocked(bufferingHost.username)
        } else {
            desyncStalledViewersLocked(activeBuffering)
        }
    }

    private suspend fun holdGraceForHostLocked(hostUsername: String) {
        logger.warn(
            "[TrueSync:Server] Room {}: Host ({}) is still buffering after grace period. Holding room in pause.",
            roomId,
            hostUsername
        )
        state.eventBus.emitRoomEvent(
            WatchRoomEvent.SystemNotice("Ожидаем хоста ($hostUsername): загрузка видео продолжается...")
        )
        startGracePeriodTimerLocked()
    }

    private suspend fun desyncStalledViewersLocked(activeBuffering: List<Uuid>) {
        val names = state.roster.namesFor(activeBuffering)
        logger.warn(
            "[TrueSync:Server] Room {}: Grace period expired for participants: {}. Marking desynced.",
            roomId,
            names
        )
        activeBuffering.forEach { uid -> state.roster.get(uid)?.isDesynced = true }
        state.bufferingParticipants.clear()
        state.gracePeriodJob = null

        val targetStart = Clock.System.now() + WatchRoomSession.RESUME_LEAD_TIME_MS.milliseconds
        schedulePrerollLocked(targetStart, state.anchorPositionMs, null)
        state.eventBus.emitRoomEvent(
            WatchRoomEvent.SystemNotice(
                "Возобновляем воспроизведение. $names продолжит просмотр после завершения загрузки."
            )
        )
        state.eventBus.emitRoomEvent(WatchRoomEvent.ParticipantsUpdated(state.roster.participantDtos))
    }

    private companion object {
        const val MILLIS_PER_SECOND = 1000L
    }
}
