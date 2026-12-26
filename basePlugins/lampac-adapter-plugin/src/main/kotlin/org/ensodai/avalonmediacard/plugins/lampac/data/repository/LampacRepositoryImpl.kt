package org.ensodai.avalonmediacard.plugins.lampac.data.repository

import org.ensodai.avalonmediacard.plugins.lampac.data.network.LampacApiClient
import org.ensodai.avalonmediacard.plugins.lampac.data.network.LampacBalancerFetchRequest
import org.ensodai.avalonmediacard.plugins.lampac.data.network.LampacBalancerListRequest
import org.ensodai.avalonmediacard.plugins.lampac.data.network.LampacRequestIds
import org.ensodai.avalonmediacard.plugins.lampac.data.network.LampacRequestMedia
import org.ensodai.avalonmediacard.plugins.lampac.data.network.dto.JacRedTorrentDto
import org.ensodai.avalonmediacard.plugins.lampac.data.network.dto.LampacItemDto
import org.ensodai.avalonmediacard.plugins.lampac.data.network.dto.LampacResponseDto
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacBalancer
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacBalancerId
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacEpisode
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacOptionalImdbId
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacOptionalInt
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacOptionalLanguage
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacOptionalLong
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacOptionalText
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacOptionalTranslationId
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacSeason
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacSourceDescriptor
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacStreamInfo
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacStreamInfoLookup
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacText
import org.ensodai.avalonmediacard.plugins.lampac.domain.model.LampacUrl
import org.ensodai.avalonmediacard.plugins.lampac.domain.repository.LampacBalancerQuery
import org.ensodai.avalonmediacard.plugins.lampac.domain.repository.LampacEpisodeQuery
import org.ensodai.avalonmediacard.plugins.lampac.domain.repository.LampacMediaLookupIds
import org.ensodai.avalonmediacard.plugins.lampac.domain.repository.LampacMediaLookupTitles
import org.ensodai.avalonmediacard.plugins.lampac.domain.repository.LampacRepository
import org.ensodai.avalonmediacard.plugins.lampac.domain.repository.LampacStreamQuery
import org.ensodai.avalonmediacard.plugins.lampac.domain.repository.LampacTorrentQuery

