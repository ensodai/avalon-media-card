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
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.RemapTorrentFileCommand
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrServerFile
import org.ensodai.avalonmediacard.plugins.torrserver.domain.repository.TorrServerRepository
import kotlin.uuid.Uuid

private val INSPECTOR_VIDEO_EXTENSIONS = setOf("mkv", "mp4", "avi", "mov", "m4v")

class InspectAndMapTorrentUseCase(
    private val context: PluginContext,
    private val torrServerRepository: TorrServerRepository
) {
    suspend fun execute(
        magnetUrl: String,
        title: String,
        mediaId: String?,
        mediaType: EntityType? = null,
        userId: Uuid?,
        torrentFileBytes: ByteArray? = null,
        targetSeason: Int? = null,
        targetEpisode: Int? = null
    ): SourceSelectionResult {
        context.logger.info("Запуск инспектора для $magnetUrl (type: $mediaType, title: $title)")
        val cleanUrl = magnetUrl.substringBefore("&season=").substringBefore("?season=")
        val fileBytes = torrentFileBytes ?: downloadTorrentFileIfNeeded(cleanUrl)
        val hash = torrServerRepository.addTorrent(cleanUrl, fileBytes, userId)
        val files = if (hash != null) torrServerRepository.getFiles(hash, userId).orEmpty() else emptyList()

        return when {
            hash == null -> {
                context.logger.error("InspectAndMapTorrentUseCase: Failed to add torrent to TorrServer", null)
                SourceSelectionResult.Error("Не удалось добавить торрент в TorrServer")
            }
            files.isEmpty() -> {
                context.logger.error("Не удалось получить файлы торрента из TorrServer", null)
                SourceSelectionResult.Error("Не удалось получить список файлов из раздачи")
            }
            mediaType == EntityType.MOVIE -> handleMovieTorrent(hash, files, mediaId, userId)
            else -> handleSeriesTorrent(hash, title, files, mediaId, mediaType, userId, targetSeason, targetEpisode)
        }
    }

    private suspend fun downloadTorrentFileIfNeeded(cleanUrl: String): ByteArray? =
        if (!cleanUrl.startsWith("http")) {
            null
        } else {
            suspendRunCatching {
                val resp = context.httpClient.get(cleanUrl)
                if (resp.status.isSuccess()) resp.body<ByteArray>() else null
            }.getOrElse { e ->
                context.logger.warn("Не удалось скачать .torrent файл из Prowlarr/Jackett: ${e.message}")
                null
            }
        }

    private suspend fun handleMovieTorrent(
        hash: String,
        files: List<TorrServerFile>,
        mediaId: String?,
        userId: Uuid?
    ): SourceSelectionResult {
        context.logger.info("Обработка ТОРРЕНТА ДЛЯ ФИЛЬМА")
        val largestVideoFile = files.filter { isVideoPath(it.path) }.maxByOrNull { it.length }
        return if (largestVideoFile != null) {
            val mapping = context.torrentMappings.saveMapping(
                torrentHash = hash,
                filePath = largestVideoFile.path,
                fileSize = largestVideoFile.length,
                fileIndex = largestVideoFile.id,
                seasons = null,
                episodes = null,
                isAbsolute = false,
                isManual = false,
                mediaId = mediaId
            )
            context.logger.info(
                "Сохранили маппинг фильма в БД: hash=$hash, path=${largestVideoFile.path}, " +
                    "mediaId=${mapping.mediaId}"
            )
            bindTorrentToUser(userId, mediaId, hash)
            SourceSelectionResult.Ready(null, null)
        } else {
            context.logger.error("В торренте фильма не найдено подходящих видеофайлов", null)
            torrServerRepository.dropTorrent(hash, userId)
            SourceSelectionResult.Error("В раздаче не найдено видеофайлов")
        }
    }

    private suspend fun handleSeriesTorrent(
        hash: String,
        title: String,
        files: List<TorrServerFile>,
        mediaId: String?,
        mediaType: EntityType?,
        userId: Uuid?,
        targetSeason: Int?,
        targetEpisode: Int?
    ): SourceSelectionResult {
        val filePaths = files.map { it.path }.filter { it.isNotEmpty() && isVideoPath(it) }
        context.logger.info("Отправляем в парсер ${filePaths.size} видеофайлов сериала")
        val parseResults = EpisodeMatcher().parseBatch(title, filePaths)
        logParseErrorsIfAny(parseResults)

        val successCount = parseResults.values.count { it is MappingResult.Success }
        val alignedEpisodesMap = alignAndPersistSeries(hash, files, parseResults, mediaId, mediaType, userId)

        return if (parseResults.values.any { it is MappingResult.Failed || it is MappingResult.Partial } ||
            successCount == 0
        ) {
            SourceSelectionResult.RequiresManualMapping(
                torrentHash = hash,
                torrentTitle = title,
                files = buildTorrentFileItems(files, parseResults, alignedEpisodesMap, mediaId, hash)
            )
        } else {
            SourceSelectionResult.Ready(targetSeason = targetSeason, targetEpisode = targetEpisode)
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
        hash: String,
        files: List<TorrServerFile>,
        parseResults: Map<String, MappingResult>,
        mediaId: String?,
        mediaType: EntityType?,
        userId: Uuid?
    ): Map<String, List<Int>> {
        val successEntries = parseResults.entries.filter { it.value is MappingResult.Success }
        if (successEntries.isEmpty()) return emptyMap()

        val alignedEpisodesMap = alignSeriesSeasons(mediaId, mediaType, successEntries)
        context.logger.info("Парсинг завершен. Успешных файлов: ${successEntries.size}. Сохраняем в БД.")
        for ((path, result) in successEntries) {
            val sRes = result as MappingResult.Success
            val fileObj = files.find { it.path == path }
            val finalEpisodes = alignedEpisodesMap[path] ?: sRes.episodes
            val mapping = context.torrentMappings.saveMapping(
                torrentHash = hash,
                filePath = path,
                fileSize = fileObj?.length,
                fileIndex = fileObj?.id,
                seasons = sRes.seasons,
                episodes = finalEpisodes,
                isAbsolute = sRes.isAbsolute,
                isManual = false,
                mediaId = mediaId
            )
            context.logger.info(
                "Сохранили маппинг в БД: hash=$hash, path=$path, " +
                    "mediaId=${mapping.mediaId}, episodes=$finalEpisodes"
            )
        }
        bindTorrentToUser(userId, mediaId, hash)
        return alignedEpisodesMap
    }

    private suspend fun alignSeriesSeasons(
        mediaId: String?,
        mediaType: EntityType?,
        successEntries: List<Map.Entry<String, MappingResult>>
    ): Map<String, List<Int>> {
        if (mediaId == null || mediaType == EntityType.MOVIE) return emptyMap()
        val mediaKey = MediaKey(MediaProvider.Tmdb, EntityType.TV, mediaId)
        val alignedEpisodesMap = mutableMapOf<String, List<Int>>()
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
                    filePath = path,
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

    private suspend fun bindTorrentToUser(userId: Uuid?, mediaId: String?, hash: String) {
        if (userId != null && mediaId != null) {
            context.logger.info("Привязываем пользователя $userId к торренту $hash для mediaId $mediaId")
            context.userMediaBindings.saveBinding(
                userId = userId,
                mediaId = mediaId,
                sourceType = "torrserver",
                sourceId = hash
            )
        }
    }
}

private fun isVideoPath(path: String): Boolean =
    path.substringAfterLast('.', "").lowercase() in INSPECTOR_VIDEO_EXTENSIONS

private fun buildTorrentFileItems(
    files: List<TorrServerFile>,
    parseResults: Map<String, MappingResult>,
    alignedEpisodesMap: Map<String, List<Int>>,
    mediaId: String?,
    hash: String
): List<TorrentFileItem> = files.map { file ->
    val isVideo = isVideoPath(file.path)
    val match = parseResults[file.path]
    val mappedSeasons = (match as? MappingResult.Success)?.seasons
    val mappedEpisodes = alignedEpisodesMap[file.path] ?: when (match) {
        is MappingResult.Success -> match.episodes
        is MappingResult.Partial -> match.episodes
        else -> null
    }
    TorrentFileItem(
        path = file.path,
        size = file.length,
        isVideo = isVideo,
        mappedSeasons = mappedSeasons,
        mappedEpisodes = mappedEpisodes,
        fileIndex = file.id,
        remapAction = if (isVideo && mediaId != null) {
            RemapTorrentFileCommand(
                mediaId = mediaId,
                hash = hash,
                filePath = file.path,
                season = mappedSeasons?.firstOrNull() ?: 1,
                episode = mappedEpisodes?.firstOrNull() ?: 1,
                fileIndex = file.id,
                fileSize = file.length
            )
        } else {
            null
        }
    )
}
