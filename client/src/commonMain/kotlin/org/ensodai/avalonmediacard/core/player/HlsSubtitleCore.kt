package org.ensodai.avalonmediacard.core.player

private const val DEFAULT_LOOKBEHIND_SEC = 10.0
private const val DEFAULT_LOOKAHEAD_SEC = 30.0
private const val CUE_MATCH_WINDOW_SEC = 4.0
private const val PAST_CHUNK_PENALTY_SEC = 1000.0
private const val SCHEME_SEPARATOR_LENGTH = 3
private const val MILLIS_PER_SECOND = 1000L

data class HlsSubtitleChunk(
    val index: Int,
    val url: String,
    val startSec: Double,
    val endSec: Double
)

data class HlsChunkWindowPolicy(
    val lookbehindSec: Double = DEFAULT_LOOKBEHIND_SEC,
    val lookaheadSec: Double = DEFAULT_LOOKAHEAD_SEC,
    val maxRetries: Int = 3
)

/**
 * Общее кроссплатформенное ядро для сегментированных HLS-субтитров (TorrServer GST `subs.m3u8`).
 * Используется и на Desktop (JVM), и на Web (WasmJs) для разбора чанков,
 * приоритетного выбора окна предзагрузки и поиска активных реплик.
 */
object HlsSubtitleCore {

    fun parsePlaylistChunks(m3u8Text: String, playlistUrl: String): List<HlsSubtitleChunk> {
        val baseUrl = playlistUrl.substringBeforeLast("/") + "/"
        val queryStr = if (playlistUrl.contains("?")) "?" + playlistUrl.substringAfter("?") else ""
        val chunks = mutableListOf<HlsSubtitleChunk>()
        var pendingDuration: Double? = null
        var cursorSec = 0.0

        m3u8Text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
            when {
                line.startsWith("#EXTINF:") -> {
                    pendingDuration = line
                        .removePrefix("#EXTINF:")
                        .substringBefore(',')
                        .trim()
                        .toDoubleOrNull()
                }
                !line.startsWith("#") && pendingDuration != null -> {
                    val dur = pendingDuration
                    val chunkUrl = resolveChunkUrl(baseUrl, playlistUrl, line, queryStr)
                    chunks.add(HlsSubtitleChunk(chunks.size, chunkUrl, cursorSec, cursorSec + dur))
                    cursorSec += dur
                    pendingDuration = null
                }
            }
        }
        return chunks
    }

    fun selectEligibleChunks(
        chunks: List<HlsSubtitleChunk>,
        loadedIndices: Set<Int>,
        failedAttempts: Map<Int, Int>,
        currentTimeSec: Double,
        policy: HlsChunkWindowPolicy = HlsChunkWindowPolicy()
    ): List<HlsSubtitleChunk> = chunks
        .filter { chunk ->
            val inWindow = chunk.startSec <= currentTimeSec + policy.lookaheadSec &&
                chunk.endSec >= currentTimeSec - policy.lookbehindSec
            val notLoaded = chunk.index !in loadedIndices
            val retriesOk = (failedAttempts[chunk.index] ?: 0) < policy.maxRetries
            inWindow && notLoaded && retriesOk
        }
        .sortedBy { chunk -> chunkPrefetchDistance(chunk, currentTimeSec) }

    fun resolveActiveCueText(
        chunks: List<HlsSubtitleChunk>,
        cuesForChunk: (Int) -> List<SubtitleCue>,
        currentTimeSec: Double
    ): String? {
        val currentTimeMs = (currentTimeSec * MILLIS_PER_SECOND).toLong()
        val lines = chunks
            .asSequence()
            .filter { chunk ->
                chunk.startSec <= currentTimeSec + CUE_MATCH_WINDOW_SEC &&
                    chunk.endSec >= currentTimeSec - CUE_MATCH_WINDOW_SEC
            }
            .flatMap { chunk -> cuesForChunk(chunk.index).asSequence() }
            .filter { cue -> cue.startMs <= currentTimeMs && currentTimeMs <= cue.endMs }
            .map { it.text.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .toList()
        return lines.takeIf { it.isNotEmpty() }?.joinToString("\n")
    }

    private fun chunkPrefetchDistance(chunk: HlsSubtitleChunk, currentTimeSec: Double): Double = when {
        chunk.startSec <= currentTimeSec && chunk.endSec >= currentTimeSec -> 0.0
        chunk.startSec > currentTimeSec -> chunk.startSec - currentTimeSec
        else -> PAST_CHUNK_PENALTY_SEC + (currentTimeSec - chunk.endSec)
    }

    private fun resolveChunkUrl(
        baseUrl: String,
        playlistUrl: String,
        entryLine: String,
        queryStr: String
    ): String = when {
        entryLine.startsWith("http://") || entryLine.startsWith("https://") -> entryLine
        entryLine.startsWith("/") -> extractOrigin(playlistUrl) + entryLine
        else -> {
            val query = if (queryStr.isNotEmpty() && !entryLine.contains("?")) queryStr else ""
            baseUrl + entryLine + query
        }
    }

    private fun extractOrigin(url: String): String {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return ""
        val schemeEnd = url.indexOf("://") + SCHEME_SEPARATOR_LENGTH
        val slashIndex = url.indexOf('/', schemeEnd)
        return if (slashIndex != -1) url.substring(0, slashIndex) else url
    }
}
