@file:Suppress("DEPRECATION")

package org.ensodai.avalonmediacard.auth

import app.moviebase.trakt.Trakt
import app.moviebase.trakt.model.TraktItemIds
import app.moviebase.trakt.model.TraktListItemType
import app.moviebase.trakt.model.TraktListMediaType
import app.moviebase.trakt.model.TraktScrobbleEpisode
import app.moviebase.trakt.model.TraktScrobbleMovie
import app.moviebase.trakt.model.TraktScrobbleRequest
import app.moviebase.trakt.model.TraktScrobbleShow
import app.moviebase.trakt.model.TraktUserSlug
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlin.time.Clock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.encodeToJsonElement
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.slf4j.LoggerFactory

private const val HTTP_OK_MIN = 200
private const val HTTP_OK_MAX = 299
private const val TRAKT_PAGE_SIZE = 1000
internal const val PERCENT_MIN = 0.0

internal data class TraktMediaTarget(
    val mediaType: MediaType,
    val tmdbId: Int,
    val season: Int?,
    val episode: Int?
)
internal const val PERCENT_MAX = 100.0

@Serializable
data class TraktIds(
    val tmdb: Int
)

@Serializable
data class TraktCreateListResponse(
    val name: String,
    val ids: TraktIdsResponse
)

@Serializable
data class TraktIdsResponse(
    val trakt: Int,
    val slug: String
)

@Serializable
data class TraktMovieItem(
    val ids: TraktIds,
    @SerialName("watched_at") val watchedAt: String? = null,
    val rating: Int? = null,
    @SerialName("rated_at") val ratedAt: String? = null
)

@Serializable
data class TraktEpisodeItem(
    val number: Int,
    @SerialName("watched_at") val watchedAt: String? = null,
    val rating: Int? = null,
    @SerialName("rated_at") val ratedAt: String? = null
)

@Serializable
data class TraktSeasonItem(
    val number: Int,
    val episodes: List<TraktEpisodeItem>
)

@Serializable
data class TraktShowItem(
    val ids: TraktIds,
    val rating: Int? = null,
    @SerialName("rated_at") val ratedAt: String? = null,
    val seasons: List<TraktSeasonItem>? = null
)

@Serializable
data class TraktHistoryPayload(
    val movies: List<TraktMovieItem>? = null,
    val shows: List<TraktShowItem>? = null
)

internal object TraktClientSupport {
    private val logger = LoggerFactory.getLogger(TraktClientSupport::class.java)

    fun createTrakt(clientId: String, accessToken: String): Trakt = Trakt {
        this.clientId = clientId
        userAuthentication {
            loadTokens { BearerTokens(accessToken, "") }
        }
    }

    suspend fun postTrakt(trakt: Trakt, path: String, body: JsonElement): Boolean = suspendRunCatching {
        val response = trakt.client.post(path) {
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        val success = response.status.value in HTTP_OK_MIN..HTTP_OK_MAX
        if (!success) {
            logger.error(
                "Trakt API request failed on path {}: Status {}, Body: {}",
                path,
                response.status.value,
                response.bodyAsText()
            )
        }
        success
    }.getOrElse { e ->
        logger.error("Trakt API request exception on path $path", e)
        false
    }

    suspend fun postMediaPayload(
        trakt: Trakt,
        path: String,
        target: TraktMediaTarget,
        ratingValue: Int? = null
    ): Boolean {
        val payload = if (target.mediaType == MediaType.MOVIE) {
            TraktHistoryPayload(movies = listOf(TraktMovieItem(ids = TraktIds(target.tmdbId), rating = ratingValue)))
        } else {
            val seasons = if (target.season != null && target.episode != null) {
                listOf(
                    TraktSeasonItem(
                        number = target.season,
                        episodes = listOf(TraktEpisodeItem(number = target.episode))
                    )
                )
            } else {
                null
            }
            TraktHistoryPayload(
                shows = listOf(TraktShowItem(ids = TraktIds(target.tmdbId), rating = ratingValue, seasons = seasons))
            )
        }
        return postTrakt(trakt, path, Json.encodeToJsonElement(payload))
    }

    suspend fun syncProgressScrobble(
        trakt: Trakt,
        mediaType: MediaType,
        tmdbId: Int,
        progressPercent: Double,
        season: Int?,
        episode: Int?
    ): Boolean {
        val progressVal = progressPercent.toFloat()
        val request = when {
            mediaType == MediaType.MOVIE -> TraktScrobbleRequest(
                movie = TraktScrobbleMovie(ids = TraktItemIds(tmdb = tmdbId)),
                progress = progressVal
            )
            season != null && episode != null -> TraktScrobbleRequest(
                show = TraktScrobbleShow(ids = TraktItemIds(tmdb = tmdbId)),
                episode = TraktScrobbleEpisode(season = season, number = episode),
                progress = progressVal
            )
            else -> return false
        }
        return suspendRunCatching {
            trakt.scrobble.pauseWatching(request)
            true
        }.getOrElse { e ->
            logger.error("Failed to sync progress via scrobble API", e)
            false
        }
    }
}

internal object TraktFetchHelper {
    private val logger = LoggerFactory.getLogger(TraktFetchHelper::class.java)

