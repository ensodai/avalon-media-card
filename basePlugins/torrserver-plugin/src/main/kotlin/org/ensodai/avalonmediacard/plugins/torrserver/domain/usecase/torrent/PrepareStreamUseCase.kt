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
import org.ensodai.avalonmediacard.contract.plugins.TorrentMapping
import org.ensodai.avalonmediacard.plugins.torrserver.data.network.dto.TorrServerFile
import org.ensodai.avalonmediacard.plugins.torrserver.data.network.dto.TorrServerGstProbeInfo
import org.ensodai.avalonmediacard.plugins.torrserver.data.network.dto.TorrServerGstTrack
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrFilePath
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrHash
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalFileBytes
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalFiles
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalHash
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalInt
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalProbeInfo
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalUserId
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrText
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrUrl
import org.ensodai.avalonmediacard.plugins.torrserver.domain.repository.TorrServerRepository
import org.ensodai.avalonmediacard.plugins.torrserver.domain.repository.TorrStreamUrlRequest
import java.util.Base64

private val PREPARE_VIDEO_EXTENSIONS = setOf("mkv", "mp4", "avi", "mov", "m4v")
private val UNSUPPORTED_GST_CODECS = setOf("xvid", "divx", "mpeg4")

private data class ParsedStreamUrl(
    val cleanUrl: TorrUrl,
    val existingHash: TorrOptionalHash,
    val season: TorrOptionalInt,
    val episode: TorrOptionalInt,
    val fileIndex: TorrOptionalInt
)

private data class ParsedEpisodeNumbers(
    val seasons: List<Int>,
    val episodes: List<Int>,
    val isAbsolute: Boolean
)

private sealed interface OptionalUrl {
    data class Present(val url: Url) : OptionalUrl
    data object Absent : OptionalUrl
}

private data class PlaybackResolution(
    val useGst: Boolean,
    val audioTracks: List<AudioTrack>,
    val subtitleTracks: List<SubtitleTrack>
)

private data class FileIndexQuery(
    val hash: TorrHash,
    val seasonParam: TorrOptionalInt,
    val episodeParam: TorrOptionalInt,
    val streamTitle: TorrText,
    val existingFileIndex: TorrOptionalInt
)