class LampacRepositoryImpl(
    private val apiClient: LampacApiClient
) : LampacRepository {

    override suspend fun isGatewayAvailable(): Boolean = apiClient.ping()

    override suspend fun getAvailableBalancers(query: LampacBalancerQuery): List<LampacBalancer> {
        val dtos = apiClient.getAvailableBalancers(
            LampacBalancerListRequest(
                media = query.titles.toRequestMedia(query.ids, isSerial = query.isSerial),
                isAnime = query.isAnime,
                originalLanguage = (query.originalLanguage as? LampacOptionalLanguage.Present)?.language?.value
            )
        )
        return dtos.filter { it.show }.map { dto ->
            LampacBalancer(
                id = LampacBalancerId(dto.balanser),
                name = LampacText(dto.name),
                endpointUrl = LampacUrl(dto.url)
            )
        }
    }

    override suspend fun getMovieStreams(query: LampacStreamQuery): List<LampacStreamInfo> {
        val responses = apiClient.fetchFromBalancer(
            LampacBalancerFetchRequest(
                balancer = query.balancer.value,
                media = query.titles.toRequestMedia(query.ids, isSerial = false)
            )
        )
        val year = (query.titles.year as? LampacOptionalInt.Present)?.value
        return extractMovieStreams(responses, query.balancer.value, query.titles.title.value, year)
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
        val callUrl = resp.url
        when {
            isPlayable -> resp.toStreamInfo(balancer, defaultTitle, apiClient)?.let { results.add(it) }
            resp.method == "call" && !callUrl.isNullOrBlank() -> {
                results.addAll(extractMovieStreams(apiClient.fetchUrl(callUrl), balancer, defaultTitle, year))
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
        val callUrl = item.url
        when {
            isDirectStream || isLink -> {
                item.toStreamInfo(parent, balancer, defaultTitle, apiClient)?.let { results.add(it) }
            }
            item.method == "call" && !callUrl.isNullOrBlank() -> {
                results.addAll(extractMovieStreams(apiClient.fetchUrl(callUrl), balancer, defaultTitle, year))
            }
        }
    }

    override suspend fun getSeasons(query: LampacStreamQuery): List<LampacSeason> {
        var responses = apiClient.fetchFromBalancer(
            LampacBalancerFetchRequest(
                balancer = query.balancer.value,
                media = query.titles.toRequestMedia(query.ids, isSerial = true)
            )
        )
        val year = (query.titles.year as? LampacOptionalInt.Present)?.value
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
                name = LampacText(item.title ?: item.name ?: "$sNum сезон"),
                url = LampacUrl(item.url.orEmpty()),
                voices = voices,
                maxQuality = seasonResponse.maxquality.toOptionalLampacText()
            )
        }.orEmpty()
    }

    override suspend fun getEpisodes(query: LampacEpisodeQuery): List<LampacEpisode> {
        val translationId = (query.translationId as? LampacOptionalTranslationId.Present)?.translationId?.value
        var responses = apiClient.fetchFromBalancer(
            LampacBalancerFetchRequest(
                balancer = query.balancer.value,
                media = query.titles.toRequestMedia(query.ids, isSerial = true),
                season = query.season,
                translationId = translationId
            )
        )
        val year = (query.titles.year as? LampacOptionalInt.Present)?.value
        val hasEpisode = responses.any {
            it.type == "episode" || it.data?.any { item -> item.episodeNumber != null } == true
        }
        if (!hasEpisode) {
            pickBestSimilarUrl(responses, year)?.let { url ->
                responses = apiClient.fetchUrl(url, season = query.season, translationId = translationId)
            }
        }

        val episodeResponse = responses.firstOrNull {
            it.type == "episode" || it.data?.any { item -> item.episodeNumber != null } == true
        } ?: responses.firstOrNull() ?: return emptyList()

        val voices = episodeResponse.voice.toDomainVoices()
        return episodeResponse.data?.mapNotNull { item ->
            mapLampacEpisodeItem(item, query.season, episodeResponse.translate, voices, apiClient)
        }.orEmpty()
    }

    override suspend fun resolveStream(descriptor: LampacSourceDescriptor): LampacStreamInfoLookup {
        val title = (descriptor.titles.title as? LampacOptionalText.Present)?.text ?: LampacText("")
        val stream = getMovieStreams(
            LampacStreamQuery(
                balancer = descriptor.balancer,
                titles = LampacMediaLookupTitles(
                    title = title,
                    originalTitle = descriptor.titles.originalTitle,
                    year = descriptor.titles.year
                ),
                ids = LampacMediaLookupIds(
                    tmdbId = descriptor.ids.tmdbId,
                    imdbId = descriptor.ids.imdbId,
                    kinopoiskId = descriptor.ids.kinopoiskId
                )
            )
        ).firstOrNull()
        return if (stream != null) LampacStreamInfoLookup.Found(stream) else LampacStreamInfoLookup.Missing
    }

    override suspend fun searchTorrents(query: LampacTorrentQuery): List<JacRedTorrentDto> =
        apiClient.searchTorrents(
            title = query.title.value,
            year = (query.year as? LampacOptionalInt.Present)?.value
        )
}

private fun LampacMediaLookupTitles.toRequestMedia(
    ids: LampacMediaLookupIds,
    isSerial: Boolean
): LampacRequestMedia = LampacRequestMedia(
    title = title.value,
    originalTitle = (originalTitle as? LampacOptionalText.Present)?.text?.value,
    year = (year as? LampacOptionalInt.Present)?.value,
    ids = LampacRequestIds(
        tmdbId = (ids.tmdbId as? LampacOptionalLong.Present)?.value,
        imdbId = (ids.imdbId as? LampacOptionalImdbId.Present)?.imdbId?.value,
        kinopoiskId = (ids.kinopoiskId as? LampacOptionalLong.Present)?.value
    ),
    isSerial = isSerial
)
