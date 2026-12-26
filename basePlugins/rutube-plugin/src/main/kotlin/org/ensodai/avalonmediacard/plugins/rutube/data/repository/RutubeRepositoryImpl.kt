package org.ensodai.avalonmediacard.plugins.rutube.data.repository

import java.util.concurrent.ConcurrentHashMap
import org.ensodai.avalonmediacard.contract.plugins.VideoQuality
import org.ensodai.avalonmediacard.plugins.rutube.data.network.RutubeApiClient
import org.ensodai.avalonmediacard.plugins.rutube.data.network.dto.RutubeVideoDto
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeAuthorId
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeOptionalAuthorId
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeOptionalDuration
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeOptionalText
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeQuery
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeStreamInfo
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeStreamInfoLookup
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeStreamUrl
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeTextValue
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeVideoId
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeVideoItem
import org.ensodai.avalonmediacard.plugins.rutube.domain.repository.RutubeRepository

private const val HEIGHT_1080 = 1080
private const val WIDTH_1080 = 1900
private const val MIN_HEIGHT_1080 = 1000
private const val HEIGHT_720 = 720
private const val WIDTH_720 = 1200
private const val MIN_HEIGHT_720 = 700
private const val HEIGHT_480 = 480
private const val WIDTH_480 = 800
private const val MIN_HEIGHT_480 = 400
private const val HEIGHT_360 = 360
private const val WIDTH_360 = 600
private const val MIN_HEIGHT_360 = 300

/**
 * **Rutube Repository Implementation**
 *
 * Implements [RutubeRepository] by delegating to [RutubeApiClient] and mapping DTOs into domain models.
 */
class RutubeRepositoryImpl(
    private val apiClient: RutubeApiClient
) : RutubeRepository {

    private val streamInfoCache = ConcurrentHashMap<String, RutubeStreamInfo>()

    override suspend fun searchVideos(
        query: RutubeQuery,
        duration: RutubeOptionalDuration,
        limit: Int,
        page: Int
    ): List<RutubeVideoItem> {
        val durationValue = (duration as? RutubeOptionalDuration.Present)?.filter?.value
        return mapVideos(apiClient.searchVideos(query.value, durationValue, limit, page))
    }

    override suspend fun getAuthorVideos(authorId: RutubeAuthorId, limit: Int): List<RutubeVideoItem> =
        mapVideos(apiClient.getAuthorVideos(authorId = authorId.value, limit = limit))

    private fun mapVideos(dtos: List<RutubeVideoDto>): List<RutubeVideoItem> = dtos
        .filter { dto -> dto.flags.isPlayablePublic }
        .map { dto ->
            val poster = (dto.pictureUrl ?: dto.thumbnailUrl)
                ?.takeIf { it.isNotBlank() }
                ?.let { RutubeOptionalText.Present(RutubeTextValue(it)) }
                ?: RutubeOptionalText.Absent
            val authorName = dto.author?.name
                ?.takeIf { it.isNotBlank() }
                ?.let { RutubeOptionalText.Present(RutubeTextValue(it)) }
                ?: RutubeOptionalText.Absent
            val authorId = dto.author?.id
                ?.toString()
                ?.let { RutubeOptionalAuthorId.Present(RutubeAuthorId(it)) }
                ?: RutubeOptionalAuthorId.Absent
            RutubeVideoItem(
                id = RutubeVideoId(dto.id),
                title = RutubeTextValue(dto.title.trim()),
                durationSeconds = dto.duration.toDouble(),
                posterUrl = poster,
                authorName = authorName,
                authorId = authorId
            )
        }

    override suspend fun getStreamInfo(videoId: RutubeVideoId): RutubeStreamInfoLookup {
        val cached = streamInfoCache[videoId.value]
        if (cached != null) return RutubeStreamInfoLookup.Found(cached)
        val options = apiClient.getPlayOptions(videoId.value)
        val balancerUrl = options?.videoBalancer?.m3u8 ?: options?.videoBalancer?.default
            ?: return RutubeStreamInfoLookup.Missing
        val masterText = apiClient.fetchMasterPlaylistText(balancerUrl)
        val qualities = if (!masterText.isNullOrBlank()) parseMasterPlaylist(masterText) else emptyList()
        val info = RutubeStreamInfo(
            videoId = videoId,
            title = RutubeTextValue(options?.title ?: "Rutube Stream"),
            masterHlsUrl = RutubeStreamUrl(qualities.firstOrNull()?.url ?: balancerUrl),
            qualities = qualities.ifEmpty { listOf(VideoQuality("1080p", balancerUrl)) }
        )
        streamInfoCache[videoId.value] = info
        return RutubeStreamInfoLookup.Found(info)
    }

    private fun parseMasterPlaylist(playlistText: String): List<VideoQuality> {
        val variants = mutableListOf<Pair<Int, VideoQuality>>()
        val seenLabels = mutableSetOf<String>()
        var currentResolution: String? = null
        var currentBandwidth: Int? = null

        for (line in playlistText.lines()) {
            val trimmed = line.trim()
            if (trimmed.startsWith("#EXT-X-STREAM-INF:")) {
                currentResolution = RESOLUTION_REGEX.find(trimmed)?.groupValues?.get(1)
                currentBandwidth = BANDWIDTH_REGEX.find(trimmed)?.groupValues?.get(1)?.toIntOrNull()
            } else if (trimmed.startsWith("http") && !trimmed.startsWith("#")) {
                val (sortKey, quality) = parseQualityVariant(trimmed, currentResolution, currentBandwidth)
                if (seenLabels.add(quality.label)) {
                    variants.add(sortKey to quality)
                }
                currentResolution = null
                currentBandwidth = null
            }
        }
        return variants.sortedByDescending { it.first }.map { it.second }
    }

    companion object {
        private val RESOLUTION_REGEX = Regex("""RESOLUTION=(\d+x\d+)""")
        private val BANDWIDTH_REGEX = Regex("""BANDWIDTH=(\d+)""")
    }
}

private fun parseQualityVariant(
    streamUrl: String,
    resolution: String?,
    bandwidth: Int?
): Pair<Int, VideoQuality> {
    val height = resolution?.substringAfter("x")?.toIntOrNull() ?: (bandwidth ?: 0)
    val width = resolution?.substringBefore("x")?.toIntOrNull() ?: 0
    val sortKey = resolveQualitySortKey(height, width)
    val label = "${sortKey}p"
    return sortKey to VideoQuality(label = label, url = streamUrl)
}

private fun resolveQualitySortKey(height: Int, width: Int): Int = when {
    height >= MIN_HEIGHT_1080 || width >= WIDTH_1080 -> HEIGHT_1080
    height >= MIN_HEIGHT_720 || width >= WIDTH_720 -> HEIGHT_720
    height >= MIN_HEIGHT_480 || width >= WIDTH_480 -> HEIGHT_480
    height >= MIN_HEIGHT_360 || width >= WIDTH_360 -> HEIGHT_360
    else -> height
}