class PrepareStreamUseCase(
    private val context: PluginContext,
    private val torrServerRepository: TorrServerRepository
) {
    suspend fun execute(stream: MediaStream, user: TorrOptionalUserId): MediaStream {
        if (!isTorrentStream(stream)) return stream

        context.logger.info("Подготовка торрент-стрима: ${stream.title}")
        val parsed = parseStreamUrl(TorrUrl(stream.url))
        val hash = getOrAddTorrent(parsed, user)
        val filesLookup = torrServerRepository.getFiles(hash, user)
        val files = (filesLookup as? TorrOptionalFiles.Loaded)?.files.orEmpty()

        val fileIndex = if (files.isNotEmpty()) {
            mapEpisodesToDatabase(hash, TorrText(stream.title), files)
            resolveTargetFileIndex(
                files,
                FileIndexQuery(hash, parsed.season, parsed.episode, TorrText(stream.title), parsed.fileIndex)
            )
        } else {
            (parsed.fileIndex as? TorrOptionalInt.Present)?.value ?: 1
        }

        val fileName = TorrFilePath(files.find { it.id == fileIndex }?.path ?: "video.mp4")
        return buildPreparedStream(stream, hash, fileIndex, fileName, user)
    }

    private suspend fun buildPreparedStream(
        stream: MediaStream,
        hash: TorrHash,
        fileIndex: Int,
        fileName: TorrFilePath,
        user: TorrOptionalUserId
    ): MediaStream {
        val resolution = resolvePlaybackMethod(hash, fileIndex, fileName, user)
        val finalUrl = torrServerRepository.buildStreamUrl(
            TorrStreamUrlRequest(
                hash = hash,
                fileIndex = TorrOptionalInt.Present(fileIndex),
                filePath = fileName,
                user = user,
                useGst = resolution.useGst,
                audioTrackIndex = TorrOptionalInt.Absent
            )
        )
        val ext = fileName.value.substringAfterLast('.', "mp4")
        context.logger.info(
            "Торрент подготовлен. Ссылка для плеера: ${finalUrl.value} " +
                "(Формат: $ext, Эпизод index: $fileIndex, GST: ${resolution.useGst})"
        )
        context.logger.info(
            "Подготовка завершена. Найдено аудио: ${resolution.audioTracks.size}, " +
                "субтитров: ${resolution.subtitleTracks.size}"
        )

        return stream.copy(
            url = finalUrl.value,
            audioTracks = resolution.audioTracks,
            subtitleTracks = resolution.subtitleTracks
        )
    }

    private suspend fun getOrAddTorrent(parsed: ParsedStreamUrl, user: TorrOptionalUserId): TorrHash {
        if (parsed.existingHash is TorrOptionalHash.Present) {
            context.logger.info("Торрент уже добавлен в TorrServer! Хэш: ${parsed.existingHash.hash.value}")
            return parsed.existingHash.hash
        }
        val torrentFileBytes = downloadTorrentIfHttp(parsed.cleanUrl)
        val hashLookup = torrServerRepository.addTorrent(TorrText(parsed.cleanUrl.value), torrentFileBytes, user)
        check(hashLookup is TorrOptionalHash.Present) { "TorrServer не вернул инфо-хэш торрента" }
        return hashLookup.hash
    }

    private suspend fun downloadTorrentIfHttp(cleanUrl: TorrUrl): TorrOptionalFileBytes {
        if (!cleanUrl.value.startsWith("http") || cleanUrl.value.contains("/stream-proxy/")) {
            return TorrOptionalFileBytes.Absent
        }
        val bytes = suspendRunCatching {
            val resp = context.httpClient.get(cleanUrl.value)
            if (resp.status.isSuccess()) resp.body<ByteArray>() else null
        }.getOrElse { e ->
            context.logger.warn("Не удалось скачать .torrent файл: ${e.message.orEmpty()}")
            null
        }
        return if (bytes != null) TorrOptionalFileBytes.Present(bytes) else TorrOptionalFileBytes.Absent
    }

    private suspend fun mapEpisodesToDatabase(
        hash: TorrHash,
        rootTitle: TorrText,
        files: List<TorrServerFile>
    ) {
        val dbMappings = context.torrentMappings.getMappingsByHash(hash.value)
        val missingFiles = files.filter { f -> dbMappings.none { it.filePath == f.path } }
        if (missingFiles.isEmpty()) return

        val matcher = EpisodeMatcher()
        for (f in missingFiles) {
            if (!isPrepareVideoFile(TorrFilePath(f.path))) continue
            val parsedNumbers = extractParsedNumbers(matcher.parse(rootTitle.value, f.path))
            val _ = context.torrentMappings.saveMapping(
                torrentHash = hash.value,
                filePath = f.path,
                seasons = parsedNumbers.seasons.ifEmpty { null },
                episodes = parsedNumbers.episodes.ifEmpty { null },
                isAbsolute = parsedNumbers.isAbsolute,
                isManual = false,
                fileIndex = f.id,
                fileSize = f.length
            )
        }
    }

    private suspend fun resolveTargetFileIndex(
        files: List<TorrServerFile>,
        query: FileIndexQuery
    ): Int {
        val dbMappings = context.torrentMappings.getMappingsByHash(query.hash.value)
        return when {
            query.seasonParam is TorrOptionalInt.Present || query.episodeParam is TorrOptionalInt.Present ->
                resolveSeasonEpisodeFileIndex(files, dbMappings, query)
            query.existingFileIndex is TorrOptionalInt.Absent -> {
                val largest = files.maxByOrNull { it.length }
                largest?.also {
                    context.logger.info("Выбран самый большой файл для фильма: ${it.path} (index: ${it.id})")
                }?.id ?: 1
            }
            else -> (query.existingFileIndex as TorrOptionalInt.Present).value
        }
    }

    private fun resolveSeasonEpisodeFileIndex(
        files: List<TorrServerFile>,
        dbMappings: List<TorrentMapping>,
        query: FileIndexQuery
    ): Int {
        val seasonVal = (query.seasonParam as? TorrOptionalInt.Present)?.value
        val episodeVal = (query.episodeParam as? TorrOptionalInt.Present)?.value
            ?: TitleParser.parseEpisodePattern(query.streamTitle.value)
        val seasonLabel = seasonVal?.toString().orEmpty()
        val episodeLabel = episodeVal?.toString().orEmpty()
        val matchedMapping = dbMappings.find { m ->
            val seasonMatches = seasonVal == null || m.seasons?.contains(seasonVal) == true
            val episodeMatches = episodeVal == null || m.episodes?.contains(episodeVal) == true
            m.episodes != null && seasonMatches && episodeMatches
        }
        val matchedFile = matchedMapping?.let { m -> files.find { it.path == m.filePath } }
        return if (matchedFile != null) {
            context.logger.info(
                "Найден файл по маппингу S$seasonLabel E$episodeLabel: ${matchedFile.path} " +
                    "(index: ${matchedFile.id})"
            )
            matchedFile.id
        } else {
            val fallback = files.filter { isPrepareVideoFile(TorrFilePath(it.path)) }.maxByOrNull { it.length }
            fallback?.also {
                context.logger.info(
                    "Маппинг не нашел S$seasonLabel E$episodeLabel. " +
                        "Фолбэк на самый большой файл: ${it.path}"
                )
            }?.id ?: 1
        }
    }

    private suspend fun resolvePlaybackMethod(
        hash: TorrHash,
        fileIndex: Int,
        fileName: TorrFilePath,
        user: TorrOptionalUserId
    ): PlaybackResolution {
        val useGstRequested = context.integrationManager.getTorrServerUseGst(
            (user as? TorrOptionalUserId.Identified)?.userId
        )
        val probeLookup = if (useGstRequested) {
            torrServerRepository.getGstProbe(hash, TorrOptionalInt.Present(fileIndex), user)
        } else {
            TorrOptionalProbeInfo.Missing
        }
        return if (!useGstRequested || !isGstSupported(probeLookup, fileName)) {
            if (useGstRequested) {
                val ext = fileName.value.substringAfterLast('.', "")
                context.logger.warn(
                    "GST probe провалился или контейнер/кодек ($ext) не поддерживается GStreamer HLS. " +
                        "Фоллбэк на обычный поток."
                )
            }
            PlaybackResolution(useGst = false, audioTracks = emptyList(), subtitleTracks = emptyList())
        } else {
            collectProbeTracks((probeLookup as TorrOptionalProbeInfo.Found).info, hash, fileIndex, fileName, user)
        }
    }

    private suspend fun collectProbeTracks(
        probeInfo: TorrServerGstProbeInfo,
        hash: TorrHash,
        fileIndex: Int,
        fileName: TorrFilePath,
        user: TorrOptionalUserId
    ): PlaybackResolution {
        val audioTracks = mutableListOf<AudioTrack>()
        val subtitleTracks = mutableListOf<SubtitleTrack>()
        probeInfo.tracks.orEmpty().forEach { track ->
            when (track.type) {
                "audio" -> audioTracks.add(toAudioTrack(track, hash, fileIndex, fileName, user))
                "subtitle" -> subtitleTracks.add(toSubtitleTrack(track, hash, fileIndex, user))
            }
        }
        return PlaybackResolution(useGst = true, audioTracks = audioTracks, subtitleTracks = subtitleTracks)
    }

    private suspend fun toAudioTrack(
        track: TorrServerGstTrack,
        hash: TorrHash,
        fileIndex: Int,
        fileName: TorrFilePath,
        user: TorrOptionalUserId
    ): AudioTrack {
        val trackUrl = torrServerRepository.buildStreamUrl(
            TorrStreamUrlRequest(
                hash = hash,
                fileIndex = TorrOptionalInt.Present(fileIndex),
                filePath = fileName,
                user = user,
                useGst = true,
                audioTrackIndex = TorrOptionalInt.Present(track.index)
            )
        )
        return AudioTrack(
            id = track.index.toString(),
            name = resolveTrackDisplayName(track, TorrText("Track")).value,
            language = track.language,
            channels = track.channels ?: 2,
            isDefault = track.index == 0,
            url = trackUrl.value
        )
    }

    private suspend fun toSubtitleTrack(
        track: TorrServerGstTrack,
        hash: TorrHash,
        fileIndex: Int,
        user: TorrOptionalUserId
    ): SubtitleTrack {
        val subUrl = torrServerRepository.buildSubtitleUrl(hash, TorrOptionalInt.Present(fileIndex), track.index, user)
        return SubtitleTrack(
            id = track.index.toString(),
            name = resolveTrackDisplayName(track, TorrText("Subtitle")).value,
            language = track.language,
            isExternal = false,
            url = subUrl.value
        )
    }
}

