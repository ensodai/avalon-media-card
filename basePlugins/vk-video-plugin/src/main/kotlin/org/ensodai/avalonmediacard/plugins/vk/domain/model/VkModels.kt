package org.ensodai.avalonmediacard.plugins.vk.domain.model

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack
import org.ensodai.avalonmediacard.contract.plugins.VideoQuality

@JvmInline
value class VkTitle(val value: String)

@JvmInline
value class VkQualityLabel(val value: String)

@JvmInline
value class VkStreamUrl(val value: String)

@JvmInline
value class VkRawTitle(val value: String)

@JvmInline
value class VkSourceId(val value: String)

@JvmInline
value class VkSearchQuery(val value: String)

@JvmInline
value class VkTextValue(val value: String)

sealed interface VkOptionalText {
    data object Absent : VkOptionalText
    data class Present(val text: VkTextValue) : VkOptionalText
}

sealed interface VkVideoLookup {
    data object NotFound : VkVideoLookup
    data class Found(val video: VkVideoItem) : VkVideoLookup
}

sealed interface VkUserOwner {
    data object Anonymous : VkUserOwner
    data class Authenticated(val userId: Uuid) : VkUserOwner
}

data class VkVideoIdentity(
    val id: Long,
    val ownerId: Long,
    val title: VkTitle,
    val description: VkOptionalText,
    val ownerName: VkOptionalText
)

data class VkVideoMedia(
    val qualities: List<VideoQuality>,
    val bestQuality: VkQualityLabel,
    val directUrl: VkStreamUrl,
    val hlsUrl: VkOptionalText,
    val subtitles: List<SubtitleTrack>
)

/**
 * Domain representation of a VK video item with extracted multi-quality stream URLs.
 */
data class VkVideoItem(
    val identity: VkVideoIdentity,
    val durationSeconds: Double,
    val media: VkVideoMedia
)

/**
 * Matched episode for TV series parsing.
 */
data class VkEpisodeMatch(
    val video: VkVideoItem,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val rawTitle: VkRawTitle
)

/**
 * Domain representation of a VK Video album / playlist.
 */
data class VkAlbumItem(
    val id: Long,
    val ownerId: Long,
    val title: VkTitle,
    val count: Int,
    val previewUrl: VkOptionalText
)
