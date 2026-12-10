package org.ensodai.avalonmediacard.plugins.lampac.data.repository

import org.ensodai.avalonmediacard.plugins.lampac.data.network.LampacApiClient
import org.ensodai.avalonmediacard.plugins.lampac.data.network.dto.JacRedTorrentDto
import org.ensodai.avalonmediacard.plugins.lampac.data.network.dto.LampacItemDto
import org.ensodai.avalonmediacard.plugins.lampac.data.network.dto.LampacResponseDto
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacBalancer
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacEpisode
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacSeason
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacSourceDescriptor
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacStreamInfo
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacVoice
import org.ensodai.avalonmediacard.plugins.lampac.domain.repository.LampacRepository

class LampacRepositoryImpl(
    private val apiClient: LampacApiClient
) : LampacRepository {

    override suspend fun isGatewayAvailable(): Boolean = apiClient.ping()

    override suspend fun getAvailableBalancers(
        title: String,
        originalTitle: String?,
        year: Int?,
        tmdbId: Long?,
        imdbId: String?,
        kinopoiskId: Long?,
        isSerial: Boolean,
        isAnime: Boolean,
        originalLanguage: String?
    ): List<LampacBalancer> {
        val dtos = apiClient.getAvailableBalancers(
            title = title,
            originalTitle = originalTitle,
            year = year,
            tmdbId = tmdbId,
            imdbId = imdbId,
            kinopoiskId = kinopoiskId,
            isSerial = isSerial,
            isAnime = isAnime,
            originalLanguage = originalLanguage
        )
        return dtos.filter { it.show }.map { dto ->
            LampacBalancer(id = dto.balanser, name = dto.name, endpointUrl = dto.url)
        }
    }

    override suspend fun getMovieStreams(
        balancer: String,
        title: String,
        originalTitle: String?,
        year: Int?,
        tmdbId: Long?,
        imdbId: String?,
        kinopoiskId: Long?
    ): List<LampacStreamInfo> {
        val responses = apiClient.fetchFromBalancer(
            balancer = balancer,
            title = title,
            originalTitle = originalTitle,
            year = year,
            tmdbId = tmdbId,
            imdbId = imdbId,
            kinopoiskId = kinopoiskId,
            isSerial = false
        )
        return extractMovieStreams(responses, balancer, title, year)
    }

    private suspend fun extractMovieStreams(
        responses: List<LampacResponseDto>,
        balancer: String,
        defaultTitle: String,
        year: Int?
    ): List<LampacStreamInfo> {
        val similarUrl = pickBestSimilarUrl(responses, year)
        if (similarUrl != null) {
            return extractMovieStreams(apiClient.fetchUrl(similarUrl), balancer, defaultTitle, year)
        }

        val results = mutableListOf<LampacStreamInfo>()
        for (resp in responses) {
            collectResponseStream(resp, balancer, defaultTitle, year, results)
            resp.data?.forEach { item ->
                collectItemStream(item, resp, balancer, defaultTitle, year, results)
            }
        }
        return results
    }

    private suspend fun collectResponseStream(
        resp: LampacResponseDto,
        balancer: String,
        defaultTitle: String,
        year: Int?,
        results: MutableList<LampacStreamInfo>
    ) {
        val hasDirectUrl = !resp.url.isNullOrBlank() && resp.method != "call"
        val isPlayable = resp.method == "play" || !resp.stream.isNullOrBlank() || hasDirectUrl
        when {
            isPlayable -> resp.toStreamInfo(balancer, defaultTitle, apiClient)?.let { results.add(it) }
            resp.method == "call" && !resp.url.isNullOrBlank() -> {
                results.addAll(extractMovieStreams(apiClient.fetchUrl(resp.url), balancer, defaultTitle, year))
            }
        }
    }

    private suspend fun collectItemStream(
        item: LampacItemDto,
        parent: LampacResponseDto,
        balancer: String,
        defaultTitle: String,
        year: Int?,
        results: MutableList<LampacStreamInfo>
    ) {
        val isDirectStream = item.method == "play" || !item.stream.isNullOrBlank()
        val isLink = !item.url.isNullOrBlank() && item.method != "link" && item.method != "call"
        when {
            isDirectStream || isLink -> {
                item.toStreamInfo(parent, balancer, defaultTitle, apiClient)?.let { results.add(it) }
            }
            item.method == "call" && !item.url.isNullOrBlank() -> {
                results.addAll(extractMovieStreams(apiClient.fetchUrl(item.url), balancer, defaultTitle, year))
            }
        }
    }

    override suspend fun getSeasons(
        balancer: String,
        title: String,
        originalTitle: String?,
        year: Int?,
        tmdbId: Long?,
        imdbId: String?,
        kinopoiskId: Long?
    ): List<LampacSeason> {
        var responses = apiClient.fetchFromBalancer(
            balancer = balancer,
            title = title,
            originalTitle = originalTitle,
            year = year,
            tmdbId = tmdbId,
            imdbId = imdbId,
            kinopoiskId = kinopoiskId,
            isSerial = true
        )
        if (responses.none { it.type == "season" }) {
            pickBestSimilarUrl(responses, year)?.let { responses = apiClient.fetchUrl(it) }
        }
        val seasonResponse = responses.firstOrNull {
            it.type == "season" || it.data?.any { item -> item.seasonNumber != null } == true
        } ?: return emptyList()

        val voices = seasonResponse.voice.toDomainVoices()
        return seasonResponse.data?.mapNotNull { item ->
            val sNum = item.seasonNumber ?: return@mapNotNull null
            LampacSeason(
                seasonNumber = sNum,
                name = item.title ?: item.name ?: "$sNum сезон",
                url = item.url ?: "",
                voices = voices,
                maxQuality = seasonResponse.maxquality
            )
        } ?: emptyList()
    }

    override suspend fun getEpisodes(
        balancer: String,
        title: String,
        season: Int,
        originalTitle: String?,
        year: Int?,
        tmdbId: Long?,
        imdbId: String?,
        kinopoiskId: Long?,
        translationId: String?
    ): List<LampacEpisode> {
        var responses = apiClient.fetchFromBalancer(
            balancer = balancer,
            title = title,
            originalTitle = originalTitle,
            year = year,
            tmdbId = tmdbId,
            imdbId = imdbId,
            kinopoiskId = kinopoiskId,
            season = season,
            translationId = translationId,
            isSerial = true
        )
        val hasEpisode = responses.any {
            it.type == "episode" || it.data?.any { item -> item.episodeNumber != null } == true
        }
        if (!hasEpisode) {
            pickBestSimilarUrl(responses, year)?.let { url ->
                responses = apiClient.fetchUrl(url, season = season, translationId = translationId)
            }
        }

        val episodeResponse = responses.firstOrNull {
            it.type == "episode" || it.data?.any { item -> item.episodeNumber != null } == true
        } ?: responses.firstOrNull() ?: return emptyList()

        val voices = episodeResponse.voice.toDomainVoices()
        return episodeResponse.data?.mapNotNull { item ->
            mapLampacEpisodeItem(item, season, episodeResponse.translate, voices, apiClient)
        } ?: emptyList()
    }

    override suspend fun resolveStream(descriptor: LampacSourceDescriptor): LampacStreamInfo? =
        getMovieStreams(
            balancer = descriptor.balancer,
            title = descriptor.title ?: "",
            originalTitle = descriptor.originalTitle,
            year = descriptor.year,
            tmdbId = descriptor.tmdbId,
            imdbId = descriptor.imdbId,
            kinopoiskId = descriptor.kinopoiskId
        ).firstOrNull()

    override suspend fun searchTorrents(title: String, year: Int?): List<JacRedTorrentDto> =
        apiClient.searchTorrents(title, year)
}
