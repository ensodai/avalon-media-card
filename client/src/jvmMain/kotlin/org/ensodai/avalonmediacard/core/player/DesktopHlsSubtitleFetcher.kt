package org.ensodai.avalonmediacard.core.player

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.logging.AppLogging

private val hlsSubLogger = AppLogging.logger("DesktopHlsSubtitleFetcher")

private const val MILLIS_PER_SECOND = 1000L

internal data class HlsSubtitleChunk(
    val index: Int,
    val url: String,
    val startSec: Double,
    val endSec: Double
)

internal object DesktopHlsSubtitleFetcher {

    suspend fun fetchPlaylistChunks(
        httpClient: HttpClient,
        playlistUrl: String
    ): List<HlsSubtitleChunk> = suspendRunCatching {
        val response = httpClient.get(playlistUrl)
        if (!response.status.isSuccess()) {
            hlsSubLogger.w { "[MPV] Failed to fetch subtitle playlist (${response.status}): $playlistUrl" }
            emptyList()
        } else {
            parseM3u8Chunks(response.bodyAsText(), playlistUrl)
        }
    }.getOrElse { e ->
        hlsSubLogger.w { "[MPV] Error fetching subtitle playlist: ${e.message.orEmpty()}" }
        emptyList()
    }

    suspend fun fetchChunkCues(
        httpClient: HttpClient,
        chunk: HlsSubtitleChunk
    ): List<SubtitleCue>? = suspendRunCatching {
        val response = httpClient.get(chunk.url)
        if (!response.status.isSuccess()) {
            null
        } else {
            val offsetMs = (chunk.startSec * MILLIS_PER_SECOND).toLong()
            UniversalSubtitleParser.parseSubtitle(response.bodyAsText()).map { cue ->
                cue.copy(
                    startMs = cue.startMs + offsetMs,
                    endMs = cue.endMs + offsetMs
                )
            }
        }
    }.getOrNull()

    private fun parseM3u8Chunks(m3u8Text: String, playlistUrl: String): List<HlsSubtitleChunk> {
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
                    val chunkUrl = StreamUrlResolver.resolveAbsoluteUrl(line, playlistUrl)
                    chunks.add(HlsSubtitleChunk(chunks.size, chunkUrl, cursorSec, cursorSec + dur))
                    cursorSec += dur
                    pendingDuration = null
                }
            }
        }
        return chunks
    }
}
