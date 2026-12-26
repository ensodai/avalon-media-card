package org.ensodai.avalonmediacard.plugins.rutube.data.network.dto

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * Root response from the Rutube search endpoint (`/api/search/video/`).
 */
@Serializable
data class RutubeSearchResponseDto(
    val results: List<RutubeVideoDto> = emptyList(),
    @SerialName("has_next") val hasNext: Boolean = false,
    @SerialName("next_page") val nextPage: String? = null
)

/**
 * Visibility and restriction flags for a Rutube video item.
 */
@Serializable
data class RutubeVideoFlagsDto(
    @SerialName("is_adult") val isAdult: Boolean = false,
    @SerialName("is_locked") val isLocked: Boolean = false,
    @SerialName("is_paid") val isPaid: Boolean = false,
    @SerialName("is_deleted") val isDeleted: Boolean = false,
    @SerialName("is_hidden") val isHidden: Boolean = false,
    @SerialName("is_livestream") val isLivestream: Boolean = false
) {
    val isPlayablePublic: Boolean
        get() = !isDeleted && !isHidden && !isLocked && !isPaid && !isAdult && !isLivestream
}

/**
 * Media preview and taxonomy fields for a Rutube video item.
 */
@Serializable
data class RutubeVideoMediaDto(
    @SerialName("thumbnail_url") val thumbnailUrl: String? = null,
    @SerialName("picture_url") val pictureUrl: String? = null,
    @SerialName("tv_show_id") val tvShowId: Long? = null,
    val author: RutubeAuthorDto? = null,
    val category: RutubeCategoryDto? = null
)

/**
 * Data Transfer Object representing an individual video item returned by Rutube search.
 */
@Serializable(with = RutubeVideoDtoSerializer::class)
data class RutubeVideoDto(
    val id: String,
    val title: String,
    val duration: Long = 0L,
    val flags: RutubeVideoFlagsDto = RutubeVideoFlagsDto(),
    val media: RutubeVideoMediaDto = RutubeVideoMediaDto()
) {
    val thumbnailUrl: String? get() = media.thumbnailUrl
    val pictureUrl: String? get() = media.pictureUrl
    val author: RutubeAuthorDto? get() = media.author
    val category: RutubeCategoryDto? get() = media.category
    val tvShowId: Long? get() = media.tvShowId
}

/**
 * Flat JSON serializer preserving Rutube's wire format while keeping [RutubeVideoDto] compact.
 */
object RutubeVideoDtoSerializer : KSerializer<RutubeVideoDto> {
    private val delegateSerializer = JsonObject.serializer()
    override val descriptor: SerialDescriptor = delegateSerializer.descriptor

    override fun deserialize(decoder: Decoder): RutubeVideoDto {
        val jsonDecoder = decoder as JsonDecoder
        val obj = jsonDecoder.decodeJsonElement() as JsonObject
        val json = jsonDecoder.json
        val flags = RutubeVideoFlagsDto(
            isAdult = obj["is_adult"]?.jsonPrimitive?.booleanOrNull ?: false,
            isLocked = obj["is_locked"]?.jsonPrimitive?.booleanOrNull ?: false,
            isPaid = obj["is_paid"]?.jsonPrimitive?.booleanOrNull ?: false,
            isDeleted = obj["is_deleted"]?.jsonPrimitive?.booleanOrNull ?: false,
            isHidden = obj["is_hidden"]?.jsonPrimitive?.booleanOrNull ?: false,
            isLivestream = obj["is_livestream"]?.jsonPrimitive?.booleanOrNull ?: false
        )
        val media = RutubeVideoMediaDto(
            thumbnailUrl = obj["thumbnail_url"]?.jsonPrimitive?.contentOrNull,
            pictureUrl = obj["picture_url"]?.jsonPrimitive?.contentOrNull,
            tvShowId = obj["tv_show_id"]?.jsonPrimitive?.longOrNull,
            author = obj["author"]?.let { json.decodeFromJsonElement<RutubeAuthorDto>(it) },
            category = obj["category"]?.let { json.decodeFromJsonElement<RutubeCategoryDto>(it) }
        )
        return RutubeVideoDto(
            id = obj["id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            duration = obj["duration"]?.jsonPrimitive?.longOrNull ?: 0L,
            flags = flags,
            media = media
        )
    }

    override fun serialize(encoder: Encoder, value: RutubeVideoDto) {
        val jsonEncoder = encoder as JsonEncoder
        val json = jsonEncoder.json
        val obj = buildJsonObject {
            put("id", value.id)
            put("title", value.title)
            put("duration", value.duration)
            value.media.thumbnailUrl?.let { put("thumbnail_url", it) }
            value.media.pictureUrl?.let { put("picture_url", it) }
            put("is_adult", value.flags.isAdult)
            put("is_locked", value.flags.isLocked)
            put("is_paid", value.flags.isPaid)
            put("is_deleted", value.flags.isDeleted)
            put("is_hidden", value.flags.isHidden)
            put("is_livestream", value.flags.isLivestream)
            value.media.tvShowId?.let { put("tv_show_id", it) }
            value.media.author?.let { put("author", json.encodeToJsonElement(it)) }
            value.media.category?.let { put("category", json.encodeToJsonElement(it)) }
        }
        jsonEncoder.encodeJsonElement(obj)
    }
}

/**
 * Author / Channel metadata for a Rutube video.
 */
@Serializable
data class RutubeAuthorDto(
    val id: Long? = null,
    val name: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null
)

/**
 * Category metadata for a Rutube video.
 */
@Serializable
data class RutubeCategoryDto(
    val id: Int? = null,
    val name: String? = null
)

/**
 * Response from Rutube video play options endpoint (`/api/play/options/{id}/`).
 */
@Serializable
data class RutubePlayOptionsDto(
    @SerialName("video_id") val videoId: String? = null,
    val title: String? = null,
    @SerialName("thumbnail_url") val thumbnailUrl: String? = null,
    @SerialName("video_balancer") val videoBalancer: RutubeVideoBalancerDto? = null
)

/**
 * Balancer containing master HLS stream URLs.
 */
@Serializable
data class RutubeVideoBalancerDto(
    val default: String? = null,
    val m3u8: String? = null
)
