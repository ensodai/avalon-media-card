package org.ensodai.avalonmediacard.feature.stats.infrastructure

import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeParseException
import kotlin.time.Instant
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.database.MediaEpisodeTable
import org.ensodai.avalonmediacard.database.MediaEpisodeTranslationTable
import org.ensodai.avalonmediacard.database.MediaSeasonTable
import org.ensodai.avalonmediacard.database.MediaTable
import org.ensodai.avalonmediacard.database.UserEpisodeTable
import org.ensodai.avalonmediacard.database.UserMovieTable
import org.ensodai.avalonmediacard.database.dbReadQuery
import org.ensodai.avalonmediacard.feature.stats.domain.OptionalUserRating
import org.ensodai.avalonmediacard.feature.stats.domain.UserEpisodeStatSnapshot
import org.ensodai.avalonmediacard.feature.stats.domain.UserMovieStatSnapshot
import org.ensodai.avalonmediacard.feature.stats.domain.WatchActivityEvent
import org.ensodai.avalonmediacard.feature.stats.domain.WatchedCriteria
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.jdbc.select
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory


/**
 * Репозиторий чтения пользовательских фактов просмотра и оценок для статистики.
 * Содержит только запросы на чтение ([dbReadQuery]) без агрегирующей бизнес-логики.
 */
@Single
class UserStatsRepository {

    private val logger = LoggerFactory.getLogger(UserStatsRepository::class.java)

    internal suspend fun getUserMovieSnapshots(userId: Uuid): List<UserMovieStatSnapshot> = dbReadQuery {
        UserMovieTable
            .select(
                UserMovieTable.mediaId,
                UserMovieTable.mediaType,
                UserMovieTable.status,
                UserMovieTable.progressSeconds,
                UserMovieTable.durationSeconds,
                UserMovieTable.userRating
            )
            .where { UserMovieTable.userId eq userId }
            .map { row ->
                UserMovieStatSnapshot(
                    mediaId = row[UserMovieTable.mediaId].value,
                    mediaType = row[UserMovieTable.mediaType],
                    status = row[UserMovieTable.status],
                    progressSeconds = row[UserMovieTable.progressSeconds],
                    durationSeconds = row[UserMovieTable.durationSeconds],
                    userRating = row[UserMovieTable.userRating].toOptionalUserRating()
                )
            }
    }

    internal suspend fun getUserEpisodeSnapshots(userId: Uuid): List<UserEpisodeStatSnapshot> = dbReadQuery {
        (UserEpisodeTable innerJoin MediaEpisodeTable innerJoin MediaSeasonTable)
            .select(
                MediaSeasonTable.mediaId,
                UserEpisodeTable.isWatched,
                UserEpisodeTable.progressSeconds,
                UserEpisodeTable.durationSeconds,
                UserEpisodeTable.userRating
            )
            .where { UserEpisodeTable.userId eq userId }
            .map { row ->
                UserEpisodeStatSnapshot(
                    showMediaId = row[MediaSeasonTable.mediaId].value,
                    isWatched = row[UserEpisodeTable.isWatched],
                    progressSeconds = row[UserEpisodeTable.progressSeconds],
                    durationSeconds = row[UserEpisodeTable.durationSeconds],
                    userRating = row[UserEpisodeTable.userRating].toOptionalUserRating()
                )
            }
    }

    /**
     * Возвращает идентификаторы всех просмотренных медиа (фильмов и сериалов) по единому [WatchedCriteria].
     */
    suspend fun getWatchedMediaIds(userId: Uuid): Set<Uuid> = dbReadQuery {
        val movieMediaIds = UserMovieTable
            .select(UserMovieTable.mediaId)
            .where { (UserMovieTable.userId eq userId) and WatchedCriteria.isWatchedUserMovieSql() }
            .map { it[UserMovieTable.mediaId].value }
            .toSet()

        val showMediaIds = (UserEpisodeTable innerJoin MediaEpisodeTable innerJoin MediaSeasonTable)
            .select(MediaSeasonTable.mediaId)
            .where { (UserEpisodeTable.userId eq userId) and (UserEpisodeTable.isWatched eq true) }
            .withDistinct(true)
            .map { it[MediaSeasonTable.mediaId].value }
            .toSet()

        movieMediaIds + showMediaIds
    }

