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
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

@Serializable
data class JackettResultLinks(
    val link: String? = null,
    val magnetUri: String? = null
)

@Serializable
data class JackettResultStats(
    val size: Long = 0,
    val seeders: Int = 0,
    val peers: Int = 0
)

@Serializable(with = JackettResultSerializer::class)
data class JackettResult(
    val title: String,
    val links: JackettResultLinks = JackettResultLinks(),
    val stats: JackettResultStats = JackettResultStats(),
    val tracker: String? = null
) {
    val link: String? get() = links.link
    val magnetUri: String? get() = links.magnetUri
    val size: Long get() = stats.size
    val seeders: Int get() = stats.seeders
    val peers: Int get() = stats.peers
}

object JackettResultSerializer : KSerializer<JackettResult> {
    private val delegate = JsonObject.serializer()
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun deserialize(decoder: Decoder): JackettResult {
        val obj = (decoder as JsonDecoder).decodeJsonElement() as JsonObject
        return JackettResult(
            title = obj["Title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            links = JackettResultLinks(
                link = obj["Link"]?.jsonPrimitive?.contentOrNull,
                magnetUri = obj["MagnetUri"]?.jsonPrimitive?.contentOrNull
            ),
            stats = JackettResultStats(
                size = obj["Size"]?.jsonPrimitive?.longOrNull ?: 0L,
                seeders = obj["Seeders"]?.jsonPrimitive?.intOrNull ?: 0,
                peers = obj["Peers"]?.jsonPrimitive?.intOrNull ?: 0
            ),
            tracker = obj["Tracker"]?.jsonPrimitive?.contentOrNull
        )
    }

    override fun serialize(encoder: Encoder, value: JackettResult) {
        val obj = buildJsonObject {
            put("Title", value.title)
            value.links.link?.let { put("Link", it) }
            value.links.magnetUri?.let { put("MagnetUri", it) }
            put("Size", value.stats.size)
            put("Seeders", value.stats.seeders)
            put("Peers", value.stats.peers)
            value.tracker?.let { put("Tracker", it) }
        }
        (encoder as JsonEncoder).encodeJsonElement(obj)
    }
}

@Serializable
data class JackettResponse(
    @SerialName("Results")
    val results: List<JackettResult> = emptyList()
)

@Serializable
data class ProwlarrResultLinks(
    val downloadUrl: String? = null,
    val infoUrl: String? = null,
    val guid: String? = null
)

@Serializable
data class ProwlarrResultStats(
    val size: Long = 0,
    val seeders: Int = 0,
    val leechers: Int = 0
)

@Serializable(with = ProwlarrResultSerializer::class)
data class ProwlarrResult(
    val title: String,
    val links: ProwlarrResultLinks = ProwlarrResultLinks(),
    val stats: ProwlarrResultStats = ProwlarrResultStats(),
    val indexer: String? = null
) {
    val downloadUrl: String? get() = links.downloadUrl
    val infoUrl: String? get() = links.infoUrl
    val size: Long get() = stats.size
    val seeders: Int get() = stats.seeders
    val leechers: Int get() = stats.leechers

    fun toJackettResult(): JackettResult = JackettResult(
        title = title,
        links = JackettResultLinks(
            link = downloadUrl,
            magnetUri = if (infoUrl?.startsWith("magnet:") == true) infoUrl else null
        ),
        stats = JackettResultStats(
            size = size,
            seeders = seeders,
            peers = seeders + leechers
        ),
        tracker = indexer
    )
}

object ProwlarrResultSerializer : KSerializer<ProwlarrResult> {
    private val delegate = JsonObject.serializer()
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun deserialize(decoder: Decoder): ProwlarrResult {
        val obj = (decoder as JsonDecoder).decodeJsonElement() as JsonObject
        return ProwlarrResult(
            title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            links = ProwlarrResultLinks(
                downloadUrl = obj["downloadUrl"]?.jsonPrimitive?.contentOrNull,
                infoUrl = obj["infoUrl"]?.jsonPrimitive?.contentOrNull,
                guid = obj["guid"]?.jsonPrimitive?.contentOrNull
            ),
            stats = ProwlarrResultStats(
                size = obj["size"]?.jsonPrimitive?.longOrNull ?: 0L,
                seeders = obj["seeders"]?.jsonPrimitive?.intOrNull ?: 0,
                leechers = obj["leechers"]?.jsonPrimitive?.intOrNull ?: 0
            ),
            indexer = obj["indexer"]?.jsonPrimitive?.contentOrNull
        )
    }

    override fun serialize(encoder: Encoder, value: ProwlarrResult) {
        val obj = buildJsonObject {
            put("title", value.title)
            value.links.downloadUrl?.let { put("downloadUrl", it) }
            value.links.infoUrl?.let { put("infoUrl", it) }
            value.links.guid?.let { put("guid", it) }
            put("size", value.stats.size)
            put("seeders", value.stats.seeders)
            put("leechers", value.stats.leechers)
            value.indexer?.let { put("indexer", it) }
        }
        (encoder as JsonEncoder).encodeJsonElement(obj)
    }
}
