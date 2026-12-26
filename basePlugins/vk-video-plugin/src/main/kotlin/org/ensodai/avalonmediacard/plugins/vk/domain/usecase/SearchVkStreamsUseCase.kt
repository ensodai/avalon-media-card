package org.ensodai.avalonmediacard.plugins.vk.domain.usecase

import kotlin.math.abs
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.plugins.vk.VkPlugin
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkOptionalText
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkSearchQuery
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkTextValue
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkTitle
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkVideoItem
import org.ensodai.avalonmediacard.plugins.vk.domain.repository.VkRepository

private sealed interface OptionalInt {
    data object Absent : OptionalInt
    data class Present(val value: Int) : OptionalInt
}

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

    suspend fun execute(key: MediaKey): List<MediaStream> {
        if (key.type != EntityType.MOVIE) return emptyList()

        val metadata = suspendRunCatching { context.catalog.getMediaDetails(key) }
            .onFailure { logger.warn("VK Video: Failed to fetch metadata for $key: ${it.message.orEmpty()}") }
            .getOrNull()

        val mainTitle = metadata?.title?.trim().orEmpty()
        return if (mainTitle.isBlank()) {
            emptyList()
        } else {
            val origTitle = metadata?.originalTitle?.trim()
                ?.takeIf { it.isNotBlank() }
                ?.let { VkOptionalText.Present(VkTextValue(it)) }
                ?: VkOptionalText.Absent
            val releaseYear = metadata?.releaseDate
                ?.take(YEAR_PREFIX_LENGTH)
                ?.toIntOrNull()
                ?.let { OptionalInt.Present(it) }
                ?: OptionalInt.Absent
            val durationMinutes = metadata?.runtime
                ?.let { OptionalInt.Present(it) }
                ?: OptionalInt.Absent
            searchMovies(VkTitle(mainTitle), origTitle, releaseYear, durationMinutes)
        }
    }

    private suspend fun searchMovies(
        mainTitle: VkTitle,
        origTitle: VkOptionalText,
        releaseYear: OptionalInt,
        durationMinutes: OptionalInt
    ): List<MediaStream> {
        val queries = buildSearchQueries(mainTitle, origTitle, releaseYear)
        logger.info("VK Video: Searching movies for '${mainTitle.value}' (queries=$queries)")

        val collectedVideos = collectCandidateVideos(queries)
        val targetRuntimeSec = when (durationMinutes) {
            is OptionalInt.Absent -> OptionalInt.Absent
            is OptionalInt.Present -> OptionalInt.Present(durationMinutes.value * SECONDS_PER_MINUTE)
        }
        val streams = collectedVideos
            .filter { isMatchingMovie(it, targetRuntimeSec) }
            .map { toMediaStream(it) }

        logger.info("VK Video: Found ${streams.size} movie streams for '${mainTitle.value}'")
        return streams
    }

    private fun buildSearchQueries(
        mainTitle: VkTitle,
        origTitle: VkOptionalText,
        releaseYear: OptionalInt
    ): List<VkSearchQuery> = buildList {
        val yearValue = (releaseYear as? OptionalInt.Present)?.value
        if (yearValue != null) add(VkSearchQuery("${mainTitle.value} $yearValue"))
        add(VkSearchQuery(mainTitle.value))
        val original = (origTitle as? VkOptionalText.Present)?.text?.value
        if (!original.isNullOrBlank() && !original.equals(mainTitle.value, ignoreCase = true)) {
            if (yearValue != null) add(VkSearchQuery("$original $yearValue"))
            add(VkSearchQuery(original))
        }
    }.distinct()

    private suspend fun collectCandidateVideos(queries: List<VkSearchQuery>): List<VkVideoItem> {
        val collected = linkedMapOf<String, VkVideoItem>()
        for (query in queries) {
            if (collected.size >= MAX_COLLECTED_VIDEOS) break
            repository.search(query).forEach { item ->
                val uniqueKey = "${item.identity.ownerId}_${item.identity.id}"
                collected.putIfAbsent(uniqueKey, item)
            }
        }
        return collected.values.toList()
    }

    private fun isMatchingMovie(video: VkVideoItem, targetRuntimeSec: OptionalInt): Boolean {
        val titleLower = video.identity.title.value.lowercase()
        val hasDisallowedWord = stopWords.any { titleLower.contains(it) } ||
            seriesKeywords.any { titleLower.contains(it) }
        if (hasDisallowedWord) return false

        val duration = video.durationSeconds
        return when (targetRuntimeSec) {
            is OptionalInt.Present -> {
                if (targetRuntimeSec.value > 0) {
                    val diffRatio = abs(duration - targetRuntimeSec.value) / targetRuntimeSec.value.toDouble()
                    diffRatio <= DURATION_DIFF_TOLERANCE && duration >= MIN_MATCH_DURATION_SEC
                } else {
                    duration >= MIN_FALLBACK_DURATION_SEC
                }
            }
            is OptionalInt.Absent -> duration >= MIN_FALLBACK_DURATION_SEC
        }
    }

    private fun toMediaStream(video: VkVideoItem): MediaStream {
        val directUrl = video.media.directUrl.value
        val quality = video.media.bestQuality.value
        val format = if (directUrl.contains(".mp4")) "MP4" else "HLS"
        val hlsUrl = (video.media.hlsUrl as? VkOptionalText.Present)?.text?.value
        val streamType = if (directUrl.endsWith(".m3u8") || hlsUrl == directUrl) {
            StreamType.Hls
        } else {
            StreamType.DirectUrl
        }
        val ownerName = (video.identity.ownerName as? VkOptionalText.Present)?.text?.value
        val channelSubtitle = ownerName?.let { "Канал «$it» • $quality" }
            ?: "VK Video • $quality"

        return MediaStream(
            id = "vk_movie_${video.identity.ownerId}_${video.identity.id}",
            title = video.identity.title.value,
            url = directUrl,
            type = streamType,
            quality = quality,
            format = format,
            videoCodec = "H.264",
            sourceName = "VK Video",
            durationSeconds = video.durationSeconds,
            isMapped = true,
            episodeName = channelSubtitle,
            qualityVariants = video.media.qualities,
            subtitleTracks = video.media.subtitles,
            headers = VkPlugin.STREAM_HEADERS
        )
    }
}
