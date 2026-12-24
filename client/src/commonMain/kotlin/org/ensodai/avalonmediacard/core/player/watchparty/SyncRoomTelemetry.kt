package org.ensodai.avalonmediacard.core.player.watchparty

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.common.WatchRoomId
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.model.RoomPlaybackCommand
import org.ensodai.avalonmediacard.contract.model.WatchRoomEvent
import org.ensodai.avalonmediacard.contract.rpc.WatchPartyRpcService
import org.ensodai.avalonmediacard.core.PlaybackController
import org.ensodai.avalonmediacard.core.getCurrentPositionMs
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds

internal class SyncRoomTelemetry(
    private val roomId: String,
    private val typedRoomId: WatchRoomId,
    private val rpcService: WatchPartyRpcService,
    private val coroutineScope: CoroutineScope,
    private val controllerProvider: () -> PlaybackController,
    private val isAwaitingNewStream: () -> Boolean,
    private val isPrerolling: () -> Boolean,
    private val latestSyncState: () -> WatchRoomEvent.SyncState?,
    private val onStartDriftLoop: () -> Unit,
    private val onSafeSeek: (Double, String) -> Unit,
    private val onRoomEvent: suspend (WatchRoomEvent) -> Unit
) {
    private val logger = AppLogging.logger("ClientSyncController")
    private var eventSubscriptionJob: Job? = null
    private var bufferMonitorJob: Job? = null
    private var lastReportedBuffering: Boolean? = null
    private var hasReportedMediaReady: Boolean = false

    fun markBufferingStalled() {
        lastReportedBuffering = true
    }

    fun markEpisodeTransition() {
        hasReportedMediaReady = false
        lastReportedBuffering = true
        bufferMonitorJob?.cancel()
    }

    fun resetStateOnControllerChange() {
        hasReportedMediaReady = false
        lastReportedBuffering = null
        bufferMonitorJob?.cancel()
        monitorBuffering()
    }

    fun start() {
        subscribeToRoomEvents()
        monitorBuffering()
    }

    fun stop() {
        eventSubscriptionJob?.cancel()
        eventSubscriptionJob = null
        bufferMonitorJob?.cancel()
        bufferMonitorJob = null
        hasReportedMediaReady = false
        lastReportedBuffering = null
    }

    private fun subscribeToRoomEvents() {
        eventSubscriptionJob?.cancel()
        eventSubscriptionJob = coroutineScope.launch {
            try {
                rpcService.streamRoomEvents(typedRoomId).collect { event ->
                    onRoomEvent(event)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.w(e) { "Error in room events subscription for room $roomId" }
            }
        }
    }

    private fun monitorBuffering() {
        bufferMonitorJob?.cancel()
        bufferMonitorJob = coroutineScope.launch {
            launch {
                controllerProvider().isBufferingFlow.collect { isBuffering ->
                    reportBufferIfChanged(isBuffering)
                    checkAndReportMediaReady()
                }
            }
            launch {
                while (!hasReportedMediaReady) {
                    checkAndReportMediaReady()
                    delay(READY_CHECK_INTERVAL_MS.milliseconds)
                }
            }
        }
    }

    private suspend fun reportBufferIfChanged(isBuffering: Boolean) {
        if (isBuffering == lastReportedBuffering) return
        lastReportedBuffering = isBuffering
        try {
            rpcService.sendPlaybackCommand(
                typedRoomId,
                RoomPlaybackCommand.ReportBuffer(isBuffering = isBuffering)
            ).let { }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.w(e) { "Failed to send buffer telemetry to room $roomId" }
        }
    }

    private suspend fun checkAndReportMediaReady() {
        if (isAwaitingNewStream() || hasReportedMediaReady) return
        val controller = controllerProvider()
        val currentMs = controller.getCurrentPositionMs()
        val duration = controller.state.duration
        val isReady = !controller.state.isBuffering && duration > 0.0 && currentMs >= 0L
        if (!isReady) return

        hasReportedMediaReady = true
        val reportedPos = if (currentMs < INITIAL_READY_SNAP_MS) 0L else currentMs
        logger.i {
            "[TrueSync:Client] Reporting Media Ready at $reportedPos ms " +
                "(actual=$currentMs ms, duration=$duration s) for room $roomId"
        }
        sendMediaReadyAndAlign(controller, reportedPos)
    }

    private suspend fun sendMediaReadyAndAlign(
        controller: PlaybackController,
        reportedPos: Long
    ) {
        try {
            rpcService.sendPlaybackCommand(
                typedRoomId,
                RoomPlaybackCommand.ReportMediaReady(positionMs = reportedPos)
            ).let { }
            val state = latestSyncState() ?: return
            if (state.isPlaying && !isPrerolling()) {
                controller.play()
                onStartDriftLoop()
            } else if (!state.isPlaying) {
                controller.pause()
                val drift = state.anchorPositionMs - controller.getCurrentPositionMs()
                if (abs(drift) > ClientSyncController.PAUSE_SEEK_THRESHOLD_MS) {
                    val targetSec =
                        state.anchorPositionMs / SyncDriftProcessor.MILLIS_PER_SECOND_DOUBLE
                    onSafeSeek(targetSec, "Media ready pause drift alignment")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.w(e) { "Failed to send media ready telemetry to room $roomId" }
        }
    }

    companion object {
        private const val READY_CHECK_INTERVAL_MS = 200L
        private const val INITIAL_READY_SNAP_MS = 2000L
    }
}