    suspend fun fetchHistory(trakt: Trakt): List<ExternalHistoryItem> {
        val movies = catching("fetchHistoryMovies") {
            trakt.users.getHistory(
                TraktUserSlug.ME, TraktListMediaType.MOVIES, null, null, null, null, 1, TRAKT_PAGE_SIZE
            ).mapNotNull { item ->
                val tmdbId = item.movie?.ids?.tmdb ?: return@mapNotNull null
                ExternalHistoryItem(tmdbId, MediaType.MOVIE, item.watchedAt ?: Clock.System.now())
            }
        }
        val episodes = catching("fetchHistoryEpisodes") {
            trakt.users.getHistory(
                TraktUserSlug.ME, TraktListMediaType.EPISODES, null, null, null, null, 1, TRAKT_PAGE_SIZE
            ).mapNotNull { item ->
                val showTmdbId = item.show?.ids?.tmdb ?: return@mapNotNull null
                val ep = item.episode ?: return@mapNotNull null
                ExternalHistoryItem(
                    showTmdbId,
                    MediaType.TV,
                    item.watchedAt ?: Clock.System.now(),
                    ep.season,
                    ep.number
                )
            }
        }
        return movies + episodes
    }

    suspend fun fetchRatings(trakt: Trakt): List<ExternalRatingItem> {
        val movies = catching("fetchRatingMovies") {
            trakt.users.getRatingsMovies(TraktUserSlug.ME, null, 1, TRAKT_PAGE_SIZE, null).mapNotNull { item ->
                val tmdbId = item.movie?.ids?.tmdb ?: return@mapNotNull null
                ExternalRatingItem(tmdbId, MediaType.MOVIE, item.rating, item.ratedAt ?: Clock.System.now())
            }
        }
        val shows = catching("fetchRatingShows") {
            trakt.users.getRatingsShows(TraktUserSlug.ME, null, 1, TRAKT_PAGE_SIZE, null).mapNotNull { item ->
                val tmdbId = item.show?.ids?.tmdb ?: return@mapNotNull null
                ExternalRatingItem(tmdbId, MediaType.TV, item.rating, item.ratedAt ?: Clock.System.now())
            }
        }
        return movies + shows
    }

    suspend fun fetchWatchlist(trakt: Trakt): List<ExternalWatchlistItem> {
        val movies = catching("fetchWatchlistMovies") {
            trakt.users.getWatchlistMovies(TraktUserSlug.ME, 1, TRAKT_PAGE_SIZE, null).mapNotNull { item ->
                val tmdbId = item.movie?.ids?.tmdb ?: return@mapNotNull null
                ExternalWatchlistItem(tmdbId, MediaType.MOVIE, item.listedAt ?: Clock.System.now())
            }
        }
        val shows = catching("fetchWatchlistShows") {
            trakt.users.getWatchlistShows(TraktUserSlug.ME, 1, TRAKT_PAGE_SIZE, null).mapNotNull { item ->
                val tmdbId = item.show?.ids?.tmdb ?: return@mapNotNull null
                ExternalWatchlistItem(tmdbId, MediaType.TV, item.listedAt ?: Clock.System.now())
            }
        }
        return movies + shows
    }

