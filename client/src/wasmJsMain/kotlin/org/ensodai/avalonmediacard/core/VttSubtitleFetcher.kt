package org.ensodai.avalonmediacard.core

import kotlinx.browser.window
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.await
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds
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
    private const val SCHEME_SEPARATOR_LENGTH = 3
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

    private fun resolveChunkUrl(
        baseUrl: String,
        m3u8Url: String,
        nextLine: String,
        queryStr: String
    ): String {
        return when {
            nextLine.startsWith("http://") || nextLine.startsWith("https://") -> nextLine
            nextLine.startsWith("/") -> extractOrigin(m3u8Url) + nextLine
            else -> {
                val query = if (queryStr.isNotEmpty() && !nextLine.contains("?")) queryStr else ""
                baseUrl + nextLine + query
            }
        }
    }

    private fun extractOrigin(url: String): String {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return ""
        val schemeEnd = url.indexOf("://") + SCHEME_SEPARATOR_LENGTH
        val slashIndex = url.indexOf('/', schemeEnd)
        return if (slashIndex != -1) url.substring(0, slashIndex) else url
    }

    @OptIn(ExperimentalWasmJsInterop::class)
    suspend fun fetchSubtitleChunks(m3u8Url: String): List<SubtitleChunk> {
        return try {
            withTimeoutOrNull(PLAYLIST_FETCH_TIMEOUT_MS.milliseconds) {
                val response = window.fetch(m3u8Url).await()
                if (!response.ok) return@withTimeoutOrNull emptyList()
                val text = response.text().await().toString()
                parsePlaylistChunks(text, m3u8Url)
            } ?: emptyList()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            println("Failed to fetch M3U8 subtitle playlist: ${e.message}")
            emptyList()
        }
    }

    private fun parsePlaylistChunks(text: String, m3u8Url: String): List<SubtitleChunk> {
        val baseUrl = m3u8Url.substringBeforeLast("/") + "/"
        val queryStr = if (m3u8Url.contains("?")) "?" + m3u8Url.substringAfter("?") else ""
        val chunks = mutableListOf<SubtitleChunk>()
        var timeAccumulator = 0.0
        val lines = text.lines().map { it.trim() }

        for (i in lines.indices) {
            val line = lines[i]
            if (!line.startsWith("#EXTINF:")) continue
            val duration = line.substringAfter(":").substringBefore(",").toDoubleOrNull() ?: 0.0
            val nextLine = lines.getOrNull(i + 1).orEmpty()
            if (nextLine.isNotEmpty() && !nextLine.startsWith("#")) {
                val chunkUrl = resolveChunkUrl(baseUrl, m3u8Url, nextLine, queryStr)
                chunks.add(
                    SubtitleChunk(
                        index = chunks.size,
                        url = chunkUrl,
                        start = timeAccumulator,
                        end = timeAccumulator + duration
                    )
                )
                timeAccumulator += duration
            }
        }
        return chunks
    }

    @OptIn(ExperimentalWasmJsInterop::class)
    suspend fun fetchAndParseVtt(url: String): List<SubtitleCue>? {
        return try {
            withTimeoutOrNull(VTT_FETCH_TIMEOUT_MS.milliseconds) {
                val response = window.fetch(url).await()
                if (!response.ok) return@withTimeoutOrNull null
                val text = response.text().await().toString()
                parseVttContent(text)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            println("Failed to fetch VTT: ${e.message}")
            null
        }
    }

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
