package org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.torrent

import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.http.isSuccess
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.parsers.EpisodeMatcher
import org.ensodai.avalonmediacard.contract.parsers.MappingResult
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.rpc.SourceSelectionResult
import org.ensodai.avalonmediacard.contract.slot.TorrentFileItem
import org.ensodai.avalonmediacard.plugins.torrserver.data.network.dto.TorrServerFile
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrFilePath
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrHash
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalEntityType
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalFileBytes
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalFiles
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalHash
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalInt
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalMediaId
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalUserId
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrText
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrUrl
import org.ensodai.avalonmediacard.plugins.torrserver.domain.repository.TorrServerRepository
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.RemapFileMeta
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.RemapTorrentFileCommand

private val INSPECTOR_VIDEO_EXTENSIONS = setOf("mkv", "mp4", "avi", "mov", "m4v")

data class TorrentInspectionTarget(
    val mediaId: TorrOptionalMediaId,
    val mediaType: TorrOptionalEntityType,
    val user: TorrOptionalUserId,
    val targetSeason: TorrOptionalInt,
    val targetEpisode: TorrOptionalInt
)

data class TorrentInspectionRequest(
    val magnetUrl: TorrUrl,
    val title: TorrText,
    val torrentFileBytes: TorrOptionalFileBytes,
    val target: TorrentInspectionTarget
)

private data class SeriesInspectionContext(
    val hash: TorrHash,
    val title: TorrText,
    val files: List<TorrServerFile>,
    val target: TorrentInspectionTarget
)

