package org.ensodai.avalonmediacard.plugins.lampac.data.repository

import kotlin.math.abs
import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack
import org.ensodai.avalonmediacard.contract.plugins.VideoQuality
import org.ensodai.avalonmediacard.plugins.lampac.data.network.LampacApiClient
import org.ensodai.avalonmediacard.plugins.lampac.data.network.dto.LampacItemDto
import org.ensodai.avalonmediacard.plugins.lampac.data.network.dto.LampacResponseDto
import org.ensodai.avalonmediacard.plugins.lampac.data.network.dto.LampacSubtitleDto
import org.ensodai.avalonmediacard.plugins.lampac.data.network.dto.LampacVoiceDto
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacEpisode
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacEpisodeMedia
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacEpisodePosition
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacEpisodeText
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacId
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacOptionalText
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacStreamInfo
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacStreamMedia
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacText
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacUrl
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacVoice

private data class BaseStreamTracks(
    val qualities: List<VideoQuality>,
    val audioTracks: List<AudioTrack>,
    val subtitles: List<SubtitleTrack>,
    val headers: Map<String, String>
)

private data class StreamAssemblyInput(
    val streamUrl: String,
    val title: String,
    val translateName: String?,
    val tracks: BaseStreamTracks
)

internal fun pickBestSimilarUrl(responses: List<LampacResponseDto>, year: Int?): String? {
    val candidates = responses
        .firstOrNull { it.type == "similar" && !it.data.isNullOrEmpty() }
        ?.data
        .orEmpty()
    val best = if (year != null) {
        candidates.find { it.year == year }
            ?: candidates.find {
                val candidateYear = it.year
                candidateYear != null && abs(candidateYear - year) <= 1
            }
    } else {
        candidates.firstOrNull()
    }
    return best?.url?.takeIf { it.isNotBlank() }
}

internal suspend fun LampacItemDto.toStreamInfo(
    parent: LampacResponseDto,
    balancer: String,
    defaultTitle: String,
    apiClient: LampacApiClient
): LampacStreamInfo? {
    val baseQualities = quality.toVideoQualities()
    val streamUrl = stream ?: baseQualities.firstOrNull()?.url ?: url ?: return null
    val translateName = translate ?: parent.translate
    val mergedHeaders = headers ?: parent.headers.orEmpty()
    return assembleResolvedStream(
        input = StreamAssemblyInput(
            streamUrl = streamUrl,
            title = listOfNotNull(title, name, parent.title, defaultTitle).first(),
            translateName = translateName,
            tracks = BaseStreamTracks(
                qualities = baseQualities,
                audioTracks = (voice ?: parent.voice).toAudioTracks(balancer, translateName),
                subtitles = (subtitles ?: parent.subtitles).toSubtitleTracks(),
                headers = mergedHeaders
            )
        ),
        apiClient = apiClient
    )
}

internal suspend fun mapLampacEpisodeItem(
    item: LampacItemDto,
    requestedSeason: Int,
    fallbackTranslation: String?,
    voices: List<LampacVoice>,
    apiClient: LampacApiClient
): LampacEpisode? {
    val epNum = item.episodeNumber ?: return null
    val baseQualities = item.quality.toVideoQualities()
    val streamUrl = resolveEpisodeStreamUrl(item, baseQualities)
    val resolvedName = item.name ?: item.title ?: "$epNum серия"
    val translation = (fallbackTranslation ?: item.details).toOptionalLampacText()
    return LampacEpisode(
        position = LampacEpisodePosition(
            seasonNumber = item.seasonNumber ?: requestedSeason,
            episodeNumber = epNum
        ),
        text = LampacEpisodeText(
            name = LampacText(resolvedName),
            title = LampacText(item.title ?: resolvedName),
            url = LampacUrl(streamUrl),
            translation = translation
        ),
        media = LampacEpisodeMedia(
            qualities = resolveEpisodeQualities(baseQualities, streamUrl, apiClient),
            subtitles = item.subtitles.toSubtitleTracks(),
            voices = voices
        )
    )
}

