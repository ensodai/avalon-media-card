package org.ensodai.avalonmediacard.feature.library.infrastructure.store

import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.model.UserMovieItem
import org.ensodai.avalonmediacard.database.MediaTable
import org.ensodai.avalonmediacard.database.UserMovieTable
import org.ensodai.avalonmediacard.database.dbWriteQuery
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.Transaction
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.select
import org.slf4j.Logger


internal fun findInternalMediaId(externalId: String): Uuid? =
    MediaTable
        .select(MediaTable.id)
        .where { MediaTable.externalId eq externalId }
        .limit(1)
        .map { it[MediaTable.id].value }
        .singleOrNull()

internal fun resolveMediaProvider(catalogId: String?): MediaProvider =
    when (catalogId?.lowercase()) {
        "tmdb", null, "" -> MediaProvider.Tmdb
        "trakt" -> MediaProvider.Trakt
        "youtube" -> MediaProvider.Youtube
        else -> MediaProvider.Custom(catalogId)
    }

internal fun resolveEntityType(mediaType: String?): EntityType =
    if (mediaType.equals("movie", ignoreCase = true)) EntityType.MOVIE else EntityType.TV

internal fun ResultRow.toMediaKey(forceType: EntityType? = null): MediaKey = MediaKey(
    provider = resolveMediaProvider(this[MediaTable.catalogId]),
    type = forceType ?: resolveEntityType(this[MediaTable.mediaType]),
    id = this[MediaTable.externalId]
)

internal fun ResultRow.toUserMovieItem(): UserMovieItem = UserMovieItem(
    id = this[UserMovieTable.id].value,
    userId = this[UserMovieTable.userId],
    catalogId = this[MediaTable.catalogId],
    mediaId = this[MediaTable.externalId],
    mediaType = this[UserMovieTable.mediaType],
    status = this[UserMovieTable.status],
    userRating = this[UserMovieTable.userRating],
    progressSeconds = this[UserMovieTable.progressSeconds],
    durationSeconds = this[UserMovieTable.durationSeconds],
    inCollection = this[UserMovieTable.inCollection],
    lastWatchedAt = this[UserMovieTable.lastWatchedAt],
    lastSourceProviderId = this[UserMovieTable.lastSourceProviderId],
    lastSourceId = this[UserMovieTable.lastSourceId],
    lastSourcePayload = this[UserMovieTable.lastSourcePayload],
    createdAt = this[UserMovieTable.createdAt],
    updatedAt = this[UserMovieTable.updatedAt]
)

internal suspend inline fun dbWriteBoolean(
    logger: Logger,
    operationName: String,
    crossinline block: suspend Transaction.() -> Boolean
): Boolean = try {
    dbWriteQuery { block() }
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    logger.error("Failed during {}: {}", operationName, e.message, e)
    false
}