class InspectAndMapTorrentUseCase(
    private val context: PluginContext,
    private val torrServerRepository: TorrServerRepository
) {
    suspend fun execute(request: TorrentInspectionRequest): SourceSelectionResult {
        val typeLabel = (request.target.mediaType as? TorrOptionalEntityType.Present)?.type?.name.orEmpty()
        context.logger.info(
            "Запуск инспектора для ${request.magnetUrl.value} (type: $typeLabel, title: ${request.title.value})"
        )
        val cleanUrl = TorrUrl(request.magnetUrl.value.substringBefore("&season=").substringBefore("?season="))
        val fileBytes = when (request.torrentFileBytes) {
            is TorrOptionalFileBytes.Present -> request.torrentFileBytes
            TorrOptionalFileBytes.Absent -> downloadTorrentFileIfNeeded(cleanUrl)
        }
        val hashLookup = torrServerRepository.addTorrent(TorrText(cleanUrl.value), fileBytes, request.target.user)
        return when (hashLookup) {
            TorrOptionalHash.Absent -> {
                context.logger.error("InspectAndMapTorrentUseCase: Failed to add torrent to TorrServer", null)
                SourceSelectionResult.Error("Не удалось добавить торрент в TorrServer")
            }
            is TorrOptionalHash.Present -> inspectTorrentFiles(hashLookup.hash, request)
        }
    }

    private suspend fun inspectTorrentFiles(
        hash: TorrHash,
        request: TorrentInspectionRequest
    ): SourceSelectionResult {
        val filesLookup = torrServerRepository.getFiles(hash, request.target.user)
        val files = (filesLookup as? TorrOptionalFiles.Loaded)?.files.orEmpty()
        val isMovie = (request.target.mediaType as? TorrOptionalEntityType.Present)?.type == EntityType.MOVIE
        return when {
            files.isEmpty() -> {
                context.logger.error("Не удалось получить файлы торрента из TorrServer", null)
                SourceSelectionResult.Error("Не удалось получить список файлов из раздачи")
            }
            isMovie -> handleMovieTorrent(hash, files, request.target.mediaId, request.target.user)
            else -> handleSeriesTorrent(SeriesInspectionContext(hash, request.title, files, request.target))
        }
    }

    private suspend fun downloadTorrentFileIfNeeded(cleanUrl: TorrUrl): TorrOptionalFileBytes {
        if (!cleanUrl.value.startsWith("http")) return TorrOptionalFileBytes.Absent
        val bytes = suspendRunCatching {
            val resp = context.httpClient.get(cleanUrl.value)
            if (resp.status.isSuccess()) resp.body<ByteArray>() else null
        }.getOrElse { e ->
            context.logger.warn("Не удалось скачать .torrent файл из Prowlarr/Jackett: ${e.message.orEmpty()}")
            null
        }
        return if (bytes != null) TorrOptionalFileBytes.Present(bytes) else TorrOptionalFileBytes.Absent
    }

    private suspend fun handleMovieTorrent(
        hash: TorrHash,
        files: List<TorrServerFile>,
        mediaId: TorrOptionalMediaId,
        user: TorrOptionalUserId
    ): SourceSelectionResult {
        context.logger.info("Обработка ТОРРЕНТА ДЛЯ ФИЛЬМА")
        val largestVideoFile = files.filter { isVideoPath(TorrFilePath(it.path)) }.maxByOrNull { it.length }
        return if (largestVideoFile != null) {
            val mapping = context.torrentMappings.saveMapping(
                torrentHash = hash.value,
                filePath = largestVideoFile.path,
                fileSize = largestVideoFile.length,
                fileIndex = largestVideoFile.id,
                seasons = null,
                episodes = null,
                isAbsolute = false,
                isManual = false,
                mediaId = (mediaId as? TorrOptionalMediaId.Present)?.mediaId?.value
            )
            context.logger.info(
                "Сохранили маппинг фильма в БД: hash=${hash.value}, path=${largestVideoFile.path}, " +
                    "mediaId=${mapping.mediaId.orEmpty()}"
            )
            bindTorrentToUser(user, mediaId, hash)
            SourceSelectionResult.Ready(null, null)
        } else {
            context.logger.error("В торренте фильма не найдено подходящих видеофайлов", null)
            torrServerRepository.dropTorrent(hash, user)
            SourceSelectionResult.Error("В раздаче не найдено видеофайлов")
        }
    }

    private suspend fun handleSeriesTorrent(ctx: SeriesInspectionContext): SourceSelectionResult {
        val filePaths = ctx.files.map { it.path }.filter { it.isNotEmpty() && isVideoPath(TorrFilePath(it)) }
        context.logger.info("Отправляем в парсер ${filePaths.size} видеофайлов сериала")
        val parseResults = EpisodeMatcher().parseBatch(ctx.title.value, filePaths)
        logParseErrorsIfAny(parseResults)

        val successCount = parseResults.values.count { it is MappingResult.Success }
        val alignedEpisodesMap = alignAndPersistSeries(ctx, parseResults)

        return if (parseResults.values.any { it is MappingResult.Failed || it is MappingResult.Partial } ||
            successCount == 0
        ) {
            SourceSelectionResult.RequiresManualMapping(
                torrentHash = ctx.hash.value,
                torrentTitle = ctx.title.value,
                files = buildTorrentFileItems(ctx.files, parseResults, alignedEpisodesMap, ctx.target.mediaId, ctx.hash)
            )
        } else {
            SourceSelectionResult.Ready(
                targetSeason = (ctx.target.targetSeason as? TorrOptionalInt.Present)?.value,
                targetEpisode = (ctx.target.targetEpisode as? TorrOptionalInt.Present)?.value
            )
        }
    }

    private fun logParseErrorsIfAny(parseResults: Map<String, MappingResult>) {
        val errors = parseResults.filter { it.value is MappingResult.Failed || it.value is MappingResult.Partial }
        if (errors.isNotEmpty()) {
            val fileList = errors.keys.joinToString { it.substringAfterLast('/') }
            context.logger.error("Ошибки парсинга для файлов: $fileList -> ${errors.values}", null)
        }
    }

    private suspend fun alignAndPersistSeries(
        ctx: SeriesInspectionContext,
        parseResults: Map<String, MappingResult>
    ): Map<TorrFilePath, List<Int>> {
        val successEntries = parseResults.entries.filter { it.value is MappingResult.Success }
        if (successEntries.isEmpty()) return emptyMap()

        val alignedEpisodesMap = alignSeriesSeasons(ctx.target.mediaId, ctx.target.mediaType, successEntries)
        context.logger.info("Парсинг завершен. Успешных файлов: ${successEntries.size}. Сохраняем в БД.")
        for ((path, result) in successEntries) {
            val sRes = result as MappingResult.Success
            val fileObj = ctx.files.find { it.path == path }
            val finalEpisodes = alignedEpisodesMap[TorrFilePath(path)] ?: sRes.episodes
            val mapping = context.torrentMappings.saveMapping(
                torrentHash = ctx.hash.value,
                filePath = path,
                fileSize = fileObj?.length,
                fileIndex = fileObj?.id,
                seasons = sRes.seasons,
                episodes = finalEpisodes,
                isAbsolute = sRes.isAbsolute,
                isManual = false,
                mediaId = (ctx.target.mediaId as? TorrOptionalMediaId.Present)?.mediaId?.value
            )
            context.logger.info(
                "Сохранили маппинг в БД: hash=${ctx.hash.value}, path=$path, " +
                    "mediaId=${mapping.mediaId.orEmpty()}, episodes=$finalEpisodes"
            )
        }
        bindTorrentToUser(ctx.target.user, ctx.target.mediaId, ctx.hash)
        return alignedEpisodesMap
    }

    private suspend fun alignSeriesSeasons(
        mediaId: TorrOptionalMediaId,
        mediaType: TorrOptionalEntityType,
        successEntries: List<Map.Entry<String, MappingResult>>
    ): Map<TorrFilePath, List<Int>> {
        val isMovie = (mediaType as? TorrOptionalEntityType.Present)?.type == EntityType.MOVIE
        if (mediaId !is TorrOptionalMediaId.Present || isMovie) return emptyMap()
        val mediaKey = MediaKey(MediaProvider.Tmdb, EntityType.TV, mediaId.mediaId.value)
        val alignedEpisodesMap = mutableMapOf<TorrFilePath, List<Int>>()
        val successfulBySeason = successEntries.groupBy {
            (it.value as MappingResult.Success).seasons.firstOrNull() ?: 1
        }
        for ((seasonNum, entries) in successfulBySeason) {
            val tmdbRu = suspendRunCatching { context.catalog.getSeasonDetails(mediaKey, seasonNum, "ru") }
                .getOrNull().orEmpty()
            val tmdbEn = suspendRunCatching { context.catalog.getSeasonDetails(mediaKey, seasonNum, "en") }
                .getOrNull().orEmpty()
            val fileInputs = entries.map { (path, res) ->
                EpisodeAligner.FileInput(
                    filePath = TorrFilePath(path),
                    parsedSeason = seasonNum,
                    parsedEpisodes = (res as MappingResult.Success).episodes,
                    isManual = false
                )
            }
            EpisodeAligner.alignSeason(seasonNum, fileInputs, tmdbRu, tmdbEn).forEach { (path, aligned) ->
                alignedEpisodesMap[path] = listOf(aligned.episodeNumber)
            }
        }
        return alignedEpisodesMap
    }

    private suspend fun bindTorrentToUser(
        user: TorrOptionalUserId,
        mediaId: TorrOptionalMediaId,
        hash: TorrHash
    ) {
        if (user is TorrOptionalUserId.Identified && mediaId is TorrOptionalMediaId.Present) {
            context.logger.info(
                "Привязываем пользователя ${user.userId} к торренту ${hash.value} for mediaId ${mediaId.mediaId.value}"
            )
            context.userMediaBindings.saveBinding(
                userId = user.userId,
                mediaId = mediaId.mediaId.value,
                sourceType = "torrserver",
                sourceId = hash.value
            )
        }
    }
}

