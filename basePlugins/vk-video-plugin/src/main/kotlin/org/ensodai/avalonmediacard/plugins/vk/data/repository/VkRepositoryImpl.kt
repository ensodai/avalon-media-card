package org.ensodai.avalonmediacard.plugins.vk.data.repository

import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack
import org.ensodai.avalonmediacard.contract.plugins.VideoQuality
import org.ensodai.avalonmediacard.plugins.vk.data.network.VkApiClient
import org.ensodai.avalonmediacard.plugins.vk.data.network.dto.VkAlbumDto
import org.ensodai.avalonmediacard.plugins.vk.data.network.dto.VkSubtitleDto
import org.ensodai.avalonmediacard.plugins.vk.data.network.dto.VkVideoDto
import org.ensodai.avalonmediacard.plugins.vk.data.network.dto.VkVideoFilesDto
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkAlbumItem
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkVideoItem
import org.ensodai.avalonmediacard.plugins.vk.domain.repository.VkRepository

class VkRepositoryImpl(
    private val apiClient: VkApiClient
) : VkRepository {

    override suspend fun search(query: String): List<VkVideoItem> =
        apiClient.searchVideos(query).mapNotNull { it.toDomain() }

    override suspend fun searchAlbums(query: String): List<VkAlbumItem> =
        apiClient.searchAlbums(query).map { it.toDomain() }

    override suspend fun getAlbumVideos(ownerId: Long, albumId: Long): List<VkVideoItem> =
        apiClient.getAlbumVideos(ownerId, albumId).mapNotNull { it.toDomain() }

    override suspend fun getVideo(ownerId: Long, videoId: Long): VkVideoItem? =
        apiClient.getVideo(ownerId, videoId)?.toDomain()

    private fun VkAlbumDto.toDomain(): VkAlbumItem {
        val preview = image?.maxByOrNull { (it.width ?: 0) * (it.height ?: 0) }?.url
        return VkAlbumItem(
            id = id,
            ownerId = ownerId,
            title = title.trim(),
            count = count,
            previewUrl = preview
        )
    }

    private fun VkVideoDto.toDomain(): VkVideoItem? {
        val videoFiles = files ?: return null
        val qualities = videoFiles.extractQualities()
        val bestQuality = qualities.firstOrNull()?.label ?: "1080p"
        val directUrl = qualities.firstOrNull()?.url ?: videoFiles.hls ?: ""
        return if (directUrl.isBlank() && qualities.isEmpty()) {
            null
        } else {
            VkVideoItem(
                id = id,
                ownerId = ownerId,
                title = title.trim(),
                description = description,
                durationSeconds = duration.toDouble(),
                qualities = qualities,
                bestQuality = bestQuality,
                directUrl = directUrl,
                hlsUrl = videoFiles.hls,
                subtitles = subtitles?.mapNotNull { it.toDomainTrack() } ?: emptyList(),
                ownerName = ownerName
            )
        }
    }
}

private fun VkVideoFilesDto.extractQualities(): List<VideoQuality> = buildList {
    val entries = listOf(
        mp42160 to "2160p (4K)",
        mp41440 to "1440p (2K)",
        mp41080 to "1080p",
        mp4720 to "720p",
        mp4480 to "480p",
        mp4360 to "360p",
        mp4240 to "240p",
        mp4144 to "144p"
    )
    entries.forEach { (url, label) ->
        if (!url.isNullOrBlank()) add(VideoQuality(label = label, url = url))
    }
}

private fun VkSubtitleDto.toDomainTrack(): SubtitleTrack? {
    val trackUrl = url?.takeIf { it.isNotBlank() } ?: return null
    val resolvedName = manifestName ?: title ?: lang ?: "Субтитры"
    return SubtitleTrack(
        id = lang ?: resolvedName,
        name = resolvedName,
        language = lang,
        isExternal = true,
        url = trackUrl
    )
}
