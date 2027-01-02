package org.ensodai.avalonmediacard.core.player

import com.sun.jna.Pointer
import io.ktor.client.HttpClient
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds

private val mpvSubLogger = AppLogging.logger("DesktopMpvSubtitleLoader")

private const val MAX_CONCURRENT_CHUNK_FETCHES = 2
private const val PREFETCH_POLL_INTERVAL_MS = 200L
private const val SEEK_JUMP_THRESHOLD_SEC = 2.0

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
 *   через общее ядро [HlsSubtitleCore] с мгновенным пробуждением при перемотке.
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
    private val prefetchWakeup = Channel<Unit>(Channel.CONFLATED)

    @Volatile
    private var currentMediaUrl: String = ""

    @Volatile
    private var desiredTrack: SubtitleTrack? = null

    @Volatile
    private var activeSegmentedCache: SegmentedSubtitleCache? = null

    @Volatile
    private var lastEmittedText: String? = null

    @Volatile
    private var lastObservedTimeSec: Double = 0.0

    @Volatile
    private var prefetchJob: Job? = null

    fun reset(mediaUrl: String) {
        val previousBase = currentMediaUrl.substringBefore("?")
        val nextBase = mediaUrl.substringBefore("?")
        val isSameBaseMedia = previousBase.isNotBlank() && previousBase == nextBase
        mediaGeneration.incrementAndGet()
        prefetchJob?.cancel()
        prefetchJob = null
        activeSegmentedCache = null
        lastObservedTimeSec = 0.0
        emitSubtitleText(null)
        currentMediaUrl = mediaUrl
        loadedSidByUrl.clear()
        inFlightUrls.clear()
        if (!isSameBaseMedia) {
            segmentedCaches.clear()
        }
    }

    fun release() {
        reset("")
        prefetchWakeup.close()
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
        val prevTime = lastObservedTimeSec
        lastObservedTimeSec = currentTimeSec
        val cache = activeSegmentedCache ?: return
        if (!cache.isInitialized) return
        if (abs(currentTimeSec - prevTime) >= SEEK_JUMP_THRESHOLD_SEC) {
            prefetchWakeup.trySend(Unit)
        }
        val text = HlsSubtitleCore.resolveActiveCueText(
            chunks = cache.chunks,
            cuesForChunk = { idx -> cache.loadedCues[idx].orEmpty() },
            currentTimeSec = currentTimeSec
        )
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
                withTimeoutOrNull(PREFETCH_POLL_INTERVAL_MS.milliseconds) {
                    prefetchWakeup.receive()
                }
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
    val eligible = HlsSubtitleCore.selectEligibleChunks(
        chunks = cache.chunks,
        loadedIndices = cache.loadedCues.keys,
        failedAttempts = cache.failedAttempts,
        currentTimeSec = currentTime
    )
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
