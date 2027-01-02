package org.ensodai.avalonmediacard.core

import kotlinx.browser.window
import kotlinx.coroutines.await
import kotlinx.coroutines.withTimeoutOrNull
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import kotlin.time.Duration.Companion.milliseconds
import org.ensodai.avalonmediacard.core.player.HlsSubtitleCore
import org.ensodai.avalonmediacard.core.player.SubtitleSanitizer

data class SubtitleCue(
    val start: Double,
    val end: Double,
    val text: String
)

data class SubtitleChunk(
    val index: Int,
    val url: String,
    val start: Double,
    val end: Double
)

class TrackCache(
    val trackId: String,
    val resolvedUrl: String,
    val isSegmented: Boolean,
    var chunks: List<SubtitleChunk> = emptyList(),
    var isInitialized: Boolean = false
) {
    val loadedCues = mutableMapOf<Int, List<SubtitleCue>>()
    val inFlight = mutableSetOf<Int>()
    val failedAttempts = mutableMapOf<Int, Int>()
}

class SubtitleSessionCache {
    private val tracks = mutableMapOf<String, TrackCache>()

    fun getTrack(trackId: String): TrackCache? = tracks[trackId]

    fun putTrack(trackId: String, cache: TrackCache) {
        tracks[trackId] = cache
    }

    fun clear() {
        tracks.clear()
    }
}

object VttSubtitleFetcher {

    private const val SECONDS_PER_HOUR = 3600
    private const val SECONDS_PER_MINUTE = 60
    private const val HMS_PARTS_COUNT = 3
    private const val MS_PARTS_COUNT = 2
    private const val TIME_RANGE_PARTS = 2
    private const val PLAYLIST_FETCH_TIMEOUT_MS = 7000L
    private const val VTT_FETCH_TIMEOUT_MS = 6500L
    private const val UNSET_TIMESTAMP = -1.0

    private fun parseTime(timeStr: String): Double {
        val cleanTime = timeStr.trim().split(Regex("\\s+")).firstOrNull() ?: return 0.0
        val parts = cleanTime.replace(',', '.').split(":")
        return when (parts.size) {
            HMS_PARTS_COUNT ->
                (parts[0].toDoubleOrNull() ?: 0.0) * SECONDS_PER_HOUR +
                    (parts[1].toDoubleOrNull() ?: 0.0) * SECONDS_PER_MINUTE +
                    (parts[2].toDoubleOrNull() ?: 0.0)
            MS_PARTS_COUNT ->
                (parts[0].toDoubleOrNull() ?: 0.0) * SECONDS_PER_MINUTE +
                    (parts[1].toDoubleOrNull() ?: 0.0)
            else -> 0.0
        }
    }

    @OptIn(ExperimentalWasmJsInterop::class)
    suspend fun fetchSubtitleChunks(m3u8Url: String): List<SubtitleChunk> =
        suspendRunCatching {
            withTimeoutOrNull(PLAYLIST_FETCH_TIMEOUT_MS.milliseconds) {
                val response = window.fetch(m3u8Url).await()
                if (!response.ok) return@withTimeoutOrNull emptyList()
                val text = response.text().await().toString()
                HlsSubtitleCore.parsePlaylistChunks(text, m3u8Url).map { chunk ->
                    SubtitleChunk(chunk.index, chunk.url, chunk.startSec, chunk.endSec)
                }
            }.orEmpty()
        }.onFailure { e ->
            println("Failed to fetch M3U8 subtitle playlist: ${e.message}")
        }.getOrElse { emptyList() }

    @OptIn(ExperimentalWasmJsInterop::class)
    suspend fun fetchAndParseVtt(url: String): List<SubtitleCue>? =
        suspendRunCatching {
            withTimeoutOrNull(VTT_FETCH_TIMEOUT_MS.milliseconds) {
                val response = window.fetch(url).await()
                if (!response.ok) return@withTimeoutOrNull null
                val text = response.text().await().toString()
                parseVttContent(text)
            }
        }.onFailure { e ->
            println("Failed to fetch VTT: ${e.message}")
        }.getOrNull()

    private fun parseVttContent(content: String): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        val lines = content.replace("\r\n", "\n").replace("\r", "\n").lines().map { it.trim() }

        var currentStart = UNSET_TIMESTAMP
        var currentEnd = UNSET_TIMESTAMP
        val currentText = StringBuilder()

        for (line in lines) {
            val parsedRange = parseTimestampRange(line)
            when {
                parsedRange != null -> {
                    currentStart = parsedRange.first
                    currentEnd = parsedRange.second
                    currentText.clear()
                }
                line.isEmpty() -> {
                    flushCueIfReady(cues, currentStart, currentEnd, currentText)
                    currentStart = UNSET_TIMESTAMP
                    currentEnd = UNSET_TIMESTAMP
                }
                !isVttHeaderOrNote(line) && currentStart != UNSET_TIMESTAMP -> {
                    if (currentText.isNotEmpty()) currentText.append("\n")
                    currentText.append(line)
                }
            }
        }

        flushCueIfReady(cues, currentStart, currentEnd, currentText)
        return cues
    }

    private fun parseTimestampRange(line: String): Pair<Double, Double>? {
        val parts = if (line.contains("-->")) line.split("-->") else emptyList()
        return if (parts.size == TIME_RANGE_PARTS) {
            parseTime(parts[0]) to parseTime(parts[1])
        } else {
            null
        }
    }

    private fun isVttHeaderOrNote(line: String): Boolean =
        line.startsWith("WEBVTT") ||
            line.startsWith("X-TIMESTAMP-MAP") ||
            line.startsWith("NOTE")

    private fun flushCueIfReady(
        cues: MutableList<SubtitleCue>,
        start: Double,
        end: Double,
        textBuffer: StringBuilder
    ) {
        if (start != UNSET_TIMESTAMP && end != UNSET_TIMESTAMP && textBuffer.isNotEmpty()) {
            cues.add(SubtitleCue(start, end, SubtitleSanitizer.sanitize(textBuffer.toString())))
            textBuffer.clear()
        }
    }
}
