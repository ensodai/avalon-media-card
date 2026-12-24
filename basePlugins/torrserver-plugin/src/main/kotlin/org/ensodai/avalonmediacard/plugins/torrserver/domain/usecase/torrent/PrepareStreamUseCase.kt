package org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.torrent

import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.http.Url
import io.ktor.http.isSuccess
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.parsers.EpisodeMatcher
import org.ensodai.avalonmediacard.contract.parsers.MappingResult
import org.ensodai.avalonmediacard.contract.parsers.TitleParser
import org.ensodai.avalonmediacard.contract.plugins.AudioTrack
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.contract.plugins.SubtitleTrack
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrServerFile
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrServerGstProbeInfo
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrServerGstTrack
import org.ensodai.avalonmediacard.plugins.torrserver.domain.repository.TorrServerRepository
import java.util.Base64
import kotlin.uuid.Uuid

private val PREPARE_VIDEO_EXTENSIONS = setOf("mkv", "mp4", "avi", "mov", "m4v")
private val UNSUPPORTED_GST_CODECS = setOf("xvid", "divx", "mpeg4")

private data class ParsedStreamUrl(
    val cleanUrl: String,
    val existingHash: String?,
    val season: Int?,
    val episode: Int?,
    val fileIndex: Int?
)

private data class PlaybackResolution(
    val useGst: Boolean,
    val audioTracks: List<AudioTrack>,
    val subtitleTracks: List<SubtitleTrack>
)

