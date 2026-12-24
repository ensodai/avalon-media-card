package org.ensodai.avalonmediacard.feature.library.infrastructure

import kotlin.time.Clock
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.plugins.UserEpisodeProgress
import org.ensodai.avalonmediacard.contract.plugins.UserEpisodeProvider
import org.ensodai.avalonmediacard.database.MediaEpisodeTable
import org.ensodai.avalonmediacard.database.MediaSeasonTable
import org.ensodai.avalonmediacard.database.MediaTable
import org.ensodai.avalonmediacard.database.UserEpisodeTable
import org.ensodai.avalonmediacard.database.dbQuery
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.koin.core.annotation.Single


@Single
class UserEpisodeRepository : UserEpisodeProvider {
    override suspend fun getEpisodesProgress(
        userId: Uuid,
        mediaId: String,
        catalogId: String
    ): List<UserEpisodeProgress> = dbQuery {
        val internalMediaId = MediaTable.selectAll()
            .where { MediaTable.externalId eq mediaId }
            .limit(1)
            .map { it[MediaTable.id].value }
            .singleOrNull() ?: return@dbQuery emptyList()

        (UserEpisodeTable innerJoin MediaEpisodeTable innerJoin MediaSeasonTable)
            .selectAll()
            .where {
                (UserEpisodeTable.userId eq userId) and
                        (MediaSeasonTable.mediaId eq internalMediaId)
            }.map { row ->
                UserEpisodeProgress(
                    season = row[MediaSeasonTable.seasonNumber],
                    episode = row[MediaEpisodeTable.episodeNumber],
                    progressSeconds = row[UserEpisodeTable.progressSeconds],
                    durationSeconds = row[UserEpisodeTable.durationSeconds],
                    isWatched = row[UserEpisodeTable.isWatched],
                    userRating = row[UserEpisodeTable.userRating],
                    lastWatchedAtEpochMs = row[UserEpisodeTable.lastWatchedAt].toEpochMilliseconds()
                )
            }
    }

    override suspend fun saveEpisodeProgress(
        userId: Uuid,
        catalogId: String,
        mediaId: String,
        season: Int,
        episode: Int,
        progressSeconds: Long,
        durationSeconds: Long,
        isWatched: Boolean
    ) {
        dbQuery<Unit> {
            val internalMediaId = resolveOrInsertTvMediaId(catalogId, mediaId)
            val seasonId = resolveOrInsertSeasonId(internalMediaId, season)
            val episodeId = resolveOrInsertEpisodeId(seasonId, episode)

            val existing = UserEpisodeTable.selectAll().where {
                (UserEpisodeTable.userId eq userId) and (UserEpisodeTable.episodeId eq episodeId)
            }.singleOrNull()

            if (existing != null) {
                UserEpisodeTable.update({
                    (UserEpisodeTable.userId eq userId) and (UserEpisodeTable.episodeId eq episodeId)
                }) {
                    it[UserEpisodeTable.progressSeconds] = progressSeconds
                    it[UserEpisodeTable.durationSeconds] = durationSeconds
                    val wasWatched = existing[UserEpisodeTable.isWatched]
                    it[UserEpisodeTable.isWatched] = isWatched || wasWatched
                    it[UserEpisodeTable.lastWatchedAt] = Clock.System.now()
                }
            } else {
                UserEpisodeTable.insert {
                    it[UserEpisodeTable.id] = Uuid.random()
                    it[UserEpisodeTable.userId] = userId
                    it[UserEpisodeTable.episodeId] = episodeId
                    it[UserEpisodeTable.progressSeconds] = progressSeconds
                    it[UserEpisodeTable.durationSeconds] = durationSeconds
                    it[UserEpisodeTable.isWatched] = isWatched
                    it[UserEpisodeTable.lastWatchedAt] = Clock.System.now()
                }
            }
        }
    }

    private fun resolveOrInsertTvMediaId(catalogId: String, mediaId: String): Uuid =
        MediaTable.selectAll()
            .where { MediaTable.externalId eq mediaId }
            .limit(1)
            .map { it[MediaTable.id].value }
            .singleOrNull() ?: MediaTable.insert {
            it[id] = Uuid.random()
            it[this.catalogId] = catalogId.ifEmpty { "tmdb" }
            it[this.externalId] = mediaId
            it[this.mediaType] = "tv"
        }[MediaTable.id].value

    private fun resolveOrInsertSeasonId(internalMediaId: Uuid, season: Int): Uuid =
        MediaSeasonTable.selectAll()
            .where { (MediaSeasonTable.mediaId eq internalMediaId) and (MediaSeasonTable.seasonNumber eq season) }
            .limit(1)
            .map { it[MediaSeasonTable.id].value }
            .singleOrNull() ?: MediaSeasonTable.insert {
            it[id] = Uuid.random()
            it[this.mediaId] = internalMediaId
            it[seasonNumber] = season
        }[MediaSeasonTable.id].value

    private fun resolveOrInsertEpisodeId(seasonId: Uuid, episode: Int): Uuid =
        MediaEpisodeTable.selectAll()
            .where { (MediaEpisodeTable.seasonId eq seasonId) and (MediaEpisodeTable.episodeNumber eq episode) }
            .limit(1)
            .map { it[MediaEpisodeTable.id].value }
            .singleOrNull() ?: MediaEpisodeTable.insert {
            it[id] = Uuid.random()
            it[this.seasonId] = seasonId
            it[episodeNumber] = episode
        }[MediaEpisodeTable.id].value
}
