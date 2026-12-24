package org.ensodai.avalonmediacard.feature.library.infrastructure.store

import kotlin.time.Clock
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.auth.WatchedProgress
import org.ensodai.avalonmediacard.contract.model.UserEpisodeItem
import org.ensodai.avalonmediacard.database.MediaEpisodeTable
import org.ensodai.avalonmediacard.database.MediaSeasonTable
import org.ensodai.avalonmediacard.database.MediaTable
import org.ensodai.avalonmediacard.database.UserEpisodeTable
import org.ensodai.avalonmediacard.database.UserShowProgressTable
import org.ensodai.avalonmediacard.database.dbReadQuery
import org.ensodai.avalonmediacard.database.dbWriteQuery
import org.ensodai.avalonmediacard.feature.library.infrastructure.CachedShowProgress
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.slf4j.LoggerFactory


/**
 * Хранилище прогресса просмотра серий и кешированного next-to-watch прогресса сериалов.
 */
internal class UserEpisodeProgressStore(
    private val notifyChanged: suspend () -> Unit
) {
    private val logger = LoggerFactory.getLogger(UserEpisodeProgressStore::class.java)

    suspend fun getUserEpisodes(userId: Uuid, mediaId: String): List<UserEpisodeItem> = dbReadQuery {
        val internalMediaId = findInternalMediaId(mediaId) ?: return@dbReadQuery emptyList()

        (UserEpisodeTable innerJoin MediaEpisodeTable innerJoin MediaSeasonTable)
            .selectAll()
            .where { (UserEpisodeTable.userId eq userId) and (MediaSeasonTable.mediaId eq internalMediaId) }
            .orderBy(MediaSeasonTable.seasonNumber to SortOrder.ASC, MediaEpisodeTable.episodeNumber to SortOrder.ASC)
            .map { row -> toUserEpisodeItem(row, mediaId) }
    }

    suspend fun updateUserEpisode(item: UserEpisodeItem): Boolean {
        val updated = dbWriteBoolean(logger, "updateUserEpisode(${item.mediaId})") {
            val internalMediaId = ensureShowMediaId(item)
            val seasonId = ensureSeasonId(internalMediaId, item.season)
            val episodeId = ensureEpisodeId(seasonId, item.episode)

            val exists = UserEpisodeTable.selectAll()
                .where { (UserEpisodeTable.userId eq item.userId) and (UserEpisodeTable.episodeId eq episodeId) }
                .any()

            if (exists) {
                updateExistingEpisodeRow(item, episodeId)
            } else {
                insertNewEpisodeRow(item, episodeId)
            }
            true
        }
        if (updated) {
            notifyChanged()
        }
        return updated
    }

    suspend fun getCachedShowWatchedProgress(userId: Uuid, showTmdbId: Int): CachedShowProgress? = dbReadQuery {
        UserShowProgressTable.selectAll()
            .where { (UserShowProgressTable.userId eq userId) and (UserShowProgressTable.showTmdbId eq showTmdbId) }
            .map {
                CachedShowProgress(
                    progress = WatchedProgress(
                        season = it[UserShowProgressTable.nextSeason],
                        number = it[UserShowProgressTable.nextEpisode],
                        title = it[UserShowProgressTable.title],
                        tmdbId = it[UserShowProgressTable.nextEpisodeTmdbId]
                    ),
                    updatedAt = it[UserShowProgressTable.updatedAt]
                )
            }
            .singleOrNull()
    }

    suspend fun saveCachedShowWatchedProgress(
        userId: Uuid,
        showTmdbId: Int,
        progress: WatchedProgress?
    ) {
        dbWriteQuery<Unit> {
            if (progress == null) {
                UserShowProgressTable.deleteWhere {
                    (UserShowProgressTable.userId eq userId) and (UserShowProgressTable.showTmdbId eq showTmdbId)
                }
            } else {
                upsertShowProgressRow(userId, showTmdbId, progress)
            }
        }
        notifyChanged()
    }

    private fun ensureShowMediaId(item: UserEpisodeItem): Uuid =
        findInternalMediaId(item.mediaId) ?: MediaTable.insert {
            it[id] = Uuid.random()
            it[catalogId] = item.catalogId.ifEmpty { DEFAULT_CATALOG_ID }
            it[externalId] = item.mediaId
            it[mediaType] = TV_MEDIA_TYPE
        }[MediaTable.id].value

    private fun ensureSeasonId(internalMediaId: Uuid, seasonNumber: Int): Uuid =
        MediaSeasonTable.selectAll()
            .where { (MediaSeasonTable.mediaId eq internalMediaId) and (MediaSeasonTable.seasonNumber eq seasonNumber) }
            .limit(1)
            .map { it[MediaSeasonTable.id].value }
            .singleOrNull() ?: MediaSeasonTable.insert {
                it[id] = Uuid.random()
                it[this.mediaId] = internalMediaId
                it[this.seasonNumber] = seasonNumber
            }[MediaSeasonTable.id].value

    private fun ensureEpisodeId(seasonId: Uuid, episodeNumber: Int): Uuid =
        MediaEpisodeTable.selectAll()
            .where { (MediaEpisodeTable.seasonId eq seasonId) and (MediaEpisodeTable.episodeNumber eq episodeNumber) }
            .limit(1)
            .map { it[MediaEpisodeTable.id].value }
            .singleOrNull() ?: MediaEpisodeTable.insert {
                it[id] = Uuid.random()
                it[this.seasonId] = seasonId
                it[this.episodeNumber] = episodeNumber
            }[MediaEpisodeTable.id].value

    private fun updateExistingEpisodeRow(item: UserEpisodeItem, episodeId: Uuid) {
        UserEpisodeTable.update({
            (UserEpisodeTable.userId eq item.userId) and (UserEpisodeTable.episodeId eq episodeId)
        }) {
            it[progressSeconds] = item.progressSeconds
            it[durationSeconds] = item.durationSeconds
            it[isWatched] = item.isWatched
            it[inCollection] = item.inCollection
            it[userRating] = item.userRating
            it[lastWatchedAt] = item.lastWatchedAt
            it[lastSourceProviderId] = item.lastSourceProviderId
            it[lastSourceId] = item.lastSourceId
            it[lastSourcePayload] = item.lastSourcePayload
        }
    }

    private fun insertNewEpisodeRow(item: UserEpisodeItem, episodeId: Uuid) {
        UserEpisodeTable.insert {
            it[id] = Uuid.random()
            it[userId] = item.userId
            it[UserEpisodeTable.episodeId] = episodeId
            it[progressSeconds] = item.progressSeconds
            it[durationSeconds] = item.durationSeconds
            it[isWatched] = item.isWatched
            it[inCollection] = item.inCollection
            it[userRating] = item.userRating
            it[lastWatchedAt] = item.lastWatchedAt
            it[lastSourceProviderId] = item.lastSourceProviderId
            it[lastSourceId] = item.lastSourceId
            it[lastSourcePayload] = item.lastSourcePayload
        }
    }

    private fun upsertShowProgressRow(userId: Uuid, showTmdbId: Int, progress: WatchedProgress) {
        val exists = UserShowProgressTable.selectAll()
            .where { (UserShowProgressTable.userId eq userId) and (UserShowProgressTable.showTmdbId eq showTmdbId) }
            .any()
        val now = Clock.System.now()
        if (exists) {
            UserShowProgressTable.update({
                (UserShowProgressTable.userId eq userId) and (UserShowProgressTable.showTmdbId eq showTmdbId)
            }) {
                it[nextSeason] = progress.season
                it[nextEpisode] = progress.number
                it[title] = progress.title
                it[nextEpisodeTmdbId] = progress.tmdbId
                it[updatedAt] = now
            }
        } else {
            UserShowProgressTable.insert {
                it[id] = Uuid.random()
                it[UserShowProgressTable.userId] = userId
                it[UserShowProgressTable.showTmdbId] = showTmdbId
                it[nextSeason] = progress.season
                it[nextEpisode] = progress.number
                it[title] = progress.title
                it[nextEpisodeTmdbId] = progress.tmdbId
                it[createdAt] = now
                it[updatedAt] = now
            }
        }
    }

    private fun toUserEpisodeItem(row: ResultRow, externalMediaId: String): UserEpisodeItem =
        UserEpisodeItem(
            id = row[UserEpisodeTable.id].value,
            userId = row[UserEpisodeTable.userId],
            catalogId = "",
            mediaId = externalMediaId,
            season = row[MediaSeasonTable.seasonNumber],
            episode = row[MediaEpisodeTable.episodeNumber],
            progressSeconds = row[UserEpisodeTable.progressSeconds],
            durationSeconds = row[UserEpisodeTable.durationSeconds],
            isWatched = row[UserEpisodeTable.isWatched],
            inCollection = row[UserEpisodeTable.inCollection],
            userRating = row[UserEpisodeTable.userRating],
            lastWatchedAt = row[UserEpisodeTable.lastWatchedAt],
            lastSourceProviderId = row[UserEpisodeTable.lastSourceProviderId],
            lastSourceId = row[UserEpisodeTable.lastSourceId],
            lastSourcePayload = row[UserEpisodeTable.lastSourcePayload]
        )

    private companion object {
        const val DEFAULT_CATALOG_ID = "tmdb"
        const val TV_MEDIA_TYPE = "tv"
    }
}