private fun isTorrentStream(stream: MediaStream): Boolean =
    stream.type == StreamType.Torrent ||
        stream.sourceName.contains("TorrServer", ignoreCase = true) ||
        stream.url.contains("/stream/video") ||
        stream.url.contains("magnet:") ||
        stream.url.endsWith(".torrent")

private fun isPrepareVideoFile(path: TorrFilePath): Boolean =
    path.value.substringAfterLast('.', "").lowercase() in PREPARE_VIDEO_EXTENSIONS

private fun parseStreamUrl(rawUrl: TorrUrl): ParsedStreamUrl {
    val optionalUrl = runSafeUrl(TorrText(rawUrl.value))
    val urlObj = (optionalUrl as? OptionalUrl.Present)?.url
    val cleanUrl = TorrUrl(
        rawUrl.value
            .substringBefore("&season=")
            .substringBefore("?season=")
            .substringBefore("&episode=")
            .substringBefore("?episode=")
    )
    val decodedUrl = decodeProxyUrlParam(rawUrl)
    val decodedUrlObj = (runSafeUrl(TorrText(decodedUrl.value)) as? OptionalUrl.Present)?.url
    val hashVal = listOfNotNull(
        decodedUrlObj?.parameters?.get("link"),
        urlObj?.parameters?.get("link"),
        (extractGstSegmentHash(decodedUrl) as? TorrOptionalHash.Present)?.hash?.value,
        (extractGstSegmentHash(rawUrl) as? TorrOptionalHash.Present)?.hash?.value
    ).firstOrNull { it.isNotBlank() }
    val indexVal = decodedUrlObj?.parameters?.get("index")?.toIntOrNull()
        ?: urlObj?.parameters?.get("index")?.toIntOrNull()
        ?: (extractIndexQueryParam(decodedUrl) as? TorrOptionalInt.Present)?.value

    return ParsedStreamUrl(
        cleanUrl = cleanUrl,
        existingHash = hashVal?.let { TorrOptionalHash.Present(TorrHash(it)) } ?: TorrOptionalHash.Absent,
        season = extractOptionalQueryInt(optionalUrl, rawUrl, TorrText("season")),
        episode = extractOptionalQueryInt(optionalUrl, rawUrl, TorrText("episode")),
        fileIndex = indexVal?.let(TorrOptionalInt::Present) ?: TorrOptionalInt.Absent
    )
}

