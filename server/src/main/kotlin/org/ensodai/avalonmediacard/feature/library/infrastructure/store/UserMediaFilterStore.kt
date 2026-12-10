package org.ensodai.avalonmediacard.feature.library.infrastructure.store

import kotlin.time.Instant
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.UserMediaFilter
import org.ensodai.avalonmediacard.database.MediaCountryTable
import org.ensodai.avalonmediacard.database.MediaEpisodeTable
import org.ensodai.avalonmediacard.database.MediaGenreTable
import org.ensodai.avalonmediacard.database.MediaSeasonTable
import org.ensodai.avalonmediacard.database.MediaTable
import org.ensodai.avalonmediacard.database.UserEpisodeTable
import org.ensodai.avalonmediacard.database.UserMovieTable
import org.ensodai.avalonmediacard.database.dbReadQuery
import org.ensodai.avalonmediacard.feature.stats.domain.WatchedCriteria
import org.jetbrains.exposed.v1.core.ColumnSet
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.jdbc.select


/**
 * Хранилище выборки и фильтрации медиаключей библиотеки пользователя (`ByType`, `ByStatus`, `ByRating`,
 * `ByGenre`, `ByCountry`, `ByDecade`). Все запросы выполняются на пуле чтения [dbReadQuery].
 */
internal class UserMediaFilterStore {

    private data class TimestampedMediaKey(
        val key: MediaKey,
        val lastWatchedAt: Instant,
        val externalId: String
    )

    suspend fun getUserMediaKeys(userId: Uuid, filter: UserMediaFilter): List<MediaKey> = dbReadQuery {
        when (filter) {
            is UserMediaFilter.ByType -> queryDirectKeys(
                (UserMovieTable.userId eq userId) and (UserMovieTable.mediaType eq filter.mediaType)
            )
            is UserMediaFilter.ByStatus -> queryDirectKeys(
                (UserMovieTable.userId eq userId) and
                    (UserMovieTable.mediaType eq filter.mediaType) and
                    (UserMovieTable.status eq filter.status)
            )
            is UserMediaFilter.ByRating -> queryByRating(userId, filter.rating)
            is UserMediaFilter.ByGenre -> queryWatchedPair(
                movieColumns = UserMovieTable innerJoin MediaTable innerJoin MediaGenreTable,
                movieWhere = (UserMovieTable.userId eq userId) and
                    (MediaGenreTable.genreId eq filter.genreId.value) and
                    WatchedCriteria.isWatchedUserMovieSql(),
                showColumns = UserEpisodeTable innerJoin MediaEpisodeTable innerJoin
                    MediaSeasonTable innerJoin MediaTable innerJoin MediaGenreTable,
                showWhere = (UserEpisodeTable.userId eq userId) and
                    (UserEpisodeTable.isWatched eq true) and
                    (MediaGenreTable.genreId eq filter.genreId.value)
            )
            is UserMediaFilter.ByCountry -> {
                val targetCode = filter.countryCode.value.trim().uppercase()
                queryWatchedPair(
                    movieColumns = UserMovieTable innerJoin MediaTable innerJoin MediaCountryTable,
                    movieWhere = (UserMovieTable.userId eq userId) and
                        (MediaCountryTable.countryCode eq targetCode) and
                        WatchedCriteria.isWatchedUserMovieSql(),
                    showColumns = UserEpisodeTable innerJoin MediaEpisodeTable innerJoin
                        MediaSeasonTable innerJoin MediaTable innerJoin MediaCountryTable,
                    showWhere = (UserEpisodeTable.userId eq userId) and
                        (UserEpisodeTable.isWatched eq true) and
                        (MediaCountryTable.countryCode eq targetCode)
                )
            }
            is UserMediaFilter.ByDecade -> queryByDecade(userId, filter.decadeKey)
        }
    }

    private fun queryDirectKeys(condition: Op<Boolean>): List<MediaKey> =
        (UserMovieTable innerJoin MediaTable)
            .select(MediaTable.externalId, MediaTable.mediaType, MediaTable.catalogId, UserMovieTable.lastWatchedAt)
            .where { condition }
            .orderBy(UserMovieTable.lastWatchedAt to SortOrder.DESC)
            .map { row -> row.toMediaKey() }

    private fun queryByRating(userId: Uuid, rating: Int): List<MediaKey> = queryWatchedPair(
        movieColumns = UserMovieTable innerJoin MediaTable,
        movieWhere = (UserMovieTable.userId eq userId) and (UserMovieTable.userRating eq rating),
        showColumns = UserEpisodeTable innerJoin MediaEpisodeTable innerJoin MediaSeasonTable innerJoin MediaTable,
        showWhere = (UserEpisodeTable.userId eq userId) and (UserEpisodeTable.userRating eq rating)
    )

