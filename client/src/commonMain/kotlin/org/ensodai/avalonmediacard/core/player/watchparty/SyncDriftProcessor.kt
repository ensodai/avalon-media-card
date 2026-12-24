package org.ensodai.avalonmediacard.core.player.watchparty

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.common.WatchRoomId
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.model.RoomPlaybackCommand
import org.ensodai.avalonmediacard.contract.model.WatchRoomEvent
import org.ensodai.avalonmediacard.contract.rpc.WatchPartyRpcService
import org.ensodai.avalonmediacard.core.PlaybackController
import org.ensodai.avalonmediacard.core.evaluateBufferState
import org.ensodai.avalonmediacard.core.getCurrentPositionMs
import kotlin.math.abs
import kotlin.time.Instant

internal class SyncDriftProcessor(
    private val typedRoomId: WatchRoomId,
    private val clockSync: ClockSyncService,
    private val rpcService: WatchPartyRpcService,
    private val coroutineScope: CoroutineScope,
    private val controllerProvider: () -> PlaybackController,
    private val onLastSeekUpdated: (Instant) -> Unit,
    private val lastSeekProvider: () -> Instant?,
    private val onPrerollBufferStalled: () -> Unit
) {
    private val logger = AppLogging.logger("ClientSyncController")

    var isPrerolling: Boolean = false
        private set
    var currentPrerollAnchorTime: Instant? = null
        private set

    private var driftLoopJob: Job? = null
    private var prerollJob: Job? = null

    fun cancelAll() {
        stopDriftLoop()
        cancelPreroll()
    }

    fun cancelPreroll() {
        prerollJob?.cancel()
        prerollJob = null
        isPrerolling = false
        currentPrerollAnchorTime = null
    }

    fun startDriftLoop(stateProvider: () -> WatchRoomEvent.SyncState?) {
        if (driftLoopJob?.isActive == true) return
        driftLoopJob = coroutineScope.launch {
            while (isActive) {
                delay(ClientSyncController.SYNC_LOOP_INTERVAL)
                performDriftCorrectionStep(stateProvider())
            }
        }
    }

    fun stopDriftLoop() {
        driftLoopJob?.cancel()
        driftLoopJob = null
    }

    fun safeSeek(targetPosSec: Double, reason: String) {
        val controller = controllerProvider()
        val now = clockSync.clockProvider()
        val currentSec = controller.getCurrentPositionMs() / MILLIS_PER_SECOND_DOUBLE
        val diffSec = abs(currentSec - targetPosSec)

        val shouldSkipForBuffer =
            controller.state.isBuffering && diffSec < BUFFERING_SKIP_SEEK_DIFF_SEC
        if (diffSec < MIN_SEEK_DIFF_SEC || shouldSkipForBuffer) {
            if (shouldSkipForBuffer) {
                logger.d {
                    "[TrueSync:Client] Seek skipped ($reason): " +
                        "buffering and target close (${diffSec}s < ${BUFFERING_SKIP_SEEK_DIFF_SEC}s)"
                }
            }
            return
        }

        onLastSeekUpdated(now)
        logger.i { "[TrueSync:Client] Seek applied ($reason): ${currentSec}s -> ${targetPosSec}s" }
        controller.seek(targetPosSec)
    }

    fun startPreroll(
        syncState: WatchRoomEvent.SyncState,
        stateProvider: () -> WatchRoomEvent.SyncState?
    ) {
        stopDriftLoop()
        prerollJob?.cancel()
        isPrerolling = true
        currentPrerollAnchorTime = syncState.anchorServerTime

        preparePrerollPosition(syncState)
        prerollJob = coroutineScope.launch {
            awaitAndFinalizePreroll(syncState, stateProvider)
        }
    }

    private fun preparePrerollPosition(syncState: WatchRoomEvent.SyncState) {
        val controller = controllerProvider()
        val startPosMs = syncState.anchorPositionMs
        val startPosSec = startPosMs / MILLIS_PER_SECOND_DOUBLE
        val currentPosMs = controller.getCurrentPositionMs()
        controller.pause()
        if (abs(currentPosMs - startPosMs) > ClientSyncController.PREROLL_SEEK_THRESHOLD_MS) {
            safeSeek(startPosSec, "Preroll target seek")
        } else {
            logger.i {
                "[TrueSync:Client] Preroll: already at $currentPosMs ms " +
                    "(~$startPosMs ms), skipping redundant seek"
            }
        }
        controller.setPlaybackRate(NORMAL_PLAYBACK_RATE)
    }

    private suspend fun awaitAndFinalizePreroll(
        syncState: WatchRoomEvent.SyncState,
        stateProvider: () -> WatchRoomEvent.SyncState?
    ) {
        val controller = controllerProvider()
        val startPosSec = syncState.anchorPositionMs / MILLIS_PER_SECOND_DOUBLE
        val serverNow = clockSync.estimatedServerTime()
        val waitDuration = syncState.anchorServerTime - serverNow
        logger.i {
            "[TrueSync:Client] Preroll START: seek to $startPosSec s " +
                "(${syncState.anchorPositionMs} ms). Waiting ${waitDuration.inWholeMilliseconds} ms"
        }
        if (waitDuration.isPositive()) delay(waitDuration)

        isPrerolling = false
        currentPrerollAnchorTime = null
        controller.evaluateBufferState()
        val actualPosMs = controller.getCurrentPositionMs()
        val stillBuffering = controller.state.isBuffering
        logger.i {
            "[TrueSync:Client] Preroll FINISHED -> playerPos=$actualPosMs ms, " +
                "target=${syncState.anchorPositionMs} ms, stillBuffering=$stillBuffering"
        }
        if (stillBuffering) {
            reportPostPrerollBufferStall()
        } else {
            controller.play()
            startDriftLoop(stateProvider)
        }
    }

    private fun reportPostPrerollBufferStall() {
        onPrerollBufferStalled()
        coroutineScope.launch {
            try {
                rpcService.sendPlaybackCommand(
                    typedRoomId,
                    RoomPlaybackCommand.ReportBuffer(isBuffering = true)
                ).let { }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.w(e) { "Failed to report buffer stall after preroll" }
            }
        }
    }

    fun performDriftCorrectionStep(state: WatchRoomEvent.SyncState?) {
        val controller = controllerProvider()
        val currentPositionMs = controller.getCurrentPositionMs()
        val isReadyToCorrect =
            state != null &&
                state.isPlaying &&
                !isPrerolling &&
                !controller.state.isBuffering &&
                (controller.state.duration > 0.0 || currentPositionMs > 0L)
        if (state == null || !isReadyToCorrect) return

        val serverNow = clockSync.estimatedServerTime()
        val timePassedMs = (serverNow - state.anchorServerTime).inWholeMilliseconds
        val targetPositionMs = state.anchorPositionMs + timePassedMs
        applyDriftAdjustment(
            controller = controller,
            targetPositionMs = targetPositionMs,
            currentPositionMs = currentPositionMs,
            nowProvider = { clockSync.clockProvider() },
            lastSeekProvider = lastSeekProvider,
            logger = logger,
            onSafeSeek = ::safeSeek
        )
    }

    companion object {
        const val NORMAL_PLAYBACK_RATE = 1.0f
        const val MILLIS_PER_SECOND_DOUBLE = 1000.0
        private const val MIN_SEEK_DIFF_SEC = 0.25
        private const val BUFFERING_SKIP_SEEK_DIFF_SEC = 2.0
    }
}

