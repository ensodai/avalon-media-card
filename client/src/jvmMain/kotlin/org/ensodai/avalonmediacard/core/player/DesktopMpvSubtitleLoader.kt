package org.ensodai.avalonmediacard.core.player

import com.sun.jna.Pointer
import io.ktor.client.HttpClient
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack
import kotlin.time.Duration.Companion.milliseconds

private val mpvSubLogger = AppLogging.logger("DesktopMpvSubtitleLoader")

private const val LOOKBEHIND_SEC = 10.0
private const val LOOKAHEAD_SEC = 30.0
private const val CUE_MATCH_WINDOW_SEC = 4.0
private const val PAST_CHUNK_PENALTY_SEC = 1000.0
private const val MAX_CONCURRENT_CHUNK_FETCHES = 2
private const val MAX_CHUNK_RETRIES = 3
private const val PREFETCH_POLL_INTERVAL_MS = 200L
private const val MILLIS_PER_SECOND = 1000L

private class SegmentedSubtitleCache(
    val resolvedUrl: String
) {
    @Volatile
    var chunks: List<HlsSubtitleChunk> = emptyList()

    @Volatile
    var isInitialized: Boolean = false

    val loadedCues = ConcurrentHashMap<Int, List<SubtitleCue>>()
    val failedAttempts = ConcurrentHashMap<Int, Int>()
}

/**
 * Единый сервис субтитров для десктопного MPV-плеера:
 * - встроенные дорожки контейнера (MKV/MP4) -> нативный `sid` в MPV;
 * - одиночные внешние файлы (`.vtt`/`.srt`/`.ass`) -> нативный `sub-add` в MPV (1 раз, без reload);
 * - сегментированные HLS-субтитры (TorrServer GST `subs.m3u8`) -> приоритетная оконная подгрузка
 *   с кэшированием в памяти и мгновенным отображением в `PlayerSubtitleOverlay` без `sub-reload`.
 */
