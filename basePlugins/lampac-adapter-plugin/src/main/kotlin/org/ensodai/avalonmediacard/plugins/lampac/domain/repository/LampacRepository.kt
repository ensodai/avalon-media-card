package org.ensodai.avalonmediacard.plugins.lampac.domain.repository

import org.ensodai.avalonmediacard.plugins.lampac.data.network.dto.JacRedTorrentDto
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

data class LampacMediaLookupIds(
    val tmdbId: LampacOptionalLong,
    val imdbId: LampacOptionalImdbId,
    val kinopoiskId: LampacOptionalLong
)

data class LampacMediaLookupTitles(
    val title: LampacText,
    val originalTitle: LampacOptionalText,
    val year: LampacOptionalInt
)

data class LampacBalancerQuery(
    val titles: LampacMediaLookupTitles,
    val ids: LampacMediaLookupIds,
    val isSerial: Boolean,
    val isAnime: Boolean,
    val originalLanguage: LampacOptionalLanguage
)

data class LampacStreamQuery(
    val balancer: LampacBalancerId,
    val titles: LampacMediaLookupTitles,
    val ids: LampacMediaLookupIds
)

data class LampacEpisodeQuery(
    val balancer: LampacBalancerId,
    val titles: LampacMediaLookupTitles,
    val ids: LampacMediaLookupIds,
    val season: Int,
    val translationId: LampacOptionalTranslationId
)

data class LampacTorrentQuery(
    val title: LampacText,
    val year: LampacOptionalInt
)

/**
 * Domain repository contract for interacting with the Lampac gateway.
 */
interface LampacRepository {

    suspend fun isGatewayAvailable(): Boolean

    suspend fun getAvailableBalancers(query: LampacBalancerQuery): List<LampacBalancer>

    suspend fun getMovieStreams(query: LampacStreamQuery): List<LampacStreamInfo>

    suspend fun getSeasons(query: LampacStreamQuery): List<LampacSeason>

    suspend fun getEpisodes(query: LampacEpisodeQuery): List<LampacEpisode>

    suspend fun resolveStream(descriptor: LampacSourceDescriptor): LampacStreamInfoLookup

    suspend fun searchTorrents(query: LampacTorrentQuery): List<JacRedTorrentDto>
}
