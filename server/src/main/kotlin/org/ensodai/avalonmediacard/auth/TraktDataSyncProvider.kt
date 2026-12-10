@file:Suppress("DEPRECATION")

package org.ensodai.avalonmediacard.auth

import app.moviebase.trakt.Trakt
import app.moviebase.trakt.model.TraktItemIds
import app.moviebase.trakt.model.TraktList
import app.moviebase.trakt.model.TraktListPrivacy
import app.moviebase.trakt.model.TraktSyncItems
import app.moviebase.trakt.model.TraktSyncMovie
import app.moviebase.trakt.model.TraktSyncShow
import app.moviebase.trakt.model.TraktUserSlug
import io.ktor.client.HttpClient
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.sync.SyncAction
import org.ensodai.avalonmediacard.utils.EnvHelper
import org.slf4j.LoggerFactory

/**
 * Провайдер синхронизации данных с Trakt.tv.
 *
 * ВНИМАНИЕ: Временно отключен (убрана аннотация @Single), так как API Trakt
 * работает крайне медленно и приводит к таймаутам.
 */
@Deprecated("Unused Trakt sync stub; disabled and excluded from Koin DI.")
class TraktDataSyncProvider(
    @Suppress("UNUSED_PRIVATE_PROPERTY") private val client: HttpClient
) : ExternalDataSyncProvider, ExternalShowProgressProvider {
    private val logger = LoggerFactory.getLogger(TraktDataSyncProvider::class.java)

    override val serviceName: String = "trakt"

    private val clientId: String
        get() = EnvHelper.getEnv("TRAKT_CLIENT_ID") ?: ""

    private fun traktClient(accessToken: String): Trakt =
        TraktClientSupport.createTrakt(clientId, accessToken)

    override suspend fun syncMediaItem(
        accessToken: String,
        action: SyncAction,
        mediaType: MediaType,
        mediaId: String,
        progressSeconds: Long?,
        durationSeconds: Long?,
        rating: Int?,
        season: Int?,
        episode: Int?
    ): Boolean {
        val tmdbId = mediaId.toIntOrNull()
        if (tmdbId == null) {
            logger.error("Failed to parse mediaId as Int: $mediaId")
            return false
        }
        val trakt = traktClient(accessToken)
        return when (action) {
            SyncAction.WATCH ->
                TraktClientSupport.postMediaPayload(trakt, "sync/history", mediaType, tmdbId, season, episode)
            SyncAction.UNWATCH ->
                TraktClientSupport.postMediaPayload(trakt, "sync/history/remove", mediaType, tmdbId, season, episode)
            SyncAction.COLLECT ->
                TraktClientSupport.postMediaPayload(trakt, "sync/collection", mediaType, tmdbId, season, episode)
            SyncAction.UNCOLLECT ->
                TraktClientSupport.postMediaPayload(trakt, "sync/collection/remove", mediaType, tmdbId, season, episode)
            SyncAction.RATE -> rating?.let {
                TraktClientSupport.postMediaPayload(trakt, "sync/ratings", mediaType, tmdbId, null, null, it)
            } ?: false
            SyncAction.PROGRESS -> syncProgressItem(
                trakt, mediaType, tmdbId, progressSeconds, durationSeconds, season, episode
            )
        }
    }

    private suspend fun syncProgressItem(
        trakt: Trakt,
        mediaType: MediaType,
        tmdbId: Int,
        progressSeconds: Long?,
        durationSeconds: Long?,
        season: Int?,
        episode: Int?
    ): Boolean {
        val progress = progressSeconds ?: 0L
        val duration = durationSeconds ?: 0L
        if (duration <= 0L) {
            logger.warn("Progress sync ignored: duration is 0")
            return false
        }
        val progressPercent = ((progress.toDouble() / duration.toDouble()) * PERCENT_MAX)
            .coerceIn(PERCENT_MIN, PERCENT_MAX)
        return TraktClientSupport.syncProgressScrobble(trakt, mediaType, tmdbId, progressPercent, season, episode)
    }

    override suspend fun fetchUserData(accessToken: String): ExternalUserData = try {
        val trakt = traktClient(accessToken)
        ExternalUserData(
            history = TraktFetchHelper.fetchHistory(trakt),
            ratings = TraktFetchHelper.fetchRatings(trakt),
            watchlist = TraktFetchHelper.fetchWatchlist(trakt),
            collection = TraktFetchHelper.fetchCollection(trakt)
        )
    } catch (e: Exception) {
        logger.error("Failed to fetch Trakt user data", e)
        ExternalUserData(emptyList(), emptyList(), emptyList(), emptyList())
    }

    override suspend fun pushUserData(
        accessToken: String,
        historyItems: List<ExternalHistoryItem>,
        ratingItems: List<ExternalRatingItem>,
        watchlistItems: List<ExternalWatchlistItem>,
        collectionItems: List<ExternalCollectionItem>
    ): Boolean {
        val trakt = traktClient(accessToken)
        return TraktPushHelper.pushHistory(trakt, historyItems) &&
            TraktPushHelper.pushRatings(trakt, ratingItems) &&
            TraktPushHelper.pushWatchlist(trakt, watchlistItems) &&
            TraktPushHelper.pushCollection(trakt, collectionItems)
    }

    override suspend fun getShowWatchedProgress(accessToken: String, showTmdbId: Int): WatchedProgress? = try {
        val nextEp = traktClient(accessToken).shows.getProgress(showTmdbId.toString()).nextEpisode
        val season = nextEp?.season
        val number = nextEp?.number
        if (season != null && number != null) {
            WatchedProgress(season = season, number = number, title = nextEp.title, tmdbId = nextEp.ids?.tmdb)
        } else {
            null
        }
    } catch (e: Exception) {
        logger.error("Failed to get watched progress for show TMDB ID: $showTmdbId from Trakt", e)
        null
    }

    override suspend fun fetchUserLists(accessToken: String): List<ExternalCustomList> = try {
        val trakt = traktClient(accessToken)
        trakt.users.getLists(TraktUserSlug.ME).mapNotNull { traktList ->
            val listId = traktList.ids?.trakt?.toString()
            val slug = traktList.ids?.slug
            val name = traktList.name
            if (listId != null && slug != null && name != null) {
                ExternalCustomList(
                    externalListId = listId,
                    slug = slug,
                    name = name,
                    privacy = traktList.privacy?.name?.lowercase() ?: "private",
                    items = TraktFetchHelper.fetchListItems(trakt, listId, name)
                )
            } else {
                null
            }
        }
    } catch (e: Exception) {
        logger.error("Failed to fetch Trakt user lists", e)
        emptyList()
    }

    override suspend fun createCustomList(
        accessToken: String,
        name: String,
        privacy: String
    ): ExternalCustomList? {
        val listPrivacy = when (privacy.lowercase()) {
            "public" -> TraktListPrivacy.PUBLIC
            "friends" -> TraktListPrivacy.FRIENDS
            else -> TraktListPrivacy.PRIVATE
        }
        val createdList = traktClient(accessToken).users.createList(
            TraktUserSlug.ME,
            TraktList(name = name, privacy = listPrivacy)
        )
        val listId = createdList.ids?.trakt?.toString()
        val slug = createdList.ids?.slug
        return if (listId != null && slug != null) {
            ExternalCustomList(
                externalListId = listId,
                slug = slug,
                name = createdList.name ?: name,
                privacy = createdList.privacy?.name?.lowercase() ?: "private",
                items = emptyList()
            )
        } else {
            null
        }
    }

    override suspend fun addMediaToList(
        accessToken: String,
        externalListId: String,
        mediaType: MediaType,
        tmdbId: Int
    ): Boolean = try {
        val response = traktClient(accessToken).users.addListItems(
            TraktUserSlug.ME,
            externalListId,
            buildListSyncItems(mediaType, tmdbId)
        )
        logger.info(
            "addMediaToList SUCCESS: slug='{}', added={}, notFound={}",
            externalListId,
            response.added,
            response.notFound
        )
        true
    } catch (e: Exception) {
        logger.error("addMediaToList FAILED: slug='$externalListId', tmdbId=$tmdbId, error=${e.message}", e)
        false
    }

    override suspend fun removeMediaFromList(
        accessToken: String,
        externalListId: String,
        mediaType: MediaType,
        tmdbId: Int
    ): Boolean = try {
        traktClient(accessToken).users.removeListItems(
            TraktUserSlug.ME,
            externalListId,
            buildListSyncItems(mediaType, tmdbId)
        )
        true
    } catch (e: Exception) {
        logger.error("Failed to remove media from Trakt list: externalListId=$externalListId, tmdbId=$tmdbId", e)
        false
    }

    private fun buildListSyncItems(mediaType: MediaType, tmdbId: Int): TraktSyncItems = TraktSyncItems(
        movies = if (mediaType == MediaType.MOVIE) listOf(TraktSyncMovie(ids = TraktItemIds(tmdb = tmdbId))) else null,
        shows = if (mediaType == MediaType.TV) listOf(TraktSyncShow(ids = TraktItemIds(tmdb = tmdbId))) else null
    )
}
