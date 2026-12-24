package org.ensodai.avalonmediacard.core.player.watchparty

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.ensodai.avalonmediacard.contract.common.WatchRoomId
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.model.RoomPlaybackCommand
import org.ensodai.avalonmediacard.contract.model.WatchRoomEvent
import org.ensodai.avalonmediacard.contract.rpc.WatchPartyRpcService
import org.ensodai.avalonmediacard.core.PlaybackController
import org.ensodai.avalonmediacard.core.getCurrentPositionMs
import kotlin.math.abs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlin.uuid.Uuid

class ClientSyncController(
    val roomId: Uuid,
    var underlyingController: PlaybackController,
    val clockSync: ClockSyncService,
    val rpcService: WatchPartyRpcService,
    val coroutineScope: CoroutineScope
) {
    private val logger = AppLogging.logger("ClientSyncController")
    private val typedRoomId = WatchRoomId(roomId)

    var isAwaitingNewStream: Boolean = false
        internal set

    var latestSyncState: WatchRoomEvent.SyncState? = null
        private set

    val isPrerolling: Boolean
        get() = driftProcessor.isPrerolling

    var isAttached: Boolean = false
        private set

    var onEpisodeChangeRequested: ((season: Int?, episode: Int?) -> Unit)? = null

    private val mutableRoomEvents =
        MutableSharedFlow<WatchRoomEvent>(extraBufferCapacity = ROOM_EVENTS_CAPACITY)
    val roomEvents: SharedFlow<WatchRoomEvent> = mutableRoomEvents.asSharedFlow()

    var lastHardSeekTime: Instant? = null
        internal set

    private val driftProcessor: SyncDriftProcessor = SyncDriftProcessor(
        typedRoomId = typedRoomId,
        clockSync = clockSync,
        rpcService = rpcService,
        coroutineScope = coroutineScope,
        controllerProvider = { underlyingController },
        onLastSeekUpdated = { lastHardSeekTime = it },
        lastSeekProvider = { lastHardSeekTime },
        onPrerollBufferStalled = { telemetry.markBufferingStalled() }
    )

    private val telemetry: SyncRoomTelemetry = SyncRoomTelemetry(
        roomId = roomId.toString(),
        typedRoomId = typedRoomId,
        rpcService = rpcService,
        coroutineScope = coroutineScope,
        controllerProvider = { underlyingController },
        isAwaitingNewStream = { isAwaitingNewStream },
        isPrerolling = { driftProcessor.isPrerolling },
        latestSyncState = { latestSyncState },
        onStartDriftLoop = { driftProcessor.startDriftLoop { latestSyncState } },
        onSafeSeek = { sec, reason -> driftProcessor.safeSeek(sec, reason) },
        onRoomEvent = { event ->
            mutableRoomEvents.emit(event)
            if (event is WatchRoomEvent.SyncState) handleSyncState(event)
        }
    )

    fun updateUnderlyingController(newController: PlaybackController) {
        logger.i { "[TrueSync:Client] Updating underlyingController for room $roomId" }
        underlyingController = newController
        isAwaitingNewStream = false
        telemetry.resetStateOnControllerChange()
        latestSyncState?.let { handleSyncState(it) }
    }

    fun start() {
        if (isAttached) return
        isAttached = true
        val _ = clockSync.startPeriodicSync(coroutineScope)
        telemetry.start()
        logger.i { "TrueSync started for room $roomId" }
    }

    fun stop() {
        isAttached = false
        telemetry.stop()
        driftProcessor.cancelAll()
        clockSync.stopPeriodicSync()
        lastHardSeekTime = null
        isAwaitingNewStream = false
        underlyingController.setPlaybackRate(SyncDriftProcessor.NORMAL_PLAYBACK_RATE)
        logger.i { "TrueSync stopped for room $roomId" }
    }

    fun handleSyncState(syncState: WatchRoomEvent.SyncState) {
        if (detectEpisodeTransition(latestSyncState, syncState)) {
            logger.i {
                "[TrueSync:Client] Episode changed -> S${syncState.season ?: "none"}E${syncState.episode ?: "none"}"
            }
            isAwaitingNewStream = true
            telemetry.markEpisodeTransition()
            driftProcessor.cancelAll()
            underlyingController.pause()
            underlyingController.setPlaybackRate(SyncDriftProcessor.NORMAL_PLAYBACK_RATE)
            onEpisodeChangeRequested?.invoke(syncState.season, syncState.episode)
        }
        latestSyncState = syncState
        if (!isAwaitingNewStream) {
            applyActiveSyncState(
                syncState = syncState,
                serverNow = clockSync.estimatedServerTime(),
                underlyingController = underlyingController,
                driftProcessor = driftProcessor,
                latestStateProvider = { latestSyncState }
            )
        }
    }

    internal fun performDriftCorrectionStep() {
        driftProcessor.performDriftCorrectionStep(latestSyncState)
    }

    suspend fun sendPlay() {
        val currentMs = underlyingController.getCurrentPositionMs()
        logger.i { "[TrueSync:Client] Sending Play command to room $roomId at pos $currentMs ms" }
        val _ = rpcService.sendPlaybackCommand(typedRoomId, RoomPlaybackCommand.Play(currentMs))
    }

    suspend fun sendPause() {
        val currentMs = underlyingController.getCurrentPositionMs()
        logger.i { "[TrueSync:Client] Sending Pause command to room $roomId at pos $currentMs ms" }
        val _ = rpcService.sendPlaybackCommand(typedRoomId, RoomPlaybackCommand.Pause(currentMs))
    }

    suspend fun sendSeek(targetSeconds: Double) {
        val targetMs =
            (targetSeconds * SyncDriftProcessor.MILLIS_PER_SECOND_DOUBLE).toLong().coerceAtLeast(0L)
        logger.i {
            "[TrueSync:Client] Sending Seek command to room $roomId " +
                "to $targetSeconds s ($targetMs ms)"
        }
        val _ = rpcService.sendPlaybackCommand(typedRoomId, RoomPlaybackCommand.Seek(targetMs))
    }

    suspend fun sendReaction(emoji: String) {
        val _ = rpcService.sendReaction(typedRoomId, emoji)
    }

    suspend fun sendChangeEpisode(season: Int?, episode: Int?) {
        val s = season ?: 1
        val e = episode ?: 1
        logger.i { "[TrueSync:Client] Sending ChangeEpisode to room $roomId (S${s}E$e)" }
        val _ = rpcService.sendPlaybackCommand(typedRoomId, RoomPlaybackCommand.ChangeEpisode(s, e))
    }

    fun createInterceptingController(): PlaybackController = InterceptingPlaybackController(
        controllerProvider = { underlyingController },
        coroutineScope = coroutineScope,
        onSendPlay = ::sendPlay,
        onSendPause = ::sendPause,
        onSendSeek = ::sendSeek
    )

    companion object {
        const val DEADBAND_MS = 30L
        const val PREROLL_SEEK_THRESHOLD_MS = 250L
        const val PAUSE_SEEK_THRESHOLD_MS = 250L
        const val HARD_SEEK_THRESHOLD_MS = 4000L
        const val HARD_SEEK_COOLDOWN_MS = 4000L
        const val KP = 0.0001f
        const val MIN_PLAYBACK_RATE = 0.85f
        const val MAX_PLAYBACK_RATE = 1.25f
        val HARD_SEEK_COOLDOWN: Duration = HARD_SEEK_COOLDOWN_MS.milliseconds
        val SYNC_LOOP_INTERVAL: Duration = 500.milliseconds
        private const val ROOM_EVENTS_CAPACITY = 64
    }
}

