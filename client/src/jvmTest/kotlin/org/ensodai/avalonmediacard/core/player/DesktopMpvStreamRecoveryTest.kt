package org.ensodai.avalonmediacard.core.player

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class DesktopMpvStreamRecoveryTest {

    @Test
    fun reloadsManifestOnceAndStopsOnRepeatedFailureAtSamePosition() = runBlocking {
        val reloads = mutableListOf<Pair<String, Double>>()
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val recovery = DesktopMpvStreamRecovery(
            scope = scope,
            retryDelayMs = 0L,
            onReloadStream = { url, pos -> reloads.add(url to pos) }
        )

        val gstUrl = "http://localhost:8080/api/stream-proxy/tok/playlist.m3u8?gst=true"
        recovery.onNewStream(gstUrl)

        assertTrue(recovery.tryRecoverAfterError(currentTimeSec = 100.0, httpCode = 502))
        assertFalse(recovery.tryRecoverAfterError(currentTimeSec = 101.0, httpCode = 502))
        delay(20.milliseconds)

        assertEquals(1, reloads.size)
        assertEquals(100.0, reloads[0].second)
        scope.cancel()
    }

    @Test
    fun stopsImmediatelyOnPermanentHttpErrors() = runBlocking {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val recovery = DesktopMpvStreamRecovery(
            scope = scope,
            retryDelayMs = 0L,
            onReloadStream = { _, _ -> }
        )

        recovery.onNewStream("http://localhost:8080/api/stream-proxy/tok/playlist.m3u8?gst=true")
        assertFalse(recovery.tryRecoverAfterError(currentTimeSec = 40.0, httpCode = 400))
        assertFalse(recovery.tryRecoverAfterError(currentTimeSec = 40.0, httpCode = 401))
        assertFalse(recovery.tryRecoverAfterError(currentTimeSec = 40.0, httpCode = 403))
        assertTrue(recovery.tryRecoverAfterError(currentTimeSec = 40.0, httpCode = 503))
        scope.cancel()
    }

    @Test
    fun resetsRetryBudgetAfterStablePlayback() = runBlocking {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val recovery = DesktopMpvStreamRecovery(
            scope = scope,
            retryDelayMs = 0L,
            onReloadStream = { _, _ -> }
        )

        recovery.onNewStream("http://localhost:8080/api/stream-proxy/tok/playlist.m3u8?gst=true")
        assertTrue(recovery.tryRecoverAfterError(currentTimeSec = 50.0, httpCode = 504))
        recovery.onPlaybackProgress(currentTimeSec = 80.0)

        assertTrue(recovery.tryRecoverAfterError(currentTimeSec = 80.0, httpCode = 504))
        recovery.onPlaybackProgress(currentTimeSec = 110.0)

        assertTrue(recovery.tryRecoverAfterError(currentTimeSec = 110.0, httpCode = 504))
        assertFalse(recovery.tryRecoverAfterError(currentTimeSec = 112.0, httpCode = 504))
        scope.cancel()
    }

    @Test
    fun capsTotalRetriesAtDifferentPositionsWithoutReset() = runBlocking {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val recovery = DesktopMpvStreamRecovery(
            scope = scope,
            retryDelayMs = 0L,
            onReloadStream = { _, _ -> }
        )

        recovery.onNewStream("http://localhost:8080/api/stream-proxy/tok/playlist.m3u8?gst=true")
        assertTrue(recovery.tryRecoverAfterError(currentTimeSec = 50.0, httpCode = 502))
        assertTrue(recovery.tryRecoverAfterError(currentTimeSec = 62.0, httpCode = 502))
        assertTrue(recovery.tryRecoverAfterError(currentTimeSec = 74.0, httpCode = 502))
        assertFalse(recovery.tryRecoverAfterError(currentTimeSec = 86.0, httpCode = 502))
        scope.cancel()
    }

    @Test
    fun doesNotRetryNonHlsDirectStreams() = runBlocking {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val recovery = DesktopMpvStreamRecovery(
            scope = scope,
            retryDelayMs = 0L,
            onReloadStream = { _, _ -> }
        )

        recovery.onNewStream("http://localhost:8080/api/stream-proxy/tok/video.mp4")
        assertFalse(recovery.tryRecoverAfterError(currentTimeSec = 10.0, httpCode = 502))
        scope.cancel()
    }

    @Test
    fun parsesHttpErrorCodesAndFormatsMessage() {
        assertEquals(404, DesktopMpvStreamRecovery.parseHttpErrorCode("http: HTTP error 404 Not Found"))
        assertEquals(502, DesktopMpvStreamRecovery.parseHttpErrorCode("http: HTTP error 502 Bad Gateway"))
        assertEquals(403, DesktopMpvStreamRecovery.parseHttpErrorCode("http: HTTP error 403 Forbidden"))
        assertNull(DesktopMpvStreamRecovery.parseHttpErrorCode("Opening http://localhost:8080/playlist.m3u8"))
        assertTrue(DesktopMpvStreamRecovery.formatPlaybackError(403).contains("403"))
    }

    @Test
    fun computesDynamicEosWindowForShortAndLongVideos() {
        assertTrue(DesktopMpvStreamRecovery.isNearVodEndOfStream(currentTimeSec = 2960.0, durationSec = 3000.0))
        assertFalse(DesktopMpvStreamRecovery.isNearVodEndOfStream(currentTimeSec = 2900.0, durationSec = 3000.0))
        assertFalse(DesktopMpvStreamRecovery.isNearVodEndOfStream(currentTimeSec = 40.0, durationSec = 60.0))
        assertTrue(DesktopMpvStreamRecovery.isNearVodEndOfStream(currentTimeSec = 46.0, durationSec = 60.0))
    }

    @Test
    fun abortsStuckHlsSegmentLoopAfterThresholdFailures() {
        val tracker = DesktopMpvHlsFailureTracker(DesktopMpvHlsFailureTracker.DEFAULT_SEGMENT_FAILURE_THRESHOLD)

        repeat(3) {
            assertNull(tracker.onLogMessage("hls: Opening 'http://localhost:8080/seg/576.m4s' for reading"))
            assertNull(tracker.onLogMessage("http: HTTP error 502 Bad Gateway"))
            assertNull(tracker.onLogMessage("hls: Failed to open segment 576 of playlist 3"))
        }

        assertNull(tracker.onLogMessage("hls: Opening 'http://localhost:8080/init.mp4' for reading"))
        assertNull(tracker.onLogMessage("hls: Opening 'http://localhost:8080/seg/576.m4s' for reading"))
        assertNull(tracker.onLogMessage("http: HTTP error 502 Bad Gateway"))
        val signal = tracker.onLogMessage("hls: Failed to open segment 576 of playlist 3")

        assertEquals(502, signal?.httpCode)
        assertEquals(4, signal?.consecutiveFailures)
    }

    @Test
    fun resetsHlsSegmentFailureCountAfterSuccessfulSegmentOpen() {
        val tracker = DesktopMpvHlsFailureTracker(DesktopMpvHlsFailureTracker.DEFAULT_SEGMENT_FAILURE_THRESHOLD)

        repeat(2) {
            assertNull(tracker.onLogMessage("hls: Opening 'http://localhost:8080/seg/10.m4s' for reading"))
            assertNull(tracker.onLogMessage("http: HTTP error 502 Bad Gateway"))
            assertNull(tracker.onLogMessage("hls: Failed to open segment 10 of playlist 0"))
        }
        assertNull(tracker.onLogMessage("hls: Opening 'http://localhost:8080/seg/10.m4s' for reading"))
        assertNull(tracker.onLogMessage("hls: Opening 'http://localhost:8080/seg/11.m4s' for reading"))
        assertNull(tracker.currentHttpErrorCode())

        assertNull(tracker.onLogMessage("http: HTTP error 502 Bad Gateway"))
        assertNull(tracker.onLogMessage("hls: Failed to open segment 11 of playlist 0"))
        assertEquals(502, tracker.currentHttpErrorCode())
    }

    @Test
    fun abortsImmediatelyOnPermanentHttpErrorInHlsSegment() {
        val tracker = DesktopMpvHlsFailureTracker(DesktopMpvHlsFailureTracker.DEFAULT_SEGMENT_FAILURE_THRESHOLD)

        assertNull(tracker.onLogMessage("hls: Opening 'http://localhost:8080/seg/12.m4s' for reading"))
        assertNull(tracker.onLogMessage("http: HTTP error 403 Forbidden"))
        val signal = tracker.onLogMessage("hls: Failed to open segment of playlist 0")

        assertEquals(403, signal?.httpCode)
        assertEquals(1, signal?.consecutiveFailures)
    }
}
