package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.tmdb

import io.ktor.client.request.parameter
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.TMDB_BASE_URL
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.TmdbApi
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbCreditsResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbGenreResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbPageResultResponse

@Serializable
data class TmdbAiSearchMovieItem(
    val id: Int,
    val title: String? = null,
    @SerialName("original_title") val originalTitle: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("original_language") val originalLanguage: String? = null,
    @SerialName("vote_count") val voteCount: Int = 0
)

@Serializable
data class TmdbAiSearchTvItem(
    val id: Int,
    val name: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("original_language") val originalLanguage: String? = null,
    @SerialName("vote_count") val voteCount: Int = 0
)

@Serializable
data class TmdbAiCollectionRef(
    val id: Int,
    val name: String? = null
)

@Serializable
data class TmdbAiAlternativeTitle(
    val title: String? = null
)

@Serializable
data class TmdbAiMovieAlternativeTitles(
    val titles: List<TmdbAiAlternativeTitle> = emptyList(),
    val results: List<TmdbAiAlternativeTitle> = emptyList()
)

@Serializable
data class TmdbAiKeywordEntry(
    val id: Int,
    val name: String
)

@Serializable
data class TmdbAiKeywordsWrapper(
    val keywords: List<TmdbAiKeywordEntry> = emptyList(),
    val results: List<TmdbAiKeywordEntry> = emptyList()
)

@Serializable
data class TmdbAiMovieGroundingDetail(
    val id: Int,
    val title: String? = null,
    @SerialName("original_title") val originalTitle: String? = null,
    val overview: String? = null,
    val tagline: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("vote_average") val voteAverage: Double = 0.0,
    @SerialName("vote_count") val voteCount: Int = 0,
    @SerialName("original_language") val originalLanguage: String? = null,
    @SerialName("origin_country") val originCountry: List<String> = emptyList(),
    val genres: List<TmdbGenreResponse> = emptyList(),
    @SerialName("belongs_to_collection") val belongsToCollection: TmdbAiCollectionRef? = null,
    @SerialName("alternative_titles") val alternativeTitles: TmdbAiMovieAlternativeTitles? = null,
    val credits: TmdbCreditsResponse? = null,
    val keywords: TmdbAiKeywordsWrapper? = null
)

@Serializable
data class TmdbAiCreator(
    val id: Int = 0,
    val name: String = ""
)

@Serializable
data class TmdbAiTvGroundingDetail(
    val id: Int,
    val name: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    val overview: String? = null,
    val tagline: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("vote_average") val voteAverage: Double = 0.0,
    @SerialName("vote_count") val voteCount: Int = 0,
    @SerialName("original_language") val originalLanguage: String? = null,
    @SerialName("origin_country") val originCountry: List<String> = emptyList(),
    val genres: List<TmdbGenreResponse> = emptyList(),
    val status: String? = null,
    @SerialName("number_of_seasons") val numberOfSeasons: Int? = null,
    @SerialName("number_of_episodes") val numberOfEpisodes: Int? = null,
    @SerialName("created_by") val createdBy: List<TmdbAiCreator> = emptyList(),
    @SerialName("alternative_titles") val alternativeTitles: TmdbAiMovieAlternativeTitles? = null,
    val credits: TmdbCreditsResponse? = null,
    val keywords: TmdbAiKeywordsWrapper? = null
)

@Serializable
data class TmdbAiPersonSearchItem(
    val id: Int,
    val name: String = "",
    @SerialName("known_for_department") val knownForDepartment: String? = null
)

@Serializable
data class TmdbAiPersonCreditItem(
    val id: Int,
    @SerialName("media_type") val mediaType: String? = null,
    val title: String? = null,
    val name: String? = null,
    @SerialName("original_title") val originalTitle: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    val job: String? = null
)

@Serializable
data class TmdbAiPersonCombinedCredits(
    val crew: List<TmdbAiPersonCreditItem> = emptyList()
)

suspend fun TmdbApi.searchMovieForAi(query: String, language: String = "ru"): List<TmdbAiSearchMovieItem> {
    val page = getOptionalTmdb<TmdbPageResultResponse<TmdbAiSearchMovieItem>>("$TMDB_BASE_URL/search/movie") {
        parameter("query", query)
        parameter("include_adult", false)
        parameter("page", 1)
        parameter("language", language)
    }
    return page?.results ?: emptyList()
}

suspend fun TmdbApi.searchTvForAi(query: String, language: String = "ru"): List<TmdbAiSearchTvItem> {
    val page = getOptionalTmdb<TmdbPageResultResponse<TmdbAiSearchTvItem>>("$TMDB_BASE_URL/search/tv") {
        parameter("query", query)
        parameter("include_adult", false)
        parameter("page", 1)
        parameter("language", language)
    }
    return page?.results ?: emptyList()
}

suspend fun TmdbApi.getMovieGroundingDetail(tmdbId: Int, language: String = "ru"): TmdbAiMovieGroundingDetail? {
    return getOptionalTmdb<TmdbAiMovieGroundingDetail>("$TMDB_BASE_URL/movie/$tmdbId") {
        parameter("append_to_response", "credits,keywords,alternative_titles")
        parameter("language", language)
    }
}

suspend fun TmdbApi.getTvGroundingDetail(tmdbId: Int, language: String = "ru"): TmdbAiTvGroundingDetail? {
    return getOptionalTmdb<TmdbAiTvGroundingDetail>("$TMDB_BASE_URL/tv/$tmdbId") {
        parameter("append_to_response", "credits,keywords,alternative_titles")
        parameter("language", language)
    }
}

suspend fun TmdbApi.searchPersonForAi(query: String): List<TmdbAiPersonSearchItem> {
    val page = getOptionalTmdb<TmdbPageResultResponse<TmdbAiPersonSearchItem>>("$TMDB_BASE_URL/search/person") {
        parameter("query", query)
        parameter("include_adult", false)
        parameter("page", 1)
    }
    return page?.results ?: emptyList()
}

suspend fun TmdbApi.getPersonCombinedCreditsForAi(personId: Int): TmdbAiPersonCombinedCredits? {
    return getOptionalTmdb<TmdbAiPersonCombinedCredits>("$TMDB_BASE_URL/person/$personId/combined_credits") {
        parameter("language", "en-US")
    }
}