private fun applyDriftAdjustment(
    controller: PlaybackController,
    targetPositionMs: Long,
    currentPositionMs: Long,
    nowProvider: () -> Instant,
    lastSeekProvider: () -> Instant?,
    logger: org.ensodai.avalonmediacard.contract.logging.AppLogger,
    onSafeSeek: (Double, String) -> Unit
) {
    val deltaMs = targetPositionMs - currentPositionMs
    when {
        abs(deltaMs) > ClientSyncController.HARD_SEEK_THRESHOLD_MS -> performHardSeekWithCooldown(
            controller = controller,
            targetPositionMs = targetPositionMs,
            deltaMs = deltaMs,
            nowProvider = nowProvider,
            lastSeekProvider = lastSeekProvider,
            logger = logger,
            onSafeSeek = onSafeSeek
        )
        abs(deltaMs) <= ClientSyncController.DEADBAND_MS ->
            controller.setPlaybackRate(SyncDriftProcessor.NORMAL_PLAYBACK_RATE)
        else -> {
            val computedRate =
                SyncDriftProcessor.NORMAL_PLAYBACK_RATE + (ClientSyncController.KP * deltaMs)
            val clampedRate = computedRate.coerceIn(
                ClientSyncController.MIN_PLAYBACK_RATE,
                ClientSyncController.MAX_PLAYBACK_RATE
            )
            logger.i {
                "[TrueSync:Client] Drift active: delta=$deltaMs ms " +
                    "(target=$targetPositionMs ms, current=$currentPositionMs ms) " +
                    "-> rate=${clampedRate}x"
            }
            controller.setPlaybackRate(clampedRate)
        }
    }
}

@Suppress("LongParameterList")
private fun performHardSeekWithCooldown(
    controller: PlaybackController,
    targetPositionMs: Long,
    deltaMs: Long,
    nowProvider: () -> Instant,
    lastSeekProvider: () -> Instant?,
    logger: org.ensodai.avalonmediacard.contract.logging.AppLogger,
    onSafeSeek: (Double, String) -> Unit
) {
    val now = nowProvider()
    val lastSeek = lastSeekProvider()
    if (lastSeek != null && (now - lastSeek) < ClientSyncController.HARD_SEEK_COOLDOWN) {
        val elapsedMs = (now - lastSeek).inWholeMilliseconds
        logger.d {
            "[TrueSync:Client] Hard seek throttled (delta=$deltaMs ms, elapsed=$elapsedMs ms)"
        }
        return
    }
    logger.w {
        "[TrueSync:Client] Drift critical ($deltaMs ms > " +
            "${ClientSyncController.HARD_SEEK_THRESHOLD_MS} ms). Hard seek to $targetPositionMs ms"
    }
    onSafeSeek(
        targetPositionMs / SyncDriftProcessor.MILLIS_PER_SECOND_DOUBLE,
        "Drift critical ($deltaMs ms)"
    )
    controller.setPlaybackRate(SyncDriftProcessor.NORMAL_PLAYBACK_RATE)
}