    private fun queryByDecade(userId: Uuid, decadeKey: String): List<MediaKey> {
        val decadeCondition = buildDecadeCondition(decadeKey)
        return queryWatchedPair(
            movieColumns = UserMovieTable innerJoin MediaTable,
            movieWhere = (UserMovieTable.userId eq userId) and
                decadeCondition and
                WatchedCriteria.isWatchedUserMovieSql(),
            showColumns = UserEpisodeTable innerJoin MediaEpisodeTable innerJoin MediaSeasonTable innerJoin MediaTable,
            showWhere = (UserEpisodeTable.userId eq userId) and
                (UserEpisodeTable.isWatched eq true) and
                decadeCondition
        )
    }

    private fun queryWatchedPair(
        movieColumns: ColumnSet,
        movieWhere: Op<Boolean>,
        showColumns: ColumnSet,
        showWhere: Op<Boolean>
    ): List<MediaKey> {
        val movies = movieColumns
            .select(MediaTable.externalId, MediaTable.mediaType, MediaTable.catalogId, UserMovieTable.lastWatchedAt)
            .where { movieWhere }
            .map(::toTimestampedMovie)

        val shows = showColumns
            .select(MediaTable.externalId, MediaTable.mediaType, MediaTable.catalogId, UserEpisodeTable.lastWatchedAt)
            .where { showWhere }
            .map(::toTimestampedShow)

        return (movies + shows)
            .distinctBy { it.externalId }
            .sortedByDescending { it.lastWatchedAt }
            .map { it.key }
    }

    private fun toTimestampedMovie(row: ResultRow): TimestampedMediaKey = TimestampedMediaKey(
        key = row.toMediaKey(),
        lastWatchedAt = row[UserMovieTable.lastWatchedAt],
        externalId = row[MediaTable.externalId]
    )

    private fun toTimestampedShow(row: ResultRow): TimestampedMediaKey = TimestampedMediaKey(
        key = row.toMediaKey(forceType = EntityType.TV),
        lastWatchedAt = row[UserEpisodeTable.lastWatchedAt],
        externalId = row[MediaTable.externalId]
    )

    private companion object {
        const val PRE_1970_CUTOFF = 1970
        const val RECENT_DECADE_START = 2020
        const val DECADE_STEP = 10
        const val DECADE_OFFSET = 9

        val LEGACY_DECADE_RANGES: Map<String, IntRange> = mapOf(
            "70-е" to 1970..1979,
            "70s" to 1970..1979,
            "80-е" to 1980..1989,
            "80s" to 1980..1989,
            "90-е" to 1990..1999,
            "90s" to 1990..1999,
            "00-е" to 2000..2009,
            "00s" to 2000..2009,
            "10-е" to 2010..2019,
            "10s" to 2010..2019
        )
    }

    private fun buildDecadeCondition(decadeKey: String): Op<Boolean> {
        val numericYear = decadeKey.toIntOrNull()
        return if (numericYear != null) {
            numericDecadeCondition(numericYear)
        } else {
            legacyDecadeCondition(decadeKey)
        }
    }

    private fun numericDecadeCondition(year: Int): Op<Boolean> = when {
        year == 0 || year < PRE_1970_CUTOFF ->
            MediaTable.releaseYear.isNotNull() and (MediaTable.releaseYear less PRE_1970_CUTOFF)
        year >= RECENT_DECADE_START ->
            MediaTable.releaseYear.isNotNull() and (MediaTable.releaseYear greaterEq RECENT_DECADE_START)
        else -> {
            val decadeStart = (year / DECADE_STEP) * DECADE_STEP
            yearRangeCondition(decadeStart..(decadeStart + DECADE_OFFSET))
        }
    }

    private fun legacyDecadeCondition(decadeKey: String): Op<Boolean> {
        val range = LEGACY_DECADE_RANGES[decadeKey]
        return when {
            range != null -> yearRangeCondition(range)
            decadeKey == "<70" ->
                MediaTable.releaseYear.isNotNull() and (MediaTable.releaseYear less PRE_1970_CUTOFF)
            decadeKey == "20-е" || decadeKey == "20s" ->
                MediaTable.releaseYear.isNotNull() and (MediaTable.releaseYear greaterEq RECENT_DECADE_START)
            else -> Op.TRUE
        }
    }

    private fun yearRangeCondition(range: IntRange): Op<Boolean> =
        MediaTable.releaseYear.isNotNull() and
            (MediaTable.releaseYear greaterEq range.first) and
            (MediaTable.releaseYear lessEq range.last)
}