class PrepareStreamUseCase(
    private val context: PluginContext,
    private val torrServerRepository: TorrServerRepository
) {
    suspend fun execute(stream: MediaStream, userId: Uuid?): MediaStream {
        if (!isTorrentStream(stream)) return stream

        context.logger.info("Подготовка торрент-стрима: ${stream.title}")
        val parsed = parseStreamUrl(stream.url)
        val hash = getOrAddTorrent(parsed, userId)
        val files = torrServerRepository.getFiles(hash, userId).orEmpty()

        val fileIndex = if (files.isNotEmpty()) {
            mapEpisodesToDatabase(hash, stream.title, files)
            resolveTargetFileIndex(files, hash, parsed.season, parsed.episode, stream.title, parsed.fileIndex)
        } else {
            parsed.fileIndex ?: 1
        }

        val fileName = files.find { it.id == fileIndex }?.path ?: "video.mp4"
        val resolution = resolvePlaybackMethod(hash, fileIndex, fileName, userId)
        val finalUrl = torrServerRepository.buildStreamUrl(hash, fileIndex, fileName, userId, resolution.useGst)
        val ext = fileName.substringAfterLast('.', "mp4")

        context.logger.info(
            "Торрент подготовлен. Ссылка для плеера: $finalUrl " +
                "(Формат: $ext, Эпизод index: $fileIndex, GST: ${resolution.useGst})"
        )
        context.logger.info(
            "Подготовка завершена. Найдено аудио: ${resolution.audioTracks.size}, " +
                "субтитров: ${resolution.subtitleTracks.size}"
        )

        return stream.copy(
            url = finalUrl,
            audioTracks = resolution.audioTracks,
            subtitleTracks = resolution.subtitleTracks
        )
    }

    private suspend fun getOrAddTorrent(parsed: ParsedStreamUrl, userId: Uuid?): String {
        val existingHash = parsed.existingHash
        if (!existingHash.isNullOrBlank()) {
            context.logger.info("Торрент уже добавлен в TorrServer! Хэш: $existingHash")
            return existingHash
        }

        val torrentFileBytes = downloadTorrentIfHttp(parsed.cleanUrl)
        val hash = torrServerRepository.addTorrent(parsed.cleanUrl, torrentFileBytes, userId)
        return checkNotNull(hash) { "TorrServer не вернул инфо-хэш торрента" }
    }

    private suspend fun downloadTorrentIfHttp(cleanUrl: String): ByteArray? =
        if (cleanUrl.startsWith("http") && !cleanUrl.contains("/stream-proxy/")) {
            suspendRunCatching {
                val resp = context.httpClient.get(cleanUrl)
                if (resp.status.isSuccess()) resp.body<ByteArray>() else null
            }.getOrElse { e ->
                context.logger.warn("Не удалось скачать .torrent файл: ${e.message}")
                null
            }
        } else {
            null
        }

    private suspend fun mapEpisodesToDatabase(
        hash: String,
        rootTitle: String,
        files: List<TorrServerFile>
    ) {
        val dbMappings = context.torrentMappings.getMappingsByHash(hash)
        val missingFiles = files.filter { f -> dbMappings.none { it.filePath == f.path } }
        if (missingFiles.isEmpty()) return

        val matcher = EpisodeMatcher()
        for (f in missingFiles) {
            if (!isPrepareVideoFile(f.path)) continue
            val (seasons, episodes, isAbsolute) = extractParsedNumbers(matcher.parse(rootTitle, f.path))
            val _ = context.torrentMappings.saveMapping(
                torrentHash = hash,
                filePath = f.path,
                seasons = seasons,
                episodes = episodes,
                isAbsolute = isAbsolute,
                isManual = false,
                fileIndex = f.id,
                fileSize = f.length
            )
        }
    }

    private suspend fun resolveTargetFileIndex(
        files: List<TorrServerFile>,
        hash: String,
        seasonParam: Int?,
        episodeParam: Int?,
        streamTitle: String,
        existingFileIndex: Int?
    ): Int {
        val dbMappings = context.torrentMappings.getMappingsByHash(hash)
        return when {
            seasonParam != null || episodeParam != null -> resolveSeasonEpisodeFileIndex(
                files,
                dbMappings,
                seasonParam,
                episodeParam,
                streamTitle
            )
            existingFileIndex == null -> {
                val largest = files.maxByOrNull { it.length }
                largest?.also {
                    context.logger.info("Выбран самый большой файл для фильма: ${it.path} (index: ${it.id})")
                }?.id ?: 1
            }
            else -> existingFileIndex
        }
    }

    private fun resolveSeasonEpisodeFileIndex(
        files: List<TorrServerFile>,
        dbMappings: List<org.ensodai.avalonmediacard.contract.plugins.TorrentMapping>,
        seasonParam: Int?,
        episodeParam: Int?,
        streamTitle: String
    ): Int {
        val episodeMatch = episodeParam ?: TitleParser.parseEpisodePattern(streamTitle)
        val matchedMapping = dbMappings.find { m ->
            val seasonMatches = seasonParam == null || m.seasons?.contains(seasonParam) == true
            val episodeMatches = episodeMatch == null || m.episodes?.contains(episodeMatch) == true
            m.episodes != null && seasonMatches && episodeMatches
        }
        val matchedFile = matchedMapping?.let { m -> files.find { it.path == m.filePath } }
        return if (matchedFile != null) {
            context.logger.info(
                "Найден файл по маппингу S$seasonParam E$episodeParam: ${matchedFile.path} " +
                    "(index: ${matchedFile.id})"
            )
            matchedFile.id
        } else {
            val fallback = files.filter { isPrepareVideoFile(it.path) }.maxByOrNull { it.length }
            fallback?.also {
                context.logger.info(
                    "Маппинг не нашел S$seasonParam E$episodeParam. " +
                        "Фолбэк на самый большой файл: ${it.path}"
                )
            }?.id ?: 1
        }
    }

    private suspend fun resolvePlaybackMethod(
        hash: String,
        fileIndex: Int,
        fileName: String,
        userId: Uuid?
    ): PlaybackResolution {
        val useGstRequested = context.integrationManager.getTorrServerUseGst(userId)
        val probeInfo = if (useGstRequested) torrServerRepository.getGstProbe(hash, fileIndex, userId) else null
        return if (!useGstRequested || !isGstSupported(probeInfo, fileName)) {
            if (useGstRequested) {
                val ext = fileName.substringAfterLast('.', "")
                context.logger.warn(
                    "GST probe провалился или контейнер/кодек ($ext) не поддерживается GStreamer HLS. " +
                        "Фоллбэк на обычный поток."
                )
            }
            PlaybackResolution(useGst = false, audioTracks = emptyList(), subtitleTracks = emptyList())
        } else {
            collectProbeTracks(probeInfo, hash, fileIndex, fileName, userId)
        }
    }

    private suspend fun collectProbeTracks(
        probeInfo: TorrServerGstProbeInfo?,
        hash: String,
        fileIndex: Int,
        fileName: String,
        userId: Uuid?
    ): PlaybackResolution {
        val audioTracks = mutableListOf<AudioTrack>()
        val subtitleTracks = mutableListOf<SubtitleTrack>()
        probeInfo?.tracks.orEmpty().forEach { track ->
            when (track.type) {
                "audio" -> audioTracks.add(toAudioTrack(track, hash, fileIndex, fileName, userId))
                "subtitle" -> subtitleTracks.add(toSubtitleTrack(track, hash, fileIndex, userId))
            }
        }
        return PlaybackResolution(useGst = true, audioTracks = audioTracks, subtitleTracks = subtitleTracks)
    }

    private suspend fun toAudioTrack(
        track: TorrServerGstTrack,
        hash: String,
        fileIndex: Int,
        fileName: String,
        userId: Uuid?
    ): AudioTrack {
        val trackUrl = torrServerRepository.buildStreamUrl(
            hash = hash,
            fileIndex = fileIndex,
            filePath = fileName,
            userId = userId,
            useGst = true,
            audioTrackIndex = track.index
        )
        return AudioTrack(
            id = track.index.toString(),
            name = resolveTrackDisplayName(track, prefix = "Track"),
            language = track.language,
            channels = track.channels ?: 2,
            isDefault = track.index == 0,
            url = trackUrl
        )
    }

    private suspend fun toSubtitleTrack(
        track: TorrServerGstTrack,
        hash: String,
        fileIndex: Int,
        userId: Uuid?
    ): SubtitleTrack {
        val subUrl = torrServerRepository.buildSubtitleUrl(hash, fileIndex, track.index, userId)
        return SubtitleTrack(
            id = track.index.toString(),
            name = resolveTrackDisplayName(track, prefix = "Subtitle"),
            language = track.language,
            isExternal = false,
            url = subUrl
        )
    }
}

