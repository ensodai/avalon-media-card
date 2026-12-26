package org.ensodai.avalonmediacard.plugins.lampac.data.network.dto

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

private val SEASON_REGEX = Regex("""(\d+)\s*сезон""", RegexOption.IGNORE_CASE)

/**
 * Balancer discovery item returned by `/lite/events`.
 */
@Serializable
data class LampacBalancerDto(
    val name: String,
    val url: String,
    val balanser: String,
    val show: Boolean = true
)

/**
 * Voiceover / translation item returned by Lampac balancers.
 */
@Serializable
data class LampacVoiceDto(
    val id: String? = null,
    val name: String? = null,
    val active: Boolean = false
)

/**
 * Subtitle track descriptor.
 */
@Serializable
data class LampacSubtitleDto(
    val label: String,
    val url: String
)

/**
 * Positioning identifiers for a Lampac season or episode entry.
 */
@Serializable
data class LampacItemIdsDto(
    val id: String? = null,
    val s: Int? = null,
    val season: Int? = null,
    val e: Int? = null,
    val episode: Int? = null
)

/**
 * Display labels for a Lampac entry.
 */
@Serializable
data class LampacItemLabelsDto(
    val name: String? = null,
    val title: String? = null,
    val translate: String? = null,
    val maxquality: String? = null,
    val details: String? = null
)

/**
 * Stream playback fields for a Lampac entry.
 */
@Serializable
data class LampacItemStreamDto(
    val url: String? = null,
    val stream: String? = null,
    val method: String? = null,
    val quality: Map<String, String>? = null,
    val subtitles: List<LampacSubtitleDto>? = null,
    val voice: List<LampacVoiceDto>? = null
)

/**
 * Extra metadata fields for a Lampac entry.
 */
@Serializable
data class LampacItemExtraDto(
    val headers: Map<String, String>? = null,
    val year: Int? = null,
    val img: String? = null,
    val similar: Boolean = false
)

/**
 * Nested season, episode, or similar item within [LampacResponseDto.data].
 */
@Serializable(with = LampacItemDtoSerializer::class)
data class LampacItemDto(
    val ids: LampacItemIdsDto = LampacItemIdsDto(),
    val labels: LampacItemLabelsDto = LampacItemLabelsDto(),
    val playback: LampacItemStreamDto = LampacItemStreamDto(),
    val extra: LampacItemExtraDto = LampacItemExtraDto()
) {
    val id: String? get() = ids.id
    val name: String? get() = labels.name
    val title: String? get() = labels.title
    val translate: String? get() = labels.translate
    val maxquality: String? get() = labels.maxquality
    val details: String? get() = labels.details
    val url: String? get() = playback.url
    val stream: String? get() = playback.stream
    val method: String? get() = playback.method
    val quality: Map<String, String>? get() = playback.quality
    val subtitles: List<LampacSubtitleDto>? get() = playback.subtitles
    val voice: List<LampacVoiceDto>? get() = playback.voice
    val headers: Map<String, String>? get() = extra.headers
    val year: Int? get() = extra.year

    val seasonNumber: Int?
        get() = ids.s?.takeIf { it > 0 }
            ?: ids.season?.takeIf { it > 0 }
            ?: ids.id?.toIntOrNull()?.takeIf { it > 0 }
            ?: SEASON_REGEX.find(labels.name.orEmpty())?.groupValues?.get(1)?.toIntOrNull()
            ?: SEASON_REGEX.find(labels.title.orEmpty())?.groupValues?.get(1)?.toIntOrNull()
            ?: if (ids.id == "-1" || ids.s == -1 || ids.season == -1) 1 else null

    val episodeNumber: Int?
        get() = ids.e ?: ids.episode
}

/**
 * Flat JSON serializer keeping Lampac's item schema intact.
 */
