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
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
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
class TraktDataSyncProvider : ExternalDataSyncProvider, ExternalShowProgressProvider {
    private val logger = LoggerFactory.getLogger(TraktDataSyncProvider::class.java)

    override val serviceName: String = "trakt"

    private val clientId: String
        get() = EnvHelper.getEnv("TRAKT_CLIENT_ID").orEmpty()

    private fun traktClient(accessToken: String): Trakt =
        TraktClientSupport.createTrakt(clientId, accessToken)

    override suspend fun syncMediaItem(
        accessToken: String,
        action: SyncAction,
        target: SyncMediaTarget,
        progress: SyncProgress,
        rating: Int?
    ): Boolean {
        val tmdbId = target.mediaId.toIntOrNull()
        if (tmdbId == null) {
            logger.error("Failed to parse mediaId as Int: ${target.mediaId}")
            return false
        }
        val trakt = traktClient(accessToken)
        val traktTarget = TraktMediaTarget(target.mediaType, tmdbId, target.season, target.episode)
        return when (action) {
            SyncAction.WATCH ->
                TraktClientSupport.postMediaPayload(trakt, "sync/history", traktTarget)
            SyncAction.UNWATCH ->
                TraktClientSupport.postMediaPayload(trakt, "sync/history/remove", traktTarget)
            SyncAction.COLLECT ->
                TraktClientSupport.postMediaPayload(trakt, "sync/collection", traktTarget)
            SyncAction.UNCOLLECT ->
                TraktClientSupport.postMediaPayload(trakt, "sync/collection/remove", traktTarget)
            SyncAction.RATE -> rating?.let {
                val ratingTarget = TraktMediaTarget(target.mediaType, tmdbId, null, null)
                TraktClientSupport.postMediaPayload(trakt, "sync/ratings", ratingTarget, it)
            } ?: false
            SyncAction.PROGRESS -> syncProgressItem(trakt, traktTarget, progress)
        }
    }

    private suspend fun syncProgressItem(
        trakt: Trakt,
        target: TraktMediaTarget,
        progressState: SyncProgress
    ): Boolean {
        val progress = progressState.progressSeconds ?: 0L
        val duration = progressState.durationSeconds ?: 0L
        if (duration <= 0L) {
            logger.warn("Progress sync ignored: duration is 0")
            return false
        }
        val progressPercent = ((progress.toDouble() / duration.toDouble()) * PERCENT_MAX)
            .coerceIn(PERCENT_MIN, PERCENT_MAX)
        return TraktClientSupport.syncProgressScrobble(
            trakt, target.mediaType, target.tmdbId, progressPercent, target.season, target.episode
        )
    }

    override suspend fun fetchUserData(accessToken: String): ExternalUserData = suspendRunCatching {
        val trakt = traktClient(accessToken)
        ExternalUserData(
            history = TraktFetchHelper.fetchHistory(trakt),
            ratings = TraktFetchHelper.fetchRatings(trakt),
            watchlist = TraktFetchHelper.fetchWatchlist(trakt),
            collection = TraktFetchHelper.fetchCollection(trakt)
        )
    }.getOrElse { e ->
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

    override suspend fun getShowWatchedProgress(accessToken: String, showTmdbId: Int): WatchedProgress? =
        suspendRunCatching {
            val nextEp = traktClient(accessToken).shows.getProgress(showTmdbId.toString()).nextEpisode
            val season = nextEp?.season
            val number = nextEp?.number
            if (season != null && number != null) {
                WatchedProgress(season = season, number = number, title = nextEp.title, tmdbId = nextEp.ids?.tmdb)
            } else {
                null
            }
        }.getOrElse { e ->
            logger.error("Failed to get watched progress for show TMDB ID: $showTmdbId from Trakt", e)
            null
        }

    override suspend fun fetchUserLists(accessToken: String): List<ExternalCustomList> = suspendRunCatching {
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
    }.getOrElse { e ->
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
    ): Boolean = suspendRunCatching {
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
    }.getOrElse { e ->
        logger.error("addMediaToList FAILED: slug='$externalListId', tmdbId=$tmdbId, error=${e.message.orEmpty()}", e)
        false
    }

    override suspend fun removeMediaFromList(
        accessToken: String,
        externalListId: String,
        mediaType: MediaType,
        tmdbId: Int
    ): Boolean = suspendRunCatching {
        traktClient(accessToken).users.removeListItems(
            TraktUserSlug.ME,
            externalListId,
            buildListSyncItems(mediaType, tmdbId)
        )
        true
    }.getOrElse { e ->
        logger.error("Failed to remove media from Trakt list: externalListId=$externalListId, tmdbId=$tmdbId", e)
        false
    }

    private fun buildListSyncItems(mediaType: MediaType, tmdbId: Int): TraktSyncItems = TraktSyncItems(
        movies = if (mediaType == MediaType.MOVIE) listOf(TraktSyncMovie(ids = TraktItemIds(tmdb = tmdbId))) else null,
        shows = if (mediaType == MediaType.TV) listOf(TraktSyncShow(ids = TraktItemIds(tmdb = tmdbId))) else null
    )
}