private fun isTorrentStream(stream: MediaStream): Boolean =
    stream.type == StreamType.Torrent ||
        stream.sourceName.contains("TorrServer", ignoreCase = true) ||
        stream.url.contains("/stream/video") ||
        stream.url.contains("magnet:") ||
        stream.url.endsWith(".torrent")

private fun isPrepareVideoFile(path: String): Boolean =
    path.substringAfterLast('.', "").lowercase() in PREPARE_VIDEO_EXTENSIONS

private fun parseStreamUrl(rawUrl: String): ParsedStreamUrl {
    val urlObj = runSafeUrl(rawUrl)
    val season = urlObj?.parameters?.get("season")?.toIntOrNull()
        ?: rawUrl.substringAfter("season=", "").substringBefore("&").toIntOrNull()
    val episode = urlObj?.parameters?.get("episode")?.toIntOrNull()
        ?: rawUrl.substringAfter("episode=", "").substringBefore("&").toIntOrNull()
    val cleanUrl = rawUrl
        .substringBefore("&season=")
        .substringBefore("?season=")
        .substringBefore("&episode=")
        .substringBefore("?episode=")
    val decodedUrl = decodeProxyUrlParam(rawUrl)
    val decodedUrlObj = runSafeUrl(decodedUrl)

    val hash = decodedUrlObj?.parameters?.get("link")
        ?: urlObj?.parameters?.get("link")
        ?: extractGstSegmentHash(decodedUrl)
        ?: extractGstSegmentHash(rawUrl)

    val index = decodedUrlObj?.parameters?.get("index")?.toIntOrNull()
        ?: urlObj?.parameters?.get("index")?.toIntOrNull()
        ?: extractIndexQueryParam(decodedUrl)

    return ParsedStreamUrl(cleanUrl, hash, season, episode, index)
}

private fun runSafeUrl(raw: String): Url? = try {
    Url(raw)
} catch (_: Exception) {
    null
}

private fun decodeProxyUrlParam(rawUrl: String): String = try {
    val encoded = rawUrl.substringAfter("url=", "").substringBefore("&")
    if (encoded.isNotEmpty()) String(Base64.getUrlDecoder().decode(encoded)) else rawUrl
} catch (_: Exception) {
    rawUrl
}

private fun extractGstSegmentHash(url: String): String? =
    if (url.contains("/gst/")) url.substringAfter("/gst/").substringBefore("/") else null

private fun extractIndexQueryParam(url: String): Int? =
    if (url.contains("index=")) url.substringAfter("index=").substringBefore("&").toIntOrNull() else null

private fun extractParsedNumbers(result: MappingResult): Triple<List<Int>?, List<Int>?, Boolean> = when (result) {
    is MappingResult.Success -> Triple(result.seasons, result.episodes, result.isAbsolute)
    is MappingResult.Partial -> Triple(null, result.episodes, result.isAbsolute)
    is MappingResult.Failed -> Triple(null, null, false)
}

private fun isGstSupported(probeInfo: TorrServerGstProbeInfo?, fileName: String): Boolean {
    val ext = fileName.substringAfterLast('.', "").lowercase()
    val container = probeInfo?.container?.lowercase().orEmpty()
    val videoCodec = probeInfo?.tracks?.find { it.type == "video" }?.codec?.lowercase().orEmpty()
    val invalidCodec = UNSUPPORTED_GST_CODECS.any { videoCodec.contains(it) }
    return probeInfo != null && ext != "avi" && !container.contains("avi") && !invalidCodec
}

private fun resolveTrackDisplayName(track: TorrServerGstTrack, prefix: String): String =
    track.title?.takeIf { it.isNotBlank() }
        ?: track.language?.takeIf { it.isNotBlank() }
        ?: "$prefix ${track.index}"