private fun isVideoPath(path: TorrFilePath): Boolean =
    path.value.substringAfterLast('.', "").lowercase() in INSPECTOR_VIDEO_EXTENSIONS

private fun buildTorrentFileItems(
    files: List<TorrServerFile>,
    parseResults: Map<String, MappingResult>,
    alignedEpisodesMap: Map<TorrFilePath, List<Int>>,
    mediaId: TorrOptionalMediaId,
    hash: TorrHash
): List<TorrentFileItem> = files.map { file ->
    val isVideo = isVideoPath(TorrFilePath(file.path))
    val match = parseResults[file.path]
    val mappedSeasons = (match as? MappingResult.Success)?.seasons
    val mappedEpisodes = alignedEpisodesMap[TorrFilePath(file.path)] ?: when (match) {
        is MappingResult.Success -> match.episodes
        is MappingResult.Partial -> match.episodes
        is MappingResult.Failed, null -> null
    }
    TorrentFileItem(
        path = file.path,
        size = file.length,
        isVideo = isVideo,
        mappedSeasons = mappedSeasons,
        mappedEpisodes = mappedEpisodes,
        fileIndex = file.id,
        remapAction = if (isVideo && mediaId is TorrOptionalMediaId.Present) {
            RemapTorrentFileCommand(
                mediaId = mediaId.mediaId.value,
                hash = hash.value,
                filePath = file.path,
                season = mappedSeasons?.firstOrNull() ?: 1,
                episode = mappedEpisodes?.firstOrNull() ?: 1,
                fileMeta = RemapFileMeta(fileIndex = file.id, fileSize = file.length)
            )
        } else {
            null
        }
    )
}