private fun extractOptionalQueryInt(optionalUrl: OptionalUrl, rawUrl: TorrUrl, key: TorrText): TorrOptionalInt {
    val urlObj = (optionalUrl as? OptionalUrl.Present)?.url
    val value = urlObj?.parameters?.get(key.value)?.toIntOrNull()
        ?: rawUrl.value.substringAfter("${key.value}=", "").substringBefore("&").toIntOrNull()
    return value?.let(TorrOptionalInt::Present) ?: TorrOptionalInt.Absent
}

private fun runSafeUrl(raw: TorrText): OptionalUrl = runCatchingUrl(raw)

private fun runCatchingUrl(raw: TorrText): OptionalUrl = try {
    OptionalUrl.Present(Url(raw.value))
} catch (_: IllegalArgumentException) {
    OptionalUrl.Absent
}

private fun decodeProxyUrlParam(rawUrl: TorrUrl): TorrUrl = try {
    val encoded = rawUrl.value.substringAfter("url=", "").substringBefore("&")
    if (encoded.isNotEmpty()) TorrUrl(String(Base64.getUrlDecoder().decode(encoded))) else rawUrl
} catch (_: IllegalArgumentException) {
    rawUrl
}

private fun extractGstSegmentHash(url: TorrUrl): TorrOptionalHash =
    if (url.value.contains("/gst/")) {
        val segment = url.value.substringAfter("/gst/").substringBefore("/")
        if (segment.isNotBlank()) TorrOptionalHash.Present(TorrHash(segment)) else TorrOptionalHash.Absent
    } else {
        TorrOptionalHash.Absent
    }

private fun extractIndexQueryParam(url: TorrUrl): TorrOptionalInt {
    if (!url.value.contains("index=")) return TorrOptionalInt.Absent
    val parsed = url.value.substringAfter("index=").substringBefore("&").toIntOrNull()
    return if (parsed != null) TorrOptionalInt.Present(parsed) else TorrOptionalInt.Absent
}

private fun extractParsedNumbers(result: MappingResult): ParsedEpisodeNumbers = when (result) {
    is MappingResult.Success -> ParsedEpisodeNumbers(result.seasons, result.episodes, result.isAbsolute)
    is MappingResult.Partial -> ParsedEpisodeNumbers(emptyList(), result.episodes, result.isAbsolute)
    is MappingResult.Failed -> ParsedEpisodeNumbers(emptyList(), emptyList(), false)
}

private fun isGstSupported(probeLookup: TorrOptionalProbeInfo, fileName: TorrFilePath): Boolean {
    if (probeLookup !is TorrOptionalProbeInfo.Found) return false
    val probeInfo = probeLookup.info
    val ext = fileName.value.substringAfterLast('.', "").lowercase()
    val container = probeInfo.container?.lowercase().orEmpty()
    val videoCodec = probeInfo.tracks?.find { it.type == "video" }?.codec?.lowercase().orEmpty()
    val invalidCodec = UNSUPPORTED_GST_CODECS.any { videoCodec.contains(it) }
    return ext != "avi" && !container.contains("avi") && !invalidCodec
}

private fun resolveTrackDisplayName(track: TorrServerGstTrack, prefix: TorrText): TorrText = TorrText(
    track.title?.takeIf { it.isNotBlank() }
        ?: track.language?.takeIf { it.isNotBlank() }
        ?: "${prefix.value} ${track.index}"
)
