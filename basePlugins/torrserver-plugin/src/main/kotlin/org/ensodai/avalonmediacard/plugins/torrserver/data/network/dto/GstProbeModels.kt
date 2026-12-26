package org.ensodai.avalonmediacard.plugins.torrserver.data.network.dto

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

@Serializable
data class TorrServerGstProbeInfo(
    @SerialName("Container") val container: String? = null,
    @SerialName("DurationNS") val durationNS: Long? = null,
    @SerialName("FileSize") val fileSize: Long? = null,
    @SerialName("Tracks") val tracks: List<TorrServerGstTrack>? = null
)

@Serializable
data class TorrServerGstTrackMeta(
    val type: String? = null,
    val codec: String? = null,
    val language: String? = null,
    val title: String? = null
)

@Serializable
data class TorrServerGstTrackMedia(
    val channels: Int? = null,
    val width: Int? = null,
    val height: Int? = null
)

@Serializable(with = TorrServerGstTrackSerializer::class)
data class TorrServerGstTrack(
    @SerialName("Index") val index: Int,
    val meta: TorrServerGstTrackMeta = TorrServerGstTrackMeta(),
    val media: TorrServerGstTrackMedia = TorrServerGstTrackMedia()
) {
    val type: String? get() = meta.type
    val codec: String? get() = meta.codec
    val language: String? get() = meta.language
    val title: String? get() = meta.title
    val channels: Int? get() = media.channels
    val width: Int? get() = media.width
    val height: Int? get() = media.height
}

object TorrServerGstTrackSerializer : KSerializer<TorrServerGstTrack> {
    private val delegate = JsonObject.serializer()
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun deserialize(decoder: Decoder): TorrServerGstTrack {
        val obj = (decoder as JsonDecoder).decodeJsonElement() as JsonObject
        val meta = TorrServerGstTrackMeta(
            type = obj["Type"]?.jsonPrimitive?.contentOrNull,
            codec = obj["Codec"]?.jsonPrimitive?.contentOrNull,
            language = obj["Language"]?.jsonPrimitive?.contentOrNull,
            title = obj["Title"]?.jsonPrimitive?.contentOrNull
        )
        val media = TorrServerGstTrackMedia(
            channels = obj["Channels"]?.jsonPrimitive?.intOrNull,
            width = obj["Width"]?.jsonPrimitive?.intOrNull,
            height = obj["Height"]?.jsonPrimitive?.intOrNull
        )
        return TorrServerGstTrack(
            index = obj["Index"]?.jsonPrimitive?.intOrNull ?: 0,
            meta = meta,
            media = media
        )
    }

    override fun serialize(encoder: Encoder, value: TorrServerGstTrack) {
        val obj = buildJsonObject {
            put("Index", value.index)
            value.meta.type?.let { put("Type", it) }
            value.meta.codec?.let { put("Codec", it) }
            value.meta.language?.let { put("Language", it) }
            value.meta.title?.let { put("Title", it) }
            value.media.channels?.let { put("Channels", it) }
            value.media.width?.let { put("Width", it) }
            value.media.height?.let { put("Height", it) }
        }
        (encoder as JsonEncoder).encodeJsonElement(obj)
    }
}