    internal suspend fun getWatchActivitySince(
        userId: Uuid,
        startInstant: Instant
    ): List<WatchActivityEvent> = dbReadQuery {
        queryMovieWatchActivitySince(userId, startInstant) +
            queryEpisodeWatchActivitySince(userId, startInstant)
    }

    private fun queryMovieWatchActivitySince(userId: Uuid, startInstant: Instant): List<WatchActivityEvent> =
        UserMovieTable
            .select(
                UserMovieTable.lastWatchedAt,
                UserMovieTable.status,
                UserMovieTable.progressSeconds,
                UserMovieTable.durationSeconds,
                UserMovieTable.userRating
            )
            .where {
                (UserMovieTable.userId eq userId) and
                    (UserMovieTable.mediaType eq MediaType.MOVIE) and
                    (UserMovieTable.lastWatchedAt greaterEq startInstant) and
                    WatchedCriteria.isWatchedUserMovieSql()
            }
            .map { row ->
                WatchActivityEvent(
                    watchedAt = row[UserMovieTable.lastWatchedAt],
                    watchedSeconds = WatchedCriteria.effectiveMovieDurationSeconds(
                        status = row[UserMovieTable.status],
                        durationSeconds = row[UserMovieTable.durationSeconds],
                        progressSeconds = row[UserMovieTable.progressSeconds]
                    ),
                    userRating = row[UserMovieTable.userRating].toOptionalUserRating()
                )
            }

    private fun queryEpisodeWatchActivitySince(userId: Uuid, startInstant: Instant): List<WatchActivityEvent> =
        UserEpisodeTable
            .select(
                UserEpisodeTable.lastWatchedAt,
                UserEpisodeTable.isWatched,
                UserEpisodeTable.progressSeconds,
                UserEpisodeTable.durationSeconds,
                UserEpisodeTable.userRating
            )
            .where {
                (UserEpisodeTable.userId eq userId) and
                    (UserEpisodeTable.lastWatchedAt greaterEq startInstant) and
                    WatchedCriteria.isWatchedUserEpisodeSql()
            }
            .map { row ->
                WatchActivityEvent(
                    watchedAt = row[UserEpisodeTable.lastWatchedAt],
                    watchedSeconds = WatchedCriteria.effectiveEpisodeDurationSeconds(
                        isWatched = row[UserEpisodeTable.isWatched],
                        durationSeconds = row[UserEpisodeTable.durationSeconds],
                        progressSeconds = row[UserEpisodeTable.progressSeconds]
                    ),
                    userRating = row[UserEpisodeTable.userRating].toOptionalUserRating()
                )
            }