    suspend fun fetchCollection(trakt: Trakt): List<ExternalCollectionItem> {
        val movies = catching("fetchCollectionMovies") {
            trakt.users.getCollectionMovies(TraktUserSlug.ME).mapNotNull { item ->
                val tmdbId = item.movie?.ids?.tmdb ?: return@mapNotNull null
                ExternalCollectionItem(tmdbId, MediaType.MOVIE, item.collectedAt ?: Clock.System.now())
            }
        }
        val shows = catching("fetchCollectionShows") {
            trakt.users.getCollectionShows(TraktUserSlug.ME).flatMap { item ->
                val showTmdbId = item.show?.ids?.tmdb ?: return@flatMap emptyList()
                val collectedAt = item.lastCollectedAt ?: Clock.System.now()
                item.seasons.flatMap { season ->
                    season.episodes?.map { ep ->
                        ExternalCollectionItem(showTmdbId, MediaType.TV, collectedAt, season.number, ep.number)
                    }.orEmpty()
                }
            }
        }
        return movies + shows
    }

    suspend fun fetchListItems(trakt: Trakt, listId: String, name: String): List<ExternalCustomListItem> =
        catching("fetchListItems($name)") {
            trakt.users.getListItems(TraktUserSlug.ME, listId).mapNotNull { item ->
                val pair = when (item.type) {
                    TraktListItemType.MOVIE ->
                        item.movie?.let { m -> m.ids?.tmdb?.let { id -> (id to MediaType.MOVIE) to m.title } }
                    TraktListItemType.SHOW ->
                        item.show?.let { s -> s.ids?.tmdb?.let { id -> (id to MediaType.TV) to s.title } }
                    TraktListItemType.SEASON,
                    TraktListItemType.EPISODE,
                    TraktListItemType.PERSON,
                    null -> null
                } ?: return@mapNotNull null
                ExternalCustomListItem(
                    tmdbId = pair.first.first,
                    mediaType = pair.first.second,
                    title = pair.second,
                    rank = item.rank,
                    listedAt = item.listedAt
                )
            }
        }

    private suspend inline fun <T> catching(opName: String, crossinline block: suspend () -> List<T>): List<T> =
        suspendRunCatching { block() }.getOrElse { e ->
            logger.error("Trakt API request error in {}", opName, e)
            emptyList()
        }
}

internal object TraktPushHelper {
    suspend fun pushHistory(trakt: Trakt, items: List<ExternalHistoryItem>): Boolean {
        if (items.isEmpty()) return true
        val movies = items.filter { it.mediaType == MediaType.MOVIE }.map {
            TraktMovieItem(ids = TraktIds(it.tmdbId), watchedAt = it.watchedAt.toString())
        }
        val shows = items.filter { it.mediaType == MediaType.TV }.groupBy { it.tmdbId }.map { (showTmdbId, eps) ->
            val seasons = eps
                .mapNotNull { item ->
                    val season = item.season ?: return@mapNotNull null
                    val episode = item.episode ?: return@mapNotNull null
                    season to TraktEpisodeItem(episode, item.watchedAt.toString())
                }
                .groupBy(keySelector = { it.first }, valueTransform = { it.second })
                .map { (seasonNum, seasonEps) ->
                    TraktSeasonItem(number = seasonNum, episodes = seasonEps)
                }
            TraktShowItem(ids = TraktIds(showTmdbId), seasons = seasons.takeIf { it.isNotEmpty() })
        }
        val payload = TraktHistoryPayload(movies.takeIf { it.isNotEmpty() }, shows.takeIf { it.isNotEmpty() })
        return TraktClientSupport.postTrakt(trakt, "sync/history", Json.encodeToJsonElement(payload))
    }

