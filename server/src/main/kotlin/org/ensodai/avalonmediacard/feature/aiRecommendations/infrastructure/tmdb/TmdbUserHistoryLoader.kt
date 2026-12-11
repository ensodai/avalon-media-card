package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.tmdb

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.database.MediaTable
import org.ensodai.avalonmediacard.database.UserMovieTable
import org.ensodai.avalonmediacard.database.UserShowProgressTable
import org.ensodai.avalonmediacard.database.dbReadQuery
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.extractTmdbNumericId
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.select
import org.koin.core.annotation.Single

internal data class UserMediaMeta(
    val rating: Int?,
    val watchedAtEpochMs: Long?
)

internal data class UserWatchedExclusions(
    val movieIds: Set<Int>,
    val tvIds: Set<Int>
)

@Single
class TmdbUserHistoryLoader {

    internal suspend fun loadUserWatchedExclusions(userId: Uuid): UserWatchedExclusions = dbReadQuery {
        val excludedStatuses = listOf(MediaStatus.COMPLETED, MediaStatus.WATCHING, MediaStatus.DROPPED)
        val userMediaRows = (UserMovieTable innerJoin MediaTable)
            .select(MediaTable.externalId, UserMovieTable.mediaType)
            .where {
                (UserMovieTable.userId eq userId) and
                    (UserMovieTable.status inList excludedStatuses)
            }
            .toList()

        val movieIds = mutableSetOf<Int>()
        val tvIds = mutableSetOf<Int>()
        for (row in userMediaRows) {
            val numericId = extractTmdbNumericId(row[MediaTable.externalId])
            if (numericId != null) {
                when (row[UserMovieTable.mediaType]) {
                    MediaType.MOVIE -> movieIds.add(numericId)
                    MediaType.TV -> tvIds.add(numericId)
                }
            }
        }

        val progressTvIds = UserShowProgressTable
            .select(UserShowProgressTable.showTmdbId)
            .where { UserShowProgressTable.userId eq userId }
            .map { it[UserShowProgressTable.showTmdbId] }

        tvIds.addAll(progressTvIds)
        UserWatchedExclusions(movieIds = movieIds, tvIds = tvIds)
    }

    internal suspend fun loadUserMediaMeta(userId: Uuid): Map<Int, UserMediaMeta> = dbReadQuery {
        (UserMovieTable innerJoin MediaTable)
            .select(MediaTable.externalId, UserMovieTable.userRating, UserMovieTable.lastWatchedAt)
            .where { UserMovieTable.userId eq userId }
            .mapNotNull { row ->
                val id = extractTmdbNumericId(row[MediaTable.externalId]) ?: return@mapNotNull null
                id to UserMediaMeta(
                    rating = row[UserMovieTable.userRating],
                    watchedAtEpochMs = row[UserMovieTable.lastWatchedAt].toEpochMilliseconds()
                )
            }
            .toMap()
    }
}
