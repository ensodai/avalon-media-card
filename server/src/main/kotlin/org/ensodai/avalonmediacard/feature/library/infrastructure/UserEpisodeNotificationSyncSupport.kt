package org.ensodai.avalonmediacard.feature.library.infrastructure

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.model.NotificationType
import org.ensodai.avalonmediacard.contract.plugins.EpisodeNotificationItemDto
import org.ensodai.avalonmediacard.database.MediaTable
import org.ensodai.avalonmediacard.database.UserEpisodeNotificationTable
import org.ensodai.avalonmediacard.database.dbQuery
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.upsert

internal fun toEpisodeNotificationDto(row: ResultRow): EpisodeNotificationItemDto {
    val externalId = row[MediaTable.externalId]
    val rawMediaType = row[MediaTable.mediaType]
    val entityType = if (rawMediaType.equals("movie", ignoreCase = true)) EntityType.MOVIE else EntityType.TV
    return EpisodeNotificationItemDto(
        id = row[UserEpisodeNotificationTable.id].value,
        userId = row[UserEpisodeNotificationTable.userId],
        mediaKey = MediaKey(MediaProvider.Tmdb, entityType, externalId),
        seasonNumber = row[UserEpisodeNotificationTable.seasonNumber],
        episodeNumber = row[UserEpisodeNotificationTable.episodeNumber],
        airDate = row[UserEpisodeNotificationTable.airDate],
        isRead = row[UserEpisodeNotificationTable.isRead],
        isDismissed = row[UserEpisodeNotificationTable.isDismissed],
        createdAt = row[UserEpisodeNotificationTable.createdAt],
        notificationType = row[UserEpisodeNotificationTable.notificationType]
    )
}

suspend fun UserEpisodeNotificationRepository.getOrCreateMediaId(
    catalogId: String,
    externalId: String,
    mediaType: String
): Uuid = dbQuery {
    val catId = catalogId.ifEmpty { "tmdb" }
    val existing = MediaTable.selectAll()
        .where { (MediaTable.catalogId eq catId) and (MediaTable.externalId eq externalId) }
        .firstOrNull()?.get(MediaTable.id)?.value
    if (existing != null) return@dbQuery existing

    MediaTable.insertIgnore {
        it[id] = Uuid.random()
        it[this.catalogId] = catId
        it[this.externalId] = externalId
        it[this.mediaType] = mediaType
    }
    MediaTable.selectAll()
        .where { (MediaTable.catalogId eq catId) and (MediaTable.externalId eq externalId) }
        .first()[MediaTable.id].value
}

suspend fun UserEpisodeNotificationRepository.saveNotification(
    userId: Uuid,
    mediaId: Uuid,
    seasonNumber: Int,
    episodeNumber: Int,
    airDate: String?
) {
    val targetKey = "s${seasonNumber}_e$episodeNumber"
    dbQuery<Unit> {
        UserEpisodeNotificationTable.upsert(
            UserEpisodeNotificationTable.userId,
            UserEpisodeNotificationTable.mediaId,
            UserEpisodeNotificationTable.targetKey
        ) {
            it[UserEpisodeNotificationTable.userId] = userId
            it[UserEpisodeNotificationTable.mediaId] = mediaId
            it[UserEpisodeNotificationTable.notificationType] = NotificationType.EPISODE_RELEASE
            it[UserEpisodeNotificationTable.targetKey] = targetKey
            it[UserEpisodeNotificationTable.seasonNumber] = seasonNumber
            it[UserEpisodeNotificationTable.episodeNumber] = episodeNumber
            it[UserEpisodeNotificationTable.airDate] = airDate
        }
    }
    notifyUpdate(userId)
}

suspend fun UserEpisodeNotificationRepository.saveMovieNotification(
    userId: Uuid,
    mediaId: Uuid,
    releaseDate: String?
) {
    dbQuery<Unit> {
        UserEpisodeNotificationTable.upsert(
            UserEpisodeNotificationTable.userId,
            UserEpisodeNotificationTable.mediaId,
            UserEpisodeNotificationTable.targetKey
        ) {
            it[UserEpisodeNotificationTable.userId] = userId
            it[UserEpisodeNotificationTable.mediaId] = mediaId
            it[UserEpisodeNotificationTable.notificationType] = NotificationType.MOVIE_RELEASE
            it[UserEpisodeNotificationTable.targetKey] = "movie"
            it[UserEpisodeNotificationTable.seasonNumber] = null
            it[UserEpisodeNotificationTable.episodeNumber] = null
            it[UserEpisodeNotificationTable.airDate] = releaseDate
        }
    }
    notifyUpdate(userId)
}
