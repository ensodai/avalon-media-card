package org.ensodai.avalonmediacard.plugins.vk.data.repository

import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack
import org.ensodai.avalonmediacard.contract.plugins.VideoQuality
import org.ensodai.avalonmediacard.plugins.vk.data.network.VkApiClient
import org.ensodai.avalonmediacard.plugins.vk.data.network.dto.VkAlbumDto
import org.ensodai.avalonmediacard.plugins.vk.data.network.dto.VkSubtitleDto
import org.ensodai.avalonmediacard.plugins.vk.data.network.dto.VkVideoDto
import org.ensodai.avalonmediacard.plugins.vk.data.network.dto.VkVideoFilesDto
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkAlbumItem
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkOptionalText
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkQualityLabel
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkSearchQuery
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkStreamUrl
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkTextValue
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkTitle
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkVideoIdentity
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkVideoItem
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkVideoLookup
import org.ensodai.avalonmediacard.plugins.vk.domain.model.VkVideoMedia
import org.ensodai.avalonmediacard.plugins.vk.domain.repository.VkRepository

class VkRepositoryImpl(
    private val apiClient: VkApiClient
) : VkRepository {

    override suspend fun search(query: VkSearchQuery): List<VkVideoItem> =
        apiClient.searchVideos(query.value).mapNotNull { it.toDomain() }

    override suspend fun searchAlbums(query: VkSearchQuery): List<VkAlbumItem> =
        apiClient.searchAlbums(query.value).map { it.toDomain() }

    override suspend fun getAlbumVideos(ownerId: Long, albumId: Long): List<VkVideoItem> =
        apiClient.getAlbumVideos(ownerId, albumId).mapNotNull { it.toDomain() }

    override suspend fun getVideo(ownerId: Long, videoId: Long): VkVideoLookup {
        val domain = apiClient.getVideo(ownerId, videoId)?.toDomain()
        return if (domain != null) VkVideoLookup.Found(domain) else VkVideoLookup.NotFound
    }

    private fun VkAlbumDto.toDomain(): VkAlbumItem {
        val preview = image?.maxByOrNull { (it.width ?: 0) * (it.height ?: 0) }?.url
        return VkAlbumItem(
            id = id,
            ownerId = ownerId,
            title = VkTitle(title.trim()),
            count = count,
            previewUrl = preview.toOptionalText()
        )
    }

    private fun VkVideoDto.toDomain(): VkVideoItem? {
        val videoFiles = files ?: return null
        val qualities = videoFiles.extractQualities()
        val bestQuality = qualities.firstOrNull()?.label ?: "1080p"
        val directUrl = (qualities.firstOrNull()?.url ?: videoFiles.hls).orEmpty()
        return if (directUrl.isBlank() && qualities.isEmpty()) {
            null
        } else {
            VkVideoItem(
                identity = VkVideoIdentity(
                    id = id,
                    ownerId = ownerId,
                    title = VkTitle(title.trim()),
                    description = metadata.description.toOptionalText(),
                    ownerName = metadata.ownerName.toOptionalText()
                ),
                durationSeconds = metadata.duration.toDouble(),
                media = VkVideoMedia(
                    qualities = qualities,
                    bestQuality = VkQualityLabel(bestQuality),
                    directUrl = VkStreamUrl(directUrl),
                    hlsUrl = videoFiles.hls.toOptionalText(),
                    subtitles = subtitles?.mapNotNull { it.toDomainTrack() }.orEmpty()
                )
            )
        }
    }
}

private fun String?.toOptionalText(): VkOptionalText =
    if (this != null) VkOptionalText.Present(VkTextValue(this)) else VkOptionalText.Absent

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