object LampacItemDtoSerializer : KSerializer<LampacItemDto> {
    private val delegate = JsonObject.serializer()
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun deserialize(decoder: Decoder): LampacItemDto {
        val jsonDecoder = decoder as JsonDecoder
        val obj = jsonDecoder.decodeJsonElement() as JsonObject
        val json = jsonDecoder.json
        val ids = LampacItemIdsDto(
            id = obj["id"]?.jsonPrimitive?.contentOrNull,
            s = obj["s"]?.jsonPrimitive?.intOrNull,
            season = obj["season"]?.jsonPrimitive?.intOrNull,
            e = obj["e"]?.jsonPrimitive?.intOrNull,
            episode = obj["episode"]?.jsonPrimitive?.intOrNull
        )
        val labels = LampacItemLabelsDto(
            name = obj["name"]?.jsonPrimitive?.contentOrNull,
            title = obj["title"]?.jsonPrimitive?.contentOrNull,
            translate = obj["translate"]?.jsonPrimitive?.contentOrNull,
            maxquality = obj["maxquality"]?.jsonPrimitive?.contentOrNull,
            details = obj["details"]?.jsonPrimitive?.contentOrNull
        )
        val playback = LampacItemStreamDto(
            url = obj["url"]?.jsonPrimitive?.contentOrNull,
            stream = obj["stream"]?.jsonPrimitive?.contentOrNull,
            method = obj["method"]?.jsonPrimitive?.contentOrNull,
            quality = obj["quality"]?.let { json.decodeFromJsonElement<Map<String, String>>(it) },
            subtitles = obj["subtitles"]?.let { json.decodeFromJsonElement<List<LampacSubtitleDto>>(it) },
            voice = obj["voice"]?.let { json.decodeFromJsonElement<List<LampacVoiceDto>>(it) }
        )
        val extra = LampacItemExtraDto(
            headers = obj["headers"]?.let { json.decodeFromJsonElement<Map<String, String>>(it) },
            year = obj["year"]?.jsonPrimitive?.intOrNull,
            img = obj["img"]?.jsonPrimitive?.contentOrNull,
            similar = obj["similar"]?.jsonPrimitive?.booleanOrNull ?: false
        )
        return LampacItemDto(ids, labels, playback, extra)
    }

    override fun serialize(encoder: Encoder, value: LampacItemDto) {
        val jsonEncoder = encoder as JsonEncoder
        val json = jsonEncoder.json
        val obj = buildJsonObject {
            appendItemIds(value.ids)
            appendItemLabels(value.labels)
            appendItemPlayback(value.playback, json)
            appendItemExtra(value.extra, json)
        }
        jsonEncoder.encodeJsonElement(obj)
    }

    private fun JsonObjectBuilder.appendItemIds(ids: LampacItemIdsDto) {
        ids.id?.let { put("id", it) }
        ids.s?.let { put("s", it) }
        ids.season?.let { put("season", it) }
        ids.e?.let { put("e", it) }
        ids.episode?.let { put("episode", it) }
    }

    private fun JsonObjectBuilder.appendItemLabels(labels: LampacItemLabelsDto) {
        labels.name?.let { put("name", it) }
        labels.title?.let { put("title", it) }
        labels.translate?.let { put("translate", it) }
        labels.maxquality?.let { put("maxquality", it) }
        labels.details?.let { put("details", it) }
    }

    private fun JsonObjectBuilder.appendItemPlayback(playback: LampacItemStreamDto, json: Json) {
        playback.url?.let { put("url", it) }
        playback.stream?.let { put("stream", it) }
        playback.method?.let { put("method", it) }
        playback.quality?.let { put("quality", json.encodeToJsonElement(it)) }
        playback.subtitles?.let { put("subtitles", json.encodeToJsonElement(it)) }
        playback.voice?.let { put("voice", json.encodeToJsonElement(it)) }
    }