private fun detectEpisodeTransition(
    prev: WatchRoomEvent.SyncState?,
    next: WatchRoomEvent.SyncState
): Boolean = prev != null && (prev.season != next.season || prev.episode != next.episode)

private fun applyActiveSyncState(
    syncState: WatchRoomEvent.SyncState,
    serverNow: Instant,
    underlyingController: PlaybackController,
    driftProcessor: SyncDriftProcessor,
    latestStateProvider: () -> WatchRoomEvent.SyncState?
) {
    when {
        !syncState.isPlaying -> {
            driftProcessor.cancelAll()
            underlyingController.pause()
            val drift = syncState.anchorPositionMs - underlyingController.getCurrentPositionMs()
            if (abs(drift) > ClientSyncController.PAUSE_SEEK_THRESHOLD_MS) {
                val targetSec =
                    syncState.anchorPositionMs / SyncDriftProcessor.MILLIS_PER_SECOND_DOUBLE
                driftProcessor.safeSeek(targetSec, "Pause drift correction")
            }
            underlyingController.setPlaybackRate(SyncDriftProcessor.NORMAL_PLAYBACK_RATE)
        }
        syncState.anchorServerTime > serverNow -> {
            val shouldStartPreroll =
                !driftProcessor.isPrerolling ||
                    driftProcessor.currentPrerollAnchorTime != syncState.anchorServerTime
            if (shouldStartPreroll) {
                driftProcessor.startPreroll(syncState, latestStateProvider)
            }
        }
        else -> {
            driftProcessor.cancelPreroll()
            underlyingController.play()
            driftProcessor.startDriftLoop(latestStateProvider)
        }
    }
}