private fun resolveEpisodeStreamUrl(
    item: LampacItemDto,
    baseQualities: List<VideoQuality>
): String = (item.stream ?: baseQualities.firstOrNull()?.url ?: item.url).orEmpty()

private suspend fun resolveEpisodeQualities(
    baseQualities: List<VideoQuality>,
    streamUrl: String,
    apiClient: LampacApiClient
): List<VideoQuality> = if (baseQualities.isEmpty() && streamUrl.contains(".m3u8")) {
    apiClient.resolveHls(streamUrl).qualityVariants.ifEmpty { baseQualities }
} else {
    baseQualities
}

internal suspend fun LampacResponseDto.toStreamInfo(
    balancer: String,
    defaultTitle: String,
    apiClient: LampacApiClient
): LampacStreamInfo? {
    val baseQualities = quality.toVideoQualities()
    val streamUrl = stream ?: baseQualities.firstOrNull()?.url ?: url ?: return null

    return assembleResolvedStream(
        input = StreamAssemblyInput(
            streamUrl = streamUrl,
            title = title ?: defaultTitle,
            translateName = translate,
            tracks = BaseStreamTracks(
                qualities = baseQualities,
                audioTracks = voice.toAudioTracks(balancer, translate),
                subtitles = subtitles.toSubtitleTracks(),
                headers = headers.orEmpty()
            )
        ),
        apiClient = apiClient
    )
}

internal fun List<LampacVoiceDto>?.toDomainVoices(): List<LampacVoice> =
    this?.mapNotNull { voice ->
        val id = voice.id ?: return@mapNotNull null
        LampacVoice(
            id = LampacId(id),
            name = LampacText(voice.name ?: id),
            isActive = voice.active
        )
    }.orEmpty()

internal fun Map<String, String>?.toVideoQualities(): List<VideoQuality> =
    this?.map { (label, url) -> VideoQuality(label = label, url = url) }.orEmpty()

internal fun List<LampacSubtitleDto>?.toSubtitleTracks(): List<SubtitleTrack> =
    this?.map { sub ->
        SubtitleTrack(
            id = sub.label,
            name = sub.label,
            language = sub.label,
            isExternal = true,
            url = sub.url
        )
    }.orEmpty()

private fun List<LampacVoiceDto>?.toAudioTracks(balancer: String, translateName: String?): List<AudioTrack> {
    val mapped = this?.mapNotNull { voice ->
        val id = voice.id ?: return@mapNotNull null
        AudioTrack(id = "${balancer}_$id", name = voice.name ?: id, isDefault = voice.active)
    }
    return when {
        mapped != null -> mapped
        !translateName.isNullOrBlank() -> listOf(
            AudioTrack(id = "${balancer}_def", name = translateName, isDefault = true)
        )
        else -> emptyList()
    }
}

private suspend fun assembleResolvedStream(
    input: StreamAssemblyInput,
    apiClient: LampacApiClient
): LampacStreamInfo {
    var qualities = input.tracks.qualities
    var audioTracks = input.tracks.audioTracks
    var subtitles = input.tracks.subtitles

    if (input.streamUrl.contains(".m3u8")) {
        val resolved = apiClient.resolveHls(input.streamUrl)
        if (qualities.isEmpty() && resolved.qualityVariants.isNotEmpty()) qualities = resolved.qualityVariants
        if (audioTracks.isEmpty() && resolved.audioTracks.isNotEmpty()) audioTracks = resolved.audioTracks
        if (subtitles.isEmpty() && resolved.subtitleTracks.isNotEmpty()) subtitles = resolved.subtitleTracks
    }

    val headerMap = input.tracks.headers.entries.associate { (k, v) -> LampacText(k) to LampacText(v) }
    return LampacStreamInfo(
        title = LampacText(input.title),
        translation = input.translateName.toOptionalLampacText(),
        streamUrl = LampacUrl(input.streamUrl),
        media = LampacStreamMedia(
            qualities = qualities,
            audioTracks = audioTracks,
            subtitles = subtitles,
            headers = headerMap
        )
    )
}

internal fun String?.toOptionalLampacText(): LampacOptionalText =
    if (!this.isNullOrBlank()) LampacOptionalText.Present(LampacText(this)) else LampacOptionalText.Absent
