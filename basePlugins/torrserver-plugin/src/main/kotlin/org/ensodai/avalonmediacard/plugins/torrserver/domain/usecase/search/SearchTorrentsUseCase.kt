package org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.search

import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.parsers.TitleParser
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.JackettResult
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.OpenTorrentInspectorCommand
import org.ensodai.avalonmediacard.plugins.torrserver.domain.repository.SearchRepository
import kotlin.uuid.Uuid

private const val MIN_TORRENT_SEEDERS = 3
private const val BYTES_PER_KIB = 1024L
private const val BYTES_PER_MIB = BYTES_PER_KIB * BYTES_PER_KIB
private const val MIN_TV_SIZE_MIB = 300L
private const val MIN_MOVIE_SIZE_BYTES = BYTES_PER_KIB * BYTES_PER_KIB * BYTES_PER_KIB

class SearchTorrentsUseCase(
    private val context: PluginContext,
    private val searchRepository: SearchRepository
) {

    suspend fun execute(
        key: MediaKey,
        season: Int?,
        episode: Int?,
        userId: Uuid?
    ): List<MediaStream> {
        context.logger.info("[TorrServerPlugin] Запуск поиска торрентов для key=$key")

        val isTv = key.type == EntityType.TV
        val metadata = context.catalog.getMediaDetails(key)
        val year = metadata.releaseDate?.split("-")?.firstOrNull().orEmpty()
        val searchTitle = metadata.originalTitle ?: metadata.title
        val query = if (isTv) searchTitle else "$searchTitle $year".trim()
        context.logger.info("ИЩЕМ по запросу: \"$query\"")

        val allResults = collectProviderResults(userId, query)
        val minSizeBytes = if (isTv) MIN_TV_SIZE_MIB * BYTES_PER_MIB else MIN_MOVIE_SIZE_BYTES

        return allResults
            .asSequence()
            .filter { it.seeders >= MIN_TORRENT_SEEDERS && it.size > minSizeBytes }
            .filter { result -> matchesMovieYear(result.title, isTv, year) }
            .map { result -> toMediaStream(result, key, isTv, season, episode) }
            .filter { it.url.isNotEmpty() }
            .sortedByDescending { it.seeders ?: 0 }
            .toList()
    }

    private suspend fun collectProviderResults(userId: Uuid?, query: String): List<JackettResult> = buildList {
        context.integrationManager.getProwlarrSettings(userId)?.let { settings ->
            context.logger.info("Поиск торрентов через Prowlarr (${settings.source}): ${settings.url}")
            addAll(searchRepository.searchProwlarr(settings.url, settings.apiKey, query))
        }
        context.integrationManager.getJackettSettings(userId)?.let { settings ->
            context.logger.info("Поиск торрентов через Jackett (${settings.source}): ${settings.url}")
            addAll(searchRepository.searchJackett(settings.url, settings.apiKey, query))
        }
    }
}

private fun matchesMovieYear(title: String, isTv: Boolean, year: String): Boolean {
    val y = if (!isTv && year.isNotEmpty()) year.toIntOrNull() else null
    return y == null ||
        title.contains(year) ||
        title.contains((y - 1).toString()) ||
        title.contains((y + 1).toString())
}

private fun toMediaStream(
    result: JackettResult,
    key: MediaKey,
    isTv: Boolean,
    season: Int?,
    episode: Int?
): MediaStream {
    val rawUrl = result.magnetUri ?: result.link.orEmpty()
    val appendSeasonParams = rawUrl.isNotEmpty() && isTv && season != null && episode != null
    val url = if (appendSeasonParams) {
        val separator = if (rawUrl.contains("?")) "&" else "?"
        "$rawUrl${separator}season=$season&episode=$episode"
    } else {
        rawUrl
    }
    val streamType = if (url.startsWith("magnet:")) StreamType.Magnet else StreamType.Torrent
    val title = result.title

    return MediaStream(
        id = url,
        title = title,
        url = url,
        type = streamType,
        quality = TitleParser.parseQuality(title),
        format = TitleParser.parseFormat(title),
        videoCodec = TitleParser.parseCodec(title),
        audioCodec = TitleParser.parseAudio(title),
        isHdr = TitleParser.parseIsHdr(title),
        sizeBytes = result.size,
        sourceName = result.tracker ?: "Jackett",
        seeders = result.seeders,
        leechers = result.peers,
        clickAction = OpenTorrentInspectorCommand(
            url = url,
            title = title,
            mediaId = key.id,
            mediaType = key.type
        )
    )
}
