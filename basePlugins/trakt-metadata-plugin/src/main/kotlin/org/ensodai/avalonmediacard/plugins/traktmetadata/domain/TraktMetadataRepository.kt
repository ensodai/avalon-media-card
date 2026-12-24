package org.ensodai.avalonmediacard.plugins.traktmetadata.domain

import app.moviebase.trakt.Trakt
import app.moviebase.trakt.model.TraktComment
import app.moviebase.trakt.model.TraktCommentSort
import app.moviebase.trakt.model.TraktIdType
import app.moviebase.trakt.model.TraktSearchType
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.slot.CommentItem

private const val DATE_PREFIX_LENGTH = 10

@JvmInline
private value class TraktClientId(val value: String)

interface TraktMetadataRepository {
    suspend fun getComments(key: MediaKey, page: Int = 1, limit: Int = 10): List<CommentItem>
}

class TraktMetadataRepositoryImpl(
    private val context: PluginContext
) : TraktMetadataRepository {

    private val clientId = TraktClientId("5932b28446d655e166533aba62f6ef730aee104bf7f0021f6ad9d1d12858fe3c")

    private val trakt = Trakt {
        this.clientId = this@TraktMetadataRepositoryImpl.clientId.value
    }

    override suspend fun getComments(key: MediaKey, page: Int, limit: Int): List<CommentItem> =
        suspendRunCatching {
            val tmdbId = key.id
            val searchType = if (key.type == EntityType.MOVIE) TraktSearchType.MOVIE else TraktSearchType.SHOW

            val searchResults = trakt.search.searchIdLookup(
                idType = TraktIdType.TMDB,
                id = tmdbId,
                searchType = searchType
            )
            val result = searchResults.firstOrNull() ?: return@suspendRunCatching emptyList()
            val traktId = result.ids?.trakt?.toString() ?: return@suspendRunCatching emptyList()

            val rawComments = if (key.type == EntityType.MOVIE) {
                trakt.movies.getComments(traktId, sort = TraktCommentSort.LIKES, page = page, limit = limit)
            } else {
                trakt.shows.getComments(traktId, sort = TraktCommentSort.LIKES, page = page, limit = limit)
            }

            rawComments.items.map { it.toCommentItem() }
        }.getOrElse { error ->
            context.logger.error("Failed to fetch comments from Trakt for media ${key.id}", error)
            emptyList()
        }

    private fun TraktComment.toCommentItem(): CommentItem = CommentItem(
        id = id.toString(),
        authorName = displayUserName ?: "Аноним",
        authorAvatarUrl = imagePath,
        commentText = comment,
        likesCount = likes ?: 0,
        isSpoiler = spoiler,
        dateText = createdAt?.toString()?.take(DATE_PREFIX_LENGTH),
        userRating = userStats?.rating
    )
}