    private fun JsonObjectBuilder.appendItemExtra(extra: LampacItemExtraDto, json: Json) {
        extra.headers?.let { put("headers", json.encodeToJsonElement(it)) }
        extra.year?.let { put("year", it) }
        extra.img?.let { put("img", it) }
        put("similar", extra.similar)
    }
}

/**
 * Response-level header labels returned by Lampac.
 */
@Serializable
data class LampacResponseMetaDto(
    val type: String? = null,
    val method: String? = null,
    val title: String? = null,
    val translate: String? = null,
    val maxquality: String? = null,
    @SerialName("hls_manifest_timeout")
    val hlsManifestTimeout: Long? = null
)

/**
 * Response-level playback payload returned by Lampac.
 */
@Serializable
data class LampacResponseMediaDto(
    val quality: Map<String, String>? = null,
    val subtitles: List<LampacSubtitleDto>? = null,
    val headers: Map<String, String>? = null,
    val voice: List<LampacVoiceDto>? = null,
    val url: String? = null,
    val stream: String? = null
)

/**
 * Universal Lampac response structure when requested with `?rjson=true`.
 */
@Serializable(with = LampacResponseDtoSerializer::class)
data class LampacResponseDto(
    val meta: LampacResponseMetaDto = LampacResponseMetaDto(),
    val media: LampacResponseMediaDto = LampacResponseMediaDto(),
    val data: List<LampacItemDto>? = null
) {
    val type: String? get() = meta.type
    val method: String? get() = meta.method
    val title: String? get() = meta.title
    val translate: String? get() = meta.translate
    val maxquality: String? get() = meta.maxquality
    val quality: Map<String, String>? get() = media.quality
    val subtitles: List<LampacSubtitleDto>? get() = media.subtitles
    val headers: Map<String, String>? get() = media.headers
    val voice: List<LampacVoiceDto>? get() = media.voice
    val url: String? get() = media.url
    val stream: String? get() = media.stream
}

/**
 * Flat JSON serializer keeping Lampac's response schema intact.
 */
object LampacResponseDtoSerializer : KSerializer<LampacResponseDto> {
    private val delegate = JsonObject.serializer()
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun deserialize(decoder: Decoder): LampacResponseDto {
        val jsonDecoder = decoder as JsonDecoder
        val obj = jsonDecoder.decodeJsonElement() as JsonObject
        val json = jsonDecoder.json
        val meta = LampacResponseMetaDto(
            type = obj["type"]?.jsonPrimitive?.contentOrNull,
            method = obj["method"]?.jsonPrimitive?.contentOrNull,
            title = obj["title"]?.jsonPrimitive?.contentOrNull,
            translate = obj["translate"]?.jsonPrimitive?.contentOrNull,
            maxquality = obj["maxquality"]?.jsonPrimitive?.contentOrNull,
            hlsManifestTimeout = obj["hls_manifest_timeout"]?.jsonPrimitive?.longOrNull
        )
        val media = LampacResponseMediaDto(
            quality = obj["quality"]?.let { json.decodeFromJsonElement<Map<String, String>>(it) },
            subtitles = obj["subtitles"]?.let { json.decodeFromJsonElement<List<LampacSubtitleDto>>(it) },
            headers = obj["headers"]?.let { json.decodeFromJsonElement<Map<String, String>>(it) },
            voice = obj["voice"]?.let { json.decodeFromJsonElement<List<LampacVoiceDto>>(it) },
            url = obj["url"]?.jsonPrimitive?.contentOrNull,
            stream = obj["stream"]?.jsonPrimitive?.contentOrNull
        )
        val data = obj["data"]?.let { json.decodeFromJsonElement<List<LampacItemDto>>(it) }
        return LampacResponseDto(meta, media, data)
    }

    override fun serialize(encoder: Encoder, value: LampacResponseDto) {
        val jsonEncoder = encoder as JsonEncoder
        val json = jsonEncoder.json
        val obj = buildJsonObject {
            appendResponseMeta(value.meta)
            appendResponseMedia(value.media, json)
            value.data?.let { put("data", json.encodeToJsonElement(it)) }
        }
        jsonEncoder.encodeJsonElement(obj)
    }