internal class DesktopMpvSubtitleLoader(
    private val mpv: MpvNative,
    private val scope: CoroutineScope,
    private val handleProvider: () -> Pointer?,
    private val currentTimeProvider: () -> Double,
    private val onSubtitleTextChanged: (String?) -> Unit
) {
    private val httpClient = HttpClient()
    private val mediaGeneration = AtomicLong(0L)
    private val loadedSidByUrl = ConcurrentHashMap<String, Int>()
    private val inFlightUrls = ConcurrentHashMap.newKeySet<String>()
    private val segmentedCaches = ConcurrentHashMap<String, SegmentedSubtitleCache>()

    @Volatile
    private var currentMediaUrl: String = ""

    @Volatile
    private var desiredTrack: SubtitleTrack? = null

    @Volatile
    private var activeSegmentedCache: SegmentedSubtitleCache? = null

    @Volatile
    private var lastEmittedText: String? = null

    @Volatile
    private var prefetchJob: Job? = null

    fun reset(mediaUrl: String) {
        mediaGeneration.incrementAndGet()
        prefetchJob?.cancel()
        prefetchJob = null
        activeSegmentedCache = null
        emitSubtitleText(null)
        currentMediaUrl = mediaUrl
        loadedSidByUrl.clear()
        inFlightUrls.clear()
        segmentedCaches.clear()
    }

    fun release() {
        reset("")
        httpClient.close()
    }

    fun select(track: SubtitleTrack?) {
        desiredTrack = track
        prefetchJob?.cancel()
        prefetchJob = null
        activeSegmentedCache = null
        emitSubtitleText(null)
        val handle = handleProvider() ?: return
        val generation = mediaGeneration.get()
        val rawUrl = track?.url?.takeIf { it.isNotBlank() }
        when {
            track == null -> setMpvSidAsync(scope, mpv, handle, "no")
            rawUrl != null && isSegmentedHlsSubtitle(rawUrl) ->
                startSegmentedSubtitle(handle, track, rawUrl, generation)
            rawUrl != null -> selectExternalSubtitle(handle, track, rawUrl, generation)
            else -> track.id.toIntOrNull()?.let { setMpvSidAsync(scope, mpv, handle, it.toString()) }
        }
    }

    fun onTimeUpdate(currentTimeSec: Double) {
        val cache = activeSegmentedCache ?: return
        if (!cache.isInitialized) return
        val text = resolveActiveCueText(cache, currentTimeSec)
        emitSubtitleText(text)
    }

    fun reapplySelectedIfNeeded() {
        val track = desiredTrack ?: return
        select(track)
    }

    private fun startSegmentedSubtitle(
        handle: Pointer,
        track: SubtitleTrack,
        rawUrl: String,
        generation: Long
    ) {
        setMpvSidAsync(scope, mpv, handle, "no")
        val resolvedUrl = StreamUrlResolver.resolveAbsoluteUrl(rawUrl, currentMediaUrl)
        val cache = segmentedCaches.computeIfAbsent(resolvedUrl) { SegmentedSubtitleCache(resolvedUrl) }
        activeSegmentedCache = cache
        if (cache.isInitialized) {
            onTimeUpdate(currentTimeProvider())
        }
        prefetchJob = scope.launch {
            runSegmentedPrefetchLoop(track, cache, generation)
        }
    }

    private suspend fun runSegmentedPrefetchLoop(
        track: SubtitleTrack,
        cache: SegmentedSubtitleCache,
        generation: Long
    ) {
        if (!ensurePlaylistLoaded(httpClient, track.name, cache)) return
        if (!isTrackStillActive(generation, track.id)) return
        onTimeUpdate(currentTimeProvider())
        while (isTrackStillActive(generation, track.id)) {
            val fetched = fetchNextChunks(httpClient, cache, currentTimeProvider())
            if (!isTrackStillActive(generation, track.id)) return
            if (fetched) {
                onTimeUpdate(currentTimeProvider())
            } else {
                delay(PREFETCH_POLL_INTERVAL_MS.milliseconds)
            }
        }
    }

    private fun isTrackStillActive(generation: Long, trackId: String): Boolean =
        scope.isActive && mediaGeneration.get() == generation && desiredTrack?.id == trackId

    private fun selectExternalSubtitle(
        handle: Pointer,
        track: SubtitleTrack,
        rawUrl: String,
        generation: Long
    ) {
        val resolvedUrl = StreamUrlResolver.resolveAbsoluteUrl(rawUrl, currentMediaUrl)
        val cachedSid = loadedSidByUrl[resolvedUrl]
        if (cachedSid != null) {
            setMpvSidAsync(scope, mpv, handle, cachedSid.toString())
            return
        }
        if (!inFlightUrls.add(resolvedUrl)) return
        scope.launch {
            try {
                loadExternalTrackIntoMpv(handle, track, resolvedUrl, generation)
            } finally {
                inFlightUrls.remove(resolvedUrl)
            }
        }
    }

    private fun loadExternalTrackIntoMpv(
        handle: Pointer,
        track: SubtitleTrack,
        resolvedUrl: String,
        generation: Long
    ) {
        if (mediaGeneration.get() != generation) return
        mpvSubLogger.d { "[MPV] sub-add: name='${track.name}', url='$resolvedUrl'" }
        val result = mpv.mpv_command(handle, buildSubAddArgs(resolvedUrl, track))
        if (result < 0) {
            val err = mpv.mpv_error_string(result) ?: result.toString()
            mpvSubLogger.w { "[MPV] sub-add failed ($err) for url='$resolvedUrl'" }
            return
        }
        if (mediaGeneration.get() != generation) return
        readMpvSid(mpv, handle)?.let { loadedSidByUrl[resolvedUrl] = it }
        reconcileDesiredSelection(handle, track)
    }

    private fun reconcileDesiredSelection(handle: Pointer, loadedTrack: SubtitleTrack) {
        val currentDesired = desiredTrack
        if (currentDesired == null) {
            val _ = mpv.mpv_set_property_string(handle, "sid", "no")
        } else if (currentDesired.id != loadedTrack.id) {
            select(currentDesired)
        }
    }

    private fun emitSubtitleText(text: String?) {
        val normalized = text?.takeIf { it.isNotBlank() }
        if (lastEmittedText != normalized) {
            lastEmittedText = normalized
            onSubtitleTextChanged(normalized)
        }
    }
}

private fun setMpvSidAsync(
    scope: CoroutineScope,
    mpv: MpvNative,
    handle: Pointer,
    sidValue: String
) {
    scope.launch {
        val _ = mpv.mpv_set_property_string(handle, "sid", sidValue)
    }
}

