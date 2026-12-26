package org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.search

import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.parsers.TitleParser
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.plugins.torrserver.data.network.dto.JackettResult
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrApiKey
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalInt
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalUserId
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrQuery
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrText
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrUrl
import org.ensodai.avalonmediacard.plugins.torrserver.domain.repository.SearchRepository
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.OpenTorrentInspectorCommand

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
        season: TorrOptionalInt,
        episode: TorrOptionalInt,
        user: TorrOptionalUserId
    ): List<MediaStream> {
        context.logger.info("[TorrServerPlugin] Запуск поиска торрентов для key=$key")

        val isTv = key.type == EntityType.TV
        val metadata = context.catalog.getMediaDetails(key)
        val year = TorrText(metadata.releaseDate?.split("-")?.firstOrNull().orEmpty())
        val searchTitle = metadata.originalTitle ?: metadata.title
        val query = TorrQuery(if (isTv) searchTitle else "$searchTitle ${year.value}".trim())
        context.logger.info("ИЩЕМ по запросу: \"${query.value}\"")

        val allResults = collectProviderResults(user, query)
        val minSizeBytes = if (isTv) MIN_TV_SIZE_MIB * BYTES_PER_MIB else MIN_MOVIE_SIZE_BYTES

        return allResults
            .asSequence()
            .filter { it.seeders >= MIN_TORRENT_SEEDERS && it.size > minSizeBytes }
            .filter { result -> matchesMovieYear(TorrText(result.title), isTv, year) }
            .map { result -> toMediaStream(result, key, isTv, season, episode) }
            .filter { it.url.isNotEmpty() }
            .sortedByDescending { it.seeders ?: 0 }
            .toList()
    }

    private suspend fun collectProviderResults(
        user: TorrOptionalUserId,
        query: TorrQuery
    ): List<JackettResult> = buildList {
        val rawUserId = (user as? TorrOptionalUserId.Identified)?.userId
        context.integrationManager.getProwlarrSettings(rawUserId)?.let { settings ->
            context.logger.info("Поиск торрентов через Prowlarr (${settings.source}): ${settings.url}")
            addAll(searchRepository.searchProwlarr(TorrUrl(settings.url), TorrApiKey(settings.apiKey), query))
        }
        context.integrationManager.getJackettSettings(rawUserId)?.let { settings ->
            context.logger.info("Поиск торрентов через Jackett (${settings.source}): ${settings.url}")
            addAll(searchRepository.searchJackett(TorrUrl(settings.url), TorrApiKey(settings.apiKey), query))
        }
    }
}

private fun matchesMovieYear(title: TorrText, isTv: Boolean, year: TorrText): Boolean {
    val parsedYear = if (!isTv && year.value.isNotEmpty()) year.value.toIntOrNull() else null
    return parsedYear == null ||
        title.value.contains(year.value) ||
        title.value.contains((parsedYear - 1).toString()) ||
        title.value.contains((parsedYear + 1).toString())
}

private fun toMediaStream(
    result: JackettResult,
    key: MediaKey,
    isTv: Boolean,
    season: TorrOptionalInt,
    episode: TorrOptionalInt
): MediaStream {
    val rawUrl = result.magnetUri ?: result.link.orEmpty()
    val appendSeasonParams = rawUrl.isNotEmpty() &&
        isTv &&
        season is TorrOptionalInt.Present &&
        episode is TorrOptionalInt.Present
    val url = if (appendSeasonParams) {
        val separator = if (rawUrl.contains("?")) "&" else "?"
        "$rawUrl${separator}season=${season.value}&episode=${episode.value}"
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