    private fun JsonObjectBuilder.appendResponseMeta(meta: LampacResponseMetaDto) {
        meta.type?.let { put("type", it) }
        meta.method?.let { put("method", it) }
        meta.title?.let { put("title", it) }
        meta.translate?.let { put("translate", it) }
        meta.maxquality?.let { put("maxquality", it) }
        meta.hlsManifestTimeout?.let { put("hls_manifest_timeout", it) }
    }

    private fun JsonObjectBuilder.appendResponseMedia(media: LampacResponseMediaDto, json: Json) {
        media.quality?.let { put("quality", json.encodeToJsonElement(it)) }
        media.subtitles?.let { put("subtitles", json.encodeToJsonElement(it)) }
        media.headers?.let { put("headers", json.encodeToJsonElement(it)) }
        media.voice?.let { put("voice", json.encodeToJsonElement(it)) }
        media.url?.let { put("url", it) }
        media.stream?.let { put("stream", it) }
    }
}

/**
 * Torrent size and swarm metrics from JacRed.
 */
@Serializable
data class JacRedTorrentStatsDto(
    val size: Long = 0L,
    val sizeName: String? = null,
    val seeders: Int = 0,
    val peers: Int = 0
)

/**
 * Torrent download and page links from JacRed.
 */
@Serializable
data class JacRedTorrentLinksDto(
    val magnet: String? = null,
    val url: String? = null,
    val details: String? = null
)

/**
 * Torrent item returned by JacRed aggregator (`/api/v2/torrents`).
 */
@Serializable(with = JacRedTorrentDtoSerializer::class)
data class JacRedTorrentDto(
    val tracker: String,
    val title: String,
    val stats: JacRedTorrentStatsDto = JacRedTorrentStatsDto(),
    val links: JacRedTorrentLinksDto = JacRedTorrentLinksDto()
)

/**
 * Flat JSON serializer keeping JacRed's torrent schema intact.
 */
object JacRedTorrentDtoSerializer : KSerializer<JacRedTorrentDto> {
    private val delegate = JsonObject.serializer()
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun deserialize(decoder: Decoder): JacRedTorrentDto {
        val jsonDecoder = decoder as JsonDecoder
        val obj = jsonDecoder.decodeJsonElement() as JsonObject
        val stats = JacRedTorrentStatsDto(
            size = obj["size"]?.jsonPrimitive?.longOrNull ?: 0L,
            sizeName = obj["sizeName"]?.jsonPrimitive?.contentOrNull,
            seeders = obj["seeders"]?.jsonPrimitive?.intOrNull ?: 0,
            peers = obj["peers"]?.jsonPrimitive?.intOrNull ?: 0
        )
        val links = JacRedTorrentLinksDto(
            magnet = obj["magnet"]?.jsonPrimitive?.contentOrNull,
            url = obj["url"]?.jsonPrimitive?.contentOrNull,
            details = obj["details"]?.jsonPrimitive?.contentOrNull
        )
        return JacRedTorrentDto(
            tracker = obj["tracker"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            stats = stats,
            links = links
        )
    }

    override fun serialize(encoder: Encoder, value: JacRedTorrentDto) {
        val jsonEncoder = encoder as JsonEncoder
        val obj = buildJsonObject {
            put("tracker", value.tracker)
            put("title", value.title)
            put("size", value.stats.size)
            value.stats.sizeName?.let { put("sizeName", it) }
            put("seeders", value.stats.seeders)
            put("peers", value.stats.peers)
            value.links.magnet?.let { put("magnet", it) }
            value.links.url?.let { put("url", it) }
            value.links.details?.let { put("details", it) }
        }
        jsonEncoder.encodeJsonElement(obj)
    }
}
