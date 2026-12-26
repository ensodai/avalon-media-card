package org.ensodai.avalonmediacard.plugins.anilibria.data.network.dto

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

/**
 * Data Transfer Object representing a release item in the AniLibria search results list.
 */
@Serializable
data class AniLibriaSearchReleaseDto(
    val id: Long,
    val year: Int? = null,
    val name: AniLibriaNameDto? = null,
    val alias: String? = null,
    @SerialName("episodes_total") val episodesTotal: Int? = null,
    val poster: AniLibriaPosterDto? = null
)

/**
 * Multi-language title information from AniLibria.
 */
@Serializable
data class AniLibriaNameDto(
    val main: String? = null,
    val english: String? = null,
    val alternative: String? = null
)

/**
 * Poster image variants provided by AniLibria CDN.
 */
@Serializable
data class AniLibriaPosterDto(
    val src: String? = null,
    val preview: String? = null,
    val thumbnail: String? = null
)

/**
 * Data Transfer Object representing full details and episode list of a specific release.
 */
@Serializable
data class AniLibriaReleaseDetailsDto(
    val id: Long,
    val year: Int? = null,
    val name: AniLibriaNameDto? = null,
    val alias: String? = null,
    val episodes: List<AniLibriaEpisodeDto> = emptyList()
)

data class AniLibriaEpisodeStreamsDto(
    val hls1080: String? = null,
    val hls720: String? = null,
    val hls480: String? = null
)

/**
 * Data Transfer Object representing an individual episode with its multi-quality HLS stream URLs.
 */
@Serializable(with = AniLibriaEpisodeDtoSerializer::class)
data class AniLibriaEpisodeDto(
    val id: String? = null,
    val name: String? = null,
    val ordinal: Int,
    val duration: Double? = null,
    val streams: AniLibriaEpisodeStreamsDto
)

object AniLibriaEpisodeDtoSerializer : KSerializer<AniLibriaEpisodeDto> {
    override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

    override fun deserialize(decoder: Decoder): AniLibriaEpisodeDto {
        val obj = (decoder as JsonDecoder).decodeJsonElement().jsonObject
        return AniLibriaEpisodeDto(
            id = (obj["id"] as? JsonPrimitive)?.contentOrNull,
            name = (obj["name"] as? JsonPrimitive)?.contentOrNull,
            ordinal = (obj["ordinal"] as? JsonPrimitive)?.intOrNull ?: 0,
            duration = (obj["duration"] as? JsonPrimitive)?.doubleOrNull,
            streams = AniLibriaEpisodeStreamsDto(
                hls1080 = (obj["hls_1080"] as? JsonPrimitive)?.contentOrNull,
                hls720 = (obj["hls_720"] as? JsonPrimitive)?.contentOrNull,
                hls480 = (obj["hls_480"] as? JsonPrimitive)?.contentOrNull
            )
        )
    }

    override fun serialize(encoder: Encoder, value: AniLibriaEpisodeDto) {
        val map = buildMap<String, JsonElement> {
            value.id?.let { put("id", JsonPrimitive(it)) }
            value.name?.let { put("name", JsonPrimitive(it)) }
            put("ordinal", JsonPrimitive(value.ordinal))
            value.duration?.let { put("duration", JsonPrimitive(it)) }
            value.streams.hls1080?.let { put("hls_1080", JsonPrimitive(it)) }
            value.streams.hls720?.let { put("hls_720", JsonPrimitive(it)) }
            value.streams.hls480?.let { put("hls_480", JsonPrimitive(it)) }
        }
        (encoder as JsonEncoder).encodeJsonElement(JsonObject(map))
    }
}
