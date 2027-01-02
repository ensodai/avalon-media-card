package org.ensodai.avalonmediacard.core.player

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class DesktopMpvHlsIntegrationTest {

    @Test
    fun stops502SegmentLoopReloadsOnceAndShowsError502() = runBlocking {
        val server = MockHlsServer(
            failingFromSegment = FAIL_START_SEGMENT,
            failureStatusCode = HTTP_BAD_GATEWAY,
            failureLatencyMs = FAILURE_LATENCY_MS
        )
        server.start()
        val controller = DesktopMpvPlaybackController(Dispatchers.IO, Dispatchers.Default)
        try {
            controller.loadMedia(server.playlistUrl, startPositionSeconds = RESUME_POSITION_SEC)
            val errorMessage = awaitPlaybackError(controller)

            assertNotNull(errorMessage, "Expected playbackError after repeated 502 on segment $FAIL_START_SEGMENT")
            assertTrue(errorMessage.contains("502"), "Expected error message to contain 502, got: $errorMessage")
            assertFalse(controller.state.isBuffering, "Expected buffering to stop after fatal 502")

            val playlistHits = server.requests.count { it.startsWith("/playlist.m3u8") }
            val marchedPastSegment = server.requests.filter { path ->
                val segNum = parseSegmentNumber(path)
                segNum != null && segNum > FAIL_START_SEGMENT + 1
            }
            assertTrue(
                playlistHits >= MIN_PLAYLIST_HITS_WITH_RELOAD,
                "Expected initial load + recovery reload of playlist, hits=$playlistHits, requests=${server.requests}"
            )
            assertTrue(
                marchedPastSegment.isEmpty(),
                "FFmpeg marched past failing segment: $marchedPastSegment (all=${server.requests})"
            )
        } finally {
            controller.release()
            server.stop()
        }
    }

    @Test
    fun stopsImmediatelyOn403WithoutReloading() = runBlocking {
        val server = MockHlsServer(
            failingFromSegment = FAIL_START_SEGMENT,
            failureStatusCode = HTTP_FORBIDDEN,
            failureLatencyMs = FAILURE_LATENCY_MS
        )
        server.start()
        val controller = DesktopMpvPlaybackController(Dispatchers.IO, Dispatchers.Default)
        try {
            controller.loadMedia(server.playlistUrl, startPositionSeconds = RESUME_POSITION_SEC)
            val errorMessage = awaitPlaybackError(controller)

            assertNotNull(errorMessage, "Expected playbackError on 403 segment")
            assertTrue(errorMessage.contains("403"), "Expected error message to contain 403, got: $errorMessage")
            assertFalse(controller.state.isBuffering, "Expected buffering to stop after 403")

            val playlistHits = server.requests.count { it.startsWith("/playlist.m3u8") }
            val marchedPastSegment = server.requests.filter { path ->
                val segNum = parseSegmentNumber(path)
                segNum != null && segNum > FAIL_START_SEGMENT
            }
            assertEquals(
                1,
                playlistHits,
                "Expected no playlist reload on permanent 403, hits=$playlistHits, all=${server.requests}"
            )
            assertTrue(
                marchedPastSegment.isEmpty(),
                "FFmpeg marched past 403 segment: $marchedPastSegment (all=${server.requests})"
            )
        } finally {
            controller.release()
            server.stop()
        }
    }

    @Test
    fun treats502NearVodEndAsCleanEndOfStream() = runBlocking {
        val server = MockHlsServer(
            failingFromSegment = TAIL_FAIL_START_SEGMENT,
            failureStatusCode = HTTP_BAD_GATEWAY,
            failureLatencyMs = FAILURE_LATENCY_MS
        )
        server.start()
        val controller = DesktopMpvPlaybackController(Dispatchers.IO, Dispatchers.Default)
        try {
            controller.loadMedia(server.playlistUrl, startPositionSeconds = TAIL_RESUME_POSITION_SEC)
            delay(TAIL_OBSERVATION_MS.milliseconds)

            assertNull(
                controller.state.playbackError,
                "Expected no error overlay in VOD tail EOS, got: ${controller.state.playbackError}"
            )
        } finally {
            controller.release()
            server.stop()
        }
    }

    private suspend fun awaitPlaybackError(controller: DesktopMpvPlaybackController): String? {
        repeat(ERROR_POLL_ITERATIONS) {
            val currentError = controller.state.playbackError
            if (currentError != null) return currentError
            delay(ERROR_POLL_STEP_MS.milliseconds)
        }
        return controller.state.playbackError
    }

    private fun parseSegmentNumber(path: String): Int? =
        SEGMENT_PATH_REGEX.find(path)?.groupValues?.getOrNull(1)?.toIntOrNull()

    private class MockHlsServer(
        private val failingFromSegment: Int,
        private val failureStatusCode: Int,
        private val failureLatencyMs: Long
    ) {
        val requests = CopyOnWriteArrayList<String>()
        private val initBytes = loadFixtureBytes("/hls/init.mp4")
        private val segmentBytes = loadFixtureBytes("/hls/seg_0.m4s")
        private val playlistBytes = buildVodPlaylist().toByteArray()
        private val httpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)

        val playlistUrl: String
            get() = "http://127.0.0.1:${httpServer.address.port}/playlist.m3u8?gst=true"

        fun start() {
            httpServer.createContext("/") { exchange -> handleExchange(exchange) }
            httpServer.start()
        }

        fun stop() {
            httpServer.stop(0)
        }

        private fun handleExchange(exchange: HttpExchange) {
            val rawPath = exchange.requestURI.rawPath
            requests.add(rawPath)
            when {
                rawPath == "/playlist.m3u8" -> respondOkBytes(
                    exchange,
                    "application/vnd.apple.mpegurl",
                    playlistBytes
                )

                rawPath == "/init.mp4" -> respondOkBytes(exchange, "video/mp4", initBytes)
                rawPath.startsWith("/seg/") -> handleSegment(exchange, rawPath)
                else -> respondEmpty(exchange, HTTP_NOT_FOUND)
            }
        }

        private fun handleSegment(exchange: HttpExchange, rawPath: String) {
            val segNum = SEGMENT_PATH_REGEX.find(rawPath)?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (segNum != null && segNum >= failingFromSegment) {
                Thread.sleep(failureLatencyMs)
                respondEmpty(exchange, failureStatusCode)
            } else {
                respondOkBytes(exchange, "video/iso.segment", segmentBytes)
            }
        }

        private fun respondOkBytes(exchange: HttpExchange, contentType: String, body: ByteArray) {
            exchange.responseHeaders.add("Content-Type", contentType)
            exchange.sendResponseHeaders(HTTP_OK, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }

        private fun respondEmpty(exchange: HttpExchange, status: Int) {
            exchange.sendResponseHeaders(status, NO_RESPONSE_BODY_LENGTH)
            exchange.responseBody.close()
        }

        private fun buildVodPlaylist(): String = buildString {
            appendLine("#EXTM3U")
            appendLine("#EXT-X-VERSION:7")
            appendLine("#EXT-X-TARGETDURATION:2")
            appendLine("#EXT-X-MEDIA-SEQUENCE:0")
            appendLine("#EXT-X-PLAYLIST-TYPE:VOD")
            appendLine("#EXT-X-MAP:URI=\"init.mp4\"")
            for (index in 0 until TOTAL_SEGMENTS) {
                appendLine("#EXTINF:2.000000,")
                appendLine("seg/$index.m4s")
            }
            appendLine("#EXT-X-ENDLIST")
        }

        private fun loadFixtureBytes(resourcePath: String): ByteArray =
            requireNotNull(DesktopMpvHlsIntegrationTest::class.java.getResourceAsStream(resourcePath)) {
                "Missing test fixture: $resourcePath"
            }.use { it.readBytes() }
    }

    private companion object {
        const val TOTAL_SEGMENTS = 100
        const val FAIL_START_SEGMENT = 50
        const val TAIL_FAIL_START_SEGMENT = 95
        const val RESUME_POSITION_SEC = 100.0
        const val TAIL_RESUME_POSITION_SEC = 186.0
        const val FAILURE_LATENCY_MS = 25L
        const val TAIL_OBSERVATION_MS = 1_000L
        const val HTTP_OK = 200
        const val HTTP_FORBIDDEN = 403
        const val HTTP_NOT_FOUND = 404
        const val HTTP_BAD_GATEWAY = 502
        const val NO_RESPONSE_BODY_LENGTH = -1L
        const val ERROR_POLL_ITERATIONS = 100
        const val ERROR_POLL_STEP_MS = 100L
        const val MIN_PLAYLIST_HITS_WITH_RELOAD = 2
        val SEGMENT_PATH_REGEX = Regex("/seg/(\\d+)\\.m4s")
    }
}