private suspend fun ensurePlaylistLoaded(
    httpClient: HttpClient,
    trackName: String,
    cache: SegmentedSubtitleCache
): Boolean {
    if (cache.isInitialized) return true
    val chunks = DesktopHlsSubtitleFetcher.fetchPlaylistChunks(httpClient, cache.resolvedUrl)
    if (chunks.isEmpty()) return false
    cache.chunks = chunks
    cache.isInitialized = true
    mpvSubLogger.d { "[MPV] Parsed ${chunks.size} HLS subtitle chunks for '$trackName'" }
    return true
}

private suspend fun fetchNextChunks(
    httpClient: HttpClient,
    cache: SegmentedSubtitleCache,
    currentTime: Double
): Boolean {
    val eligible = selectEligibleChunks(cache, currentTime)
    if (eligible.isEmpty()) return false
    val isCurrentChunkMissing = eligible.first().let { it.startSec <= currentTime && it.endSec >= currentTime }
    val batchSize = if (isCurrentChunkMissing) 1 else MAX_CONCURRENT_CHUNK_FETCHES
    val batch = eligible.take(batchSize)
    val results = coroutineScope {
        batch.map { chunk ->
            async { chunk to DesktopHlsSubtitleFetcher.fetchChunkCues(httpClient, chunk) }
        }.awaitAll()
    }
    results.forEach { (chunk, cues) ->
        if (cues != null) {
            cache.loadedCues[chunk.index] = cues
        } else {
            cache.failedAttempts[chunk.index] = (cache.failedAttempts[chunk.index] ?: 0) + 1
        }
    }
    return true
}

private fun resolveActiveCueText(cache: SegmentedSubtitleCache, currentTimeSec: Double): String? {
    val currentTimeMs = (currentTimeSec * MILLIS_PER_SECOND).toLong()
    val lines = cache.chunks
        .asSequence()
        .filter { chunk ->
            chunk.startSec <= currentTimeSec + CUE_MATCH_WINDOW_SEC &&
                chunk.endSec >= currentTimeSec - CUE_MATCH_WINDOW_SEC
        }
        .flatMap { chunk -> cache.loadedCues[chunk.index].orEmpty().asSequence() }
        .filter { cue -> cue.startMs <= currentTimeMs && currentTimeMs <= cue.endMs }
        .map { it.text.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .toList()
    return lines.takeIf { it.isNotEmpty() }?.joinToString("\n")
}

private fun selectEligibleChunks(
    cache: SegmentedSubtitleCache,
    currentTime: Double
): List<HlsSubtitleChunk> = cache.chunks
    .filter { chunk ->
        val inWindow = chunk.startSec <= currentTime + LOOKAHEAD_SEC &&
            chunk.endSec >= currentTime - LOOKBEHIND_SEC
        val notLoaded = !cache.loadedCues.containsKey(chunk.index)
        val retriesOk = (cache.failedAttempts[chunk.index] ?: 0) < MAX_CHUNK_RETRIES
        inWindow && notLoaded && retriesOk
    }
    .sortedBy { chunk ->
        when {
            chunk.startSec <= currentTime && chunk.endSec >= currentTime -> 0.0
            chunk.startSec > currentTime -> chunk.startSec - currentTime
            else -> PAST_CHUNK_PENALTY_SEC + (currentTime - chunk.endSec)
        }
    }

private fun readMpvSid(mpv: MpvNative, handle: Pointer): Int? {
    val ptr = mpv.mpv_get_property_string(handle, "sid") ?: return null
    return try {
        ptr.getString(0).toIntOrNull()
    } finally {
        mpv.mpv_free(ptr)
    }
}

private fun isSegmentedHlsSubtitle(url: String): Boolean =
    url.contains(".m3u8", ignoreCase = true) || url.contains("/subs/", ignoreCase = true)

private fun buildSubAddArgs(pathOrUrl: String, track: SubtitleTrack): Array<String?> {
    val title = track.name.takeIf { it.isNotBlank() }
    val lang = track.language?.takeIf { it.isNotBlank() }
    return when {
        title != null && lang != null -> arrayOf("sub-add", pathOrUrl, "select", title, lang)
        title != null -> arrayOf("sub-add", pathOrUrl, "select", title)
        else -> arrayOf("sub-add", pathOrUrl, "select")
    }
}
