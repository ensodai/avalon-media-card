package org.ensodai.avalonmediacard.plugins.vk.domain.usecase

import kotlin.math.abs
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.plugins.vk.VkPlugin
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkVideoItem
import org.ensodai.avalonmediacard.plugins.vk.domain.repository.VkRepository

/**
 * Executes high-precision discovery of full movie streams from VK Video.
 * Strictly limited to Movies (EntityType.MOVIE) to guarantee high relevance and zero UI clutter for TV series.
 */
class SearchVkStreamsUseCase(
    private val context: PluginContext,
    private val repository: VkRepository
) {
    private val logger = context.logger

    private val stopWords = listOf(
        "трейлер", "trailer", "тизер", "teaser", "клип", "clip", "обзор", "разбор",
        "реакция", "reaction", "факты", "сцены", "саундтрек", "ost", "shorts", "съемки",
        "фильм о фильме", "нарезка", "отрывок", "фрагмент", "сериал", "сезон", "серия"
    )

    private val seriesKeywords = listOf("сезон", "серия", "все серии")

    private companion object {
        const val MAX_COLLECTED_VIDEOS = 25
        const val DURATION_DIFF_TOLERANCE = 0.20
        const val MIN_MATCH_DURATION_SEC = 2700
        const val MIN_FALLBACK_DURATION_SEC = 3600
        const val SECONDS_PER_MINUTE = 60
        const val YEAR_PREFIX_LENGTH = 4
    }

    suspend fun execute(
        key: MediaKey,
        season: Int?,
        episode: Int?,
        userId: Uuid?
    ): List<MediaStream> {
        if (key.type != EntityType.MOVIE) return emptyList()

        val metadata = suspendRunCatching { context.catalog.getMediaDetails(key) }
            .onFailure { logger.warn("VK Video: Failed to fetch metadata for $key: ${it.message}") }
            .getOrNull()

        val mainTitle = metadata?.title?.trim().orEmpty()
        return if (mainTitle.isBlank()) {
            emptyList()
        } else {
            val origTitle = metadata?.originalTitle?.trim()
            val releaseYear = metadata?.releaseDate?.take(YEAR_PREFIX_LENGTH)?.toIntOrNull()
            searchMovies(mainTitle, origTitle, releaseYear, metadata?.runtime)
        }
    }

    private suspend fun searchMovies(
        mainTitle: String,
        origTitle: String?,
        releaseYear: Int?,
        durationMinutes: Int?
    ): List<MediaStream> {
        val queries = buildSearchQueries(mainTitle, origTitle, releaseYear)
        logger.info("VK Video: Searching movies for '$mainTitle' (queries=$queries)")

        val collectedVideos = collectCandidateVideos(queries)
        val targetRuntimeSec = durationMinutes?.let { it * SECONDS_PER_MINUTE }
        val streams = collectedVideos
            .filter { isMatchingMovie(it, targetRuntimeSec) }
            .map { toMediaStream(it) }

        logger.info("VK Video: Found ${streams.size} movie streams for '$mainTitle'")
        return streams
    }

    private fun buildSearchQueries(mainTitle: String, origTitle: String?, releaseYear: Int?): List<String> =
        buildList {
            if (releaseYear != null) add("$mainTitle $releaseYear")
            add(mainTitle)
            if (!origTitle.isNullOrBlank() && !origTitle.equals(mainTitle, ignoreCase = true)) {
                if (releaseYear != null) add("$origTitle $releaseYear")
                add(origTitle)
            }
        }.distinct()

    private suspend fun collectCandidateVideos(queries: List<String>): List<VkVideoItem> {
        val collected = linkedMapOf<String, VkVideoItem>()
        for (query in queries) {
            if (collected.size >= MAX_COLLECTED_VIDEOS) break
            repository.search(query).forEach { item ->
                val uniqueKey = "${item.ownerId}_${item.id}"
                collected.putIfAbsent(uniqueKey, item)
            }
        }
        return collected.values.toList()
    }

    private fun isMatchingMovie(video: VkVideoItem, targetRuntimeSec: Int?): Boolean {
        val titleLower = video.title.lowercase()
        val hasDisallowedWord = stopWords.any { titleLower.contains(it) } ||
            seriesKeywords.any { titleLower.contains(it) }
        if (hasDisallowedWord) return false

        val duration = video.durationSeconds
        return if (targetRuntimeSec != null && targetRuntimeSec > 0) {
            val diffRatio = abs(duration - targetRuntimeSec) / targetRuntimeSec.toDouble()
            diffRatio <= DURATION_DIFF_TOLERANCE && duration >= MIN_MATCH_DURATION_SEC
        } else {
            duration >= MIN_FALLBACK_DURATION_SEC
        }
    }

    private fun toMediaStream(video: VkVideoItem): MediaStream {
        val format = if (video.directUrl.contains(".mp4")) "MP4" else "HLS"
        val streamType = if (video.directUrl.endsWith(".m3u8") || video.hlsUrl == video.directUrl) {
            StreamType.Hls
        } else {
            StreamType.DirectUrl
        }
        val channelSubtitle = video.ownerName?.let { "Канал «$it» • ${video.bestQuality}" }
            ?: "VK Video • ${video.bestQuality}"

        return MediaStream(
            id = "vk_movie_${video.ownerId}_${video.id}",
            title = video.title,
            url = video.directUrl,
            type = streamType,
            quality = video.bestQuality,
            format = format,
            videoCodec = "H.264",
            sourceName = "VK Video",
            durationSeconds = video.durationSeconds,
            isMapped = true,
            episodeName = channelSubtitle,
            qualityVariants = video.qualities,
            subtitleTracks = video.subtitles,
            headers = VkPlugin.STREAM_HEADERS
        )
    }
}