    suspend fun pushRatings(trakt: Trakt, items: List<ExternalRatingItem>): Boolean {
        if (items.isEmpty()) return true
        val movies = items.filter { it.mediaType == MediaType.MOVIE }.map {
            TraktMovieItem(ids = TraktIds(it.tmdbId), rating = it.rating, ratedAt = it.ratedAt.toString())
        }
        val showsList = items.filter { it.mediaType == MediaType.TV && it.season == null }.map {
            TraktShowItem(ids = TraktIds(it.tmdbId), rating = it.rating, ratedAt = it.ratedAt.toString())
        }
        val showsWithEpisodes = items
            .filter { it.mediaType == MediaType.TV && it.season != null && it.episode != null }
            .groupBy { it.tmdbId }
            .map { (showTmdbId, eps) ->
                val seasons = eps
                    .mapNotNull { item ->
                        val season = item.season ?: return@mapNotNull null
                        val episode = item.episode ?: return@mapNotNull null
                        season to TraktEpisodeItem(episode, rating = item.rating, ratedAt = item.ratedAt.toString())
                    }
                    .groupBy(keySelector = { it.first }, valueTransform = { it.second })
                    .map { (seasonNum, seasonEps) ->
                        TraktSeasonItem(number = seasonNum, episodes = seasonEps)
                    }
                TraktShowItem(ids = TraktIds(showTmdbId), seasons = seasons)
            }
        val payload = TraktHistoryPayload(
            movies = movies.takeIf { it.isNotEmpty() },
            shows = (showsList + showsWithEpisodes).takeIf { it.isNotEmpty() }
        )
        return TraktClientSupport.postTrakt(trakt, "sync/ratings", Json.encodeToJsonElement(payload))
    }

    suspend fun pushWatchlist(trakt: Trakt, items: List<ExternalWatchlistItem>): Boolean {
        if (items.isEmpty()) return true
        val movies = items.filter { it.mediaType == MediaType.MOVIE }.map { TraktMovieItem(TraktIds(it.tmdbId)) }
        val shows = items.filter { it.mediaType == MediaType.TV }.map { TraktShowItem(TraktIds(it.tmdbId)) }
        val payload = TraktHistoryPayload(movies.takeIf { it.isNotEmpty() }, shows.takeIf { it.isNotEmpty() })
        return TraktClientSupport.postTrakt(trakt, "sync/watchlist", Json.encodeToJsonElement(payload))
    }

    suspend fun pushCollection(trakt: Trakt, items: List<ExternalCollectionItem>): Boolean {
        if (items.isEmpty()) return true
        val movies = items.filter { it.mediaType == MediaType.MOVIE }.map {
            TraktMovieItem(ids = TraktIds(it.tmdbId), watchedAt = it.addedAt.toString())
        }
        val shows = items.filter { it.mediaType == MediaType.TV }.groupBy { it.tmdbId }.map { (showTmdbId, eps) ->
            val seasons = eps
                .mapNotNull { item ->
                    val season = item.season ?: return@mapNotNull null
                    val episode = item.episode ?: return@mapNotNull null
                    season to TraktEpisodeItem(episode, item.addedAt.toString())
                }
                .groupBy(keySelector = { it.first }, valueTransform = { it.second })
                .map { (seasonNum, seasonEps) ->
                    TraktSeasonItem(number = seasonNum, episodes = seasonEps)
                }
            TraktShowItem(ids = TraktIds(showTmdbId), seasons = seasons.takeIf { it.isNotEmpty() })
        }
        val payload = TraktHistoryPayload(movies.takeIf { it.isNotEmpty() }, shows.takeIf { it.isNotEmpty() })
        return TraktClientSupport.postTrakt(trakt, "sync/collection", Json.encodeToJsonElement(payload))
    }
}
