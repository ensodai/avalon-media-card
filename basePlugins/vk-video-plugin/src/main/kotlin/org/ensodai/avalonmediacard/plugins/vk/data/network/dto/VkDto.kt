package org.ensodai.avalonmediacard.plugins.vk.data.network.dto

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

@Serializable
data class VkMethodAnonymTokenResponse(
    val response: VkMethodAnonymTokenDataDto? = null,
    val error: VkErrorDto? = null
)

@Serializable
data class VkMethodAnonymTokenDataDto(
    val token: String? = null,
    @SerialName("expired_at") val expiredAt: Long? = null
)

@Serializable
data class VkAnonymTokenResponse(
    val data: VkAnonymTokenDataDto? = null,
    val error: VkErrorDto? = null
)

@Serializable
data class VkAnonymTokenDataDto(
    @SerialName("access_token") val accessToken: String? = null,
    val expires: Long? = null,
    @SerialName("expired_at") val expiredAt: Long? = null
)

@Serializable
data class VkRootResponseDto(
    val response: VkCatalogResponseDto? = null,
    val error: VkErrorDto? = null
)

@Serializable
data class VkErrorDto(
    @SerialName("error_code") val errorCode: Int? = null,
    @SerialName("error_msg") val errorMsg: String? = null
)

@Serializable
data class VkCatalogResponseDto(
    @SerialName("catalog_videos") val catalogVideos: List<VkCatalogVideoDto> = emptyList(),
    val albums: List<VkAlbumDto> = emptyList(),
    val videos: List<VkVideoDto> = emptyList()
)

@Serializable
data class VkAlbumDto(
    val id: Long,
    @SerialName("owner_id") val ownerId: Long,
    val title: String,
    val count: Int = 0,
    val image: List<VkImageDto>? = null,
    @SerialName("updated_time") val updatedTime: Long? = null
)

@Serializable
data class VkVideoGetResponseDto(
    val response: VkVideoGetPayloadDto? = null,
    val error: VkErrorDto? = null
)

@Serializable
data class VkVideoGetPayloadDto(
    val count: Int = 0,
    val items: List<VkVideoDto> = emptyList()
)

@Serializable
data class VkCatalogVideoDto(
    val video: VkVideoDto? = null
)

@Serializable(with = VkVideoDtoSerializer::class)
data class VkVideoDto(
    val id: Long,
    val ownerId: Long,
    val title: String,
    val metadata: VkVideoMetadataDto,
    val files: VkVideoFilesDto?,
    val subtitles: List<VkSubtitleDto>?
)

@Serializable
data class VkVideoMetadataDto(
    val description: String? = null,
    val duration: Long = 0L,
    val ownerName: String? = null
)

@Serializable(with = VkVideoFilesDtoSerializer::class)
data class VkVideoFilesDto(
    val entries: Map<String, String>
) {
    val mp42160: String? get() = entries["mp4_2160"]
    val mp41440: String? get() = entries["mp4_1440"]
    val mp41080: String? get() = entries["mp4_1080"]
    val mp4720: String? get() = entries["mp4_720"]
    val mp4480: String? get() = entries["mp4_480"]
    val mp4360: String? get() = entries["mp4_360"]
    val mp4240: String? get() = entries["mp4_240"]
    val mp4144: String? get() = entries["mp4_144"]
    val hls: String? get() = entries["hls"]
}

object VkVideoDtoSerializer : KSerializer<VkVideoDto> {
    override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

    override fun deserialize(decoder: Decoder): VkVideoDto {
        val jsonDecoder = decoder as JsonDecoder
        val obj = jsonDecoder.decodeJsonElement().jsonObject
        val files = obj["files"]?.let { elem ->
            if (elem is JsonObject) jsonDecoder.json.decodeFromJsonElement(VkVideoFilesDto.serializer(), elem) else null
        }
        val subtitles = obj["subtitles"]?.let { elem ->
            runCatching {
                elem.jsonArray.map { jsonDecoder.json.decodeFromJsonElement(VkSubtitleDto.serializer(), it) }
            }.getOrNull()
        }
        return VkVideoDto(
            id = (obj["id"] as? JsonPrimitive)?.longOrNull ?: 0L,
            ownerId = (obj["owner_id"] as? JsonPrimitive)?.longOrNull ?: 0L,
            title = (obj["title"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            metadata = VkVideoMetadataDto(
                description = (obj["description"] as? JsonPrimitive)?.contentOrNull,
                duration = (obj["duration"] as? JsonPrimitive)?.longOrNull ?: 0L,
                ownerName = (obj["owner_name"] as? JsonPrimitive)?.contentOrNull
            ),
            files = files,
            subtitles = subtitles
        )
    }

    override fun serialize(encoder: Encoder, value: VkVideoDto) {
        val jsonEncoder = encoder as kotlinx.serialization.json.JsonEncoder
        val map = buildMap<String, kotlinx.serialization.json.JsonElement> {
            put("id", JsonPrimitive(value.id))
            put("owner_id", JsonPrimitive(value.ownerId))
            put("title", JsonPrimitive(value.title))
            value.metadata.description?.let { put("description", JsonPrimitive(it)) }
            put("duration", JsonPrimitive(value.metadata.duration))
            value.files?.let { put("files", jsonEncoder.json.encodeToJsonElement(VkVideoFilesDto.serializer(), it)) }
            value.subtitles?.let {
                val arr = it.map { sub -> jsonEncoder.json.encodeToJsonElement(VkSubtitleDto.serializer(), sub) }
                put("subtitles", kotlinx.serialization.json.JsonArray(arr))
            }
            value.metadata.ownerName?.let { put("owner_name", JsonPrimitive(it)) }
        }
        jsonEncoder.encodeJsonElement(JsonObject(map))
    }
}

object VkVideoFilesDtoSerializer : KSerializer<VkVideoFilesDto> {
    override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

    override fun deserialize(decoder: Decoder): VkVideoFilesDto {
        val obj = (decoder as JsonDecoder).decodeJsonElement().jsonObject
        val entries = obj.mapNotNull { (key, value) ->
            val str = (value as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
            if (str != null) key to str else null
        }.toMap()
        return VkVideoFilesDto(entries)
    }

    override fun serialize(encoder: Encoder, value: VkVideoFilesDto) {
        val jsonObject = JsonObject(value.entries.mapValues { (_, v) -> JsonPrimitive(v) })
        encoder.encodeSerializableValue(JsonObject.serializer(), jsonObject)
    }
}

@Serializable
data class VkSubtitleDto(
    val lang: String? = null,
    val title: String? = null,
    @SerialName("is_auto") val isAuto: Boolean = false,
    val url: String? = null,
    @SerialName("manifest_name") val manifestName: String? = null
)

@Serializable
data class VkImageDto(
    val url: String? = null,
    val width: Int? = null,
    val height: Int? = null
)
