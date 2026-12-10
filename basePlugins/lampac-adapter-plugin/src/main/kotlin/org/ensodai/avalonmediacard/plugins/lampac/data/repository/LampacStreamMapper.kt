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
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacStreamInfo
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacVoice

internal fun pickBestSimilarUrl(responses: List<LampacResponseDto>, year: Int?): String? {
    val candidates = responses
        .firstOrNull { it.type == "similar" && !it.data.isNullOrEmpty() }
        ?.data
        .orEmpty()
    val best = if (year != null) {
        candidates.find { it.year == year }
            ?: candidates.find { it.year != null && abs(it.year - year) <= 1 }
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
    return assembleResolvedStream(
        streamUrl = streamUrl,
        title = listOfNotNull(title, name, parent.title, defaultTitle).first(),
        translateName = translateName,
        baseQualities = baseQualities,
        baseAudio = (voice ?: parent.voice).toAudioTracks(balancer, translateName),
        baseSubtitles = (subtitles ?: parent.subtitles).toSubtitleTracks(),
        headers = headers ?: parent.headers ?: emptyMap(),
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
    return LampacEpisode(
        seasonNumber = item.seasonNumber ?: requestedSeason,
        episodeNumber = epNum,
        name = resolvedName,
        title = item.title ?: resolvedName,
        url = streamUrl,
        translation = fallbackTranslation ?: item.details,
        qualities = resolveEpisodeQualities(baseQualities, streamUrl, apiClient),
        subtitles = item.subtitles.toSubtitleTracks(),
        voices = voices
    )
}

private fun resolveEpisodeStreamUrl(
    item: LampacItemDto,
    baseQualities: List<VideoQuality>
): String = item.stream ?: baseQualities.firstOrNull()?.url ?: item.url ?: ""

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
        streamUrl = streamUrl,
        title = title ?: defaultTitle,
        translateName = translate,
        baseQualities = baseQualities,
        baseAudio = voice.toAudioTracks(balancer, translate),
        baseSubtitles = subtitles.toSubtitleTracks(),
        headers = headers ?: emptyMap(),
        apiClient = apiClient
    )
}

internal fun List<LampacVoiceDto>?.toDomainVoices(): List<LampacVoice> =
    this?.mapNotNull { voice ->
        val id = voice.id ?: return@mapNotNull null
        LampacVoice(id = id, name = voice.name ?: id, isActive = voice.active)
    } ?: emptyList()

internal fun Map<String, String>?.toVideoQualities(): List<VideoQuality> =
    this?.map { (label, url) -> VideoQuality(label = label, url = url) } ?: emptyList()

internal fun List<LampacSubtitleDto>?.toSubtitleTracks(): List<SubtitleTrack> =
    this?.map { sub ->
        SubtitleTrack(
            id = sub.label,
            name = sub.label,
            language = sub.label,
            isExternal = true,
            url = sub.url
        )
    } ?: emptyList()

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
    streamUrl: String,
    title: String,
    translateName: String?,
    baseQualities: List<VideoQuality>,
    baseAudio: List<AudioTrack>,
    baseSubtitles: List<SubtitleTrack>,
    headers: Map<String, String>,
    apiClient: LampacApiClient
): LampacStreamInfo {
    var qualities = baseQualities
    var audioTracks = baseAudio
    var subtitles = baseSubtitles

    if (streamUrl.contains(".m3u8")) {
        val resolved = apiClient.resolveHls(streamUrl)
        if (qualities.isEmpty() && resolved.qualityVariants.isNotEmpty()) qualities = resolved.qualityVariants
        if (audioTracks.isEmpty() && resolved.audioTracks.isNotEmpty()) audioTracks = resolved.audioTracks
        if (subtitles.isEmpty() && resolved.subtitleTracks.isNotEmpty()) subtitles = resolved.subtitleTracks
    }

    return LampacStreamInfo(
        title = title,
        translation = translateName,
        streamUrl = streamUrl,
        qualities = qualities,
        audioTracks = audioTracks,
        subtitles = subtitles,
        headers = headers
    )
}