    suspend fun getDayActivityRaw(userId: Uuid, date: String, locale: String): List<DayActivityRawItem> = dbReadQuery {
        val localDate = parseUtcDate(date) ?: return@dbReadQuery emptyList()
        val startInstant = Instant.fromEpochMilliseconds(
            localDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        val endInstant = Instant.fromEpochMilliseconds(
            localDate.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )

        val movies = queryDayMovies(userId, startInstant, endInstant)
        val episodes = queryDayEpisodes(userId, startInstant, endInstant, locale)
        (movies + episodes).sortedByDescending { it.lastWatchedAt }
    }

    private fun queryDayMovies(
        userId: Uuid,
        startInstant: Instant,
        endInstant: Instant
    ): List<DayActivityRawItem> = (UserMovieTable innerJoin MediaTable)
        .select(
            MediaTable.catalogId,
            MediaTable.externalId,
            MediaTable.mediaType,
            UserMovieTable.status,
            UserMovieTable.progressSeconds,
            UserMovieTable.durationSeconds,
            UserMovieTable.userRating,
            UserMovieTable.lastWatchedAt
        )
        .where {
            (UserMovieTable.userId eq userId) and
                (UserMovieTable.mediaType eq MediaType.MOVIE) and
                (UserMovieTable.lastWatchedAt greaterEq startInstant) and
                (UserMovieTable.lastWatchedAt less endInstant) and
                WatchedCriteria.isWatchedUserMovieSql()
        }
        .map { row ->
            val duration = row[UserMovieTable.durationSeconds]
            val progress = row[UserMovieTable.progressSeconds]
            val status = row[UserMovieTable.status]
            val isCompleted = status == MediaStatus.COMPLETED
            DayActivityRawItem(
                catalogId = row[MediaTable.catalogId],
                externalId = row[MediaTable.externalId],
                mediaType = row[MediaTable.mediaType],
                isEpisode = false,
                seasonNumber = null,
                episodeNumber = null,
                episodeName = null,
                watchedSeconds = WatchedCriteria.effectiveMovieDurationSeconds(status, duration, progress),
                durationSeconds = duration,
                isCompleted = isCompleted,
                userRating = row[UserMovieTable.userRating],
                lastWatchedAt = row[UserMovieTable.lastWatchedAt]
            )
        }

    private fun queryDayEpisodes(
        userId: Uuid,
        startInstant: Instant,
        endInstant: Instant,
        locale: String
    ): List<DayActivityRawItem> {
        val rows = (UserEpisodeTable innerJoin MediaEpisodeTable innerJoin MediaSeasonTable innerJoin MediaTable)
            .select(
                MediaTable.catalogId,
                MediaTable.externalId,
                MediaTable.mediaType,
                MediaSeasonTable.seasonNumber,
                MediaEpisodeTable.id,
                MediaEpisodeTable.episodeNumber,
                UserEpisodeTable.isWatched,
                UserEpisodeTable.progressSeconds,
                UserEpisodeTable.durationSeconds,
                UserEpisodeTable.userRating,
                UserEpisodeTable.lastWatchedAt
            )
            .where {
                (UserEpisodeTable.userId eq userId) and
                    (UserEpisodeTable.lastWatchedAt greaterEq startInstant) and
                    (UserEpisodeTable.lastWatchedAt less endInstant) and
                    WatchedCriteria.isWatchedUserEpisodeSql()
            }
            .toList()

        if (rows.isEmpty()) return emptyList()
        val episodeNames = queryEpisodeNames(rows.map { it[MediaEpisodeTable.id].value }.distinct(), locale)
        return rows.map { row -> toEpisodeDayActivityItem(row, episodeNames) }
    }

    private fun queryEpisodeNames(episodeIds: List<Uuid>, locale: String): Map<Uuid, String> =
        MediaEpisodeTranslationTable
            .select(MediaEpisodeTranslationTable.episodeId, MediaEpisodeTranslationTable.name)
            .where {
                (MediaEpisodeTranslationTable.episodeId inList episodeIds) and
                    (MediaEpisodeTranslationTable.language eq locale)
            }
            .mapNotNull { row ->
                row[MediaEpisodeTranslationTable.name]?.let { name ->
                    row[MediaEpisodeTranslationTable.episodeId].value to name
                }
            }
            .toMap()

    private fun parseUtcDate(date: String): LocalDate? = try {
        LocalDate.parse(date)
    } catch (e: DateTimeParseException) {
        logger.debug("Invalid activity date format '{}': {}", date, e.message)
        null
    }
}

private fun toEpisodeDayActivityItem(
    row: ResultRow,
    episodeNames: Map<Uuid, String>
): DayActivityRawItem {
    val isWatched = row[UserEpisodeTable.isWatched]
    val duration = row[UserEpisodeTable.durationSeconds]
    val progress = row[UserEpisodeTable.progressSeconds]
    val epId = row[MediaEpisodeTable.id].value
    return DayActivityRawItem(
        catalogId = row[MediaTable.catalogId],
        externalId = row[MediaTable.externalId],
        mediaType = row[MediaTable.mediaType],
        isEpisode = true,
        seasonNumber = row[MediaSeasonTable.seasonNumber],
        episodeNumber = row[MediaEpisodeTable.episodeNumber],
        episodeName = episodeNames[epId],
        watchedSeconds = WatchedCriteria.effectiveEpisodeDurationSeconds(isWatched, duration, progress),
        durationSeconds = duration,
        isCompleted = isWatched,
        userRating = row[UserEpisodeTable.userRating],
        lastWatchedAt = row[UserEpisodeTable.lastWatchedAt]
    )
}

private fun Int?.toOptionalUserRating(): OptionalUserRating =
    if (this != null) OptionalUserRating.Rated(this) else OptionalUserRating.Unrated

data class DayActivityRawItem(
    val catalogId: String?,
    val externalId: String,
    val mediaType: String,
    val isEpisode: Boolean,
    val seasonNumber: Int?,
    val episodeNumber: Int?,
    val episodeName: String?,
    val watchedSeconds: Long,
    val durationSeconds: Long,
    val isCompleted: Boolean,
    val userRating: Int?,
    val lastWatchedAt: Instant
)
