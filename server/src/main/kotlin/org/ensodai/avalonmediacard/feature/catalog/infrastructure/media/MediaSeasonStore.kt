package org.ensodai.avalonmediacard.feature.catalog.infrastructure.media

import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.MediaImageType
import org.ensodai.avalonmediacard.contract.model.SeasonMetadata
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.database.MediaEpisodeTable
import org.ensodai.avalonmediacard.database.MediaEpisodeTranslationTable
import org.ensodai.avalonmediacard.database.MediaImageTable
import org.ensodai.avalonmediacard.database.MediaSeasonTable
import org.ensodai.avalonmediacard.database.MediaSeasonTranslationTable
import org.ensodai.avalonmediacard.database.MediaTable
import org.ensodai.avalonmediacard.database.dbReadQuery
import org.ensodai.avalonmediacard.database.dbWriteQuery
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.CachedSeasonDetails
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert


/**
 * Хранилище сезонов и эпизодов каталога с безопасным in-place upsert.
 */
internal class MediaSeasonStore {

    fun upsertSeasonsSummary(
        mediaId: EntityID<Uuid>,
        seasons: List<SeasonMetadata>,
        normLang: String
    ) {
        seasons.forEach { season ->
            upsertSingleSeasonSummary(mediaId, season, normLang)
        }
    }

    fun loadSeasonsBundle(mediaIds: List<EntityID<Uuid>>): SeasonsBundle {
        val allSeasons = MediaSeasonTable.selectAll()
            .where { MediaSeasonTable.mediaId inList mediaIds }
            .groupBy { it[MediaSeasonTable.mediaId] }
        val seasonIds = allSeasons.values.flatten().map { it[MediaSeasonTable.id] }.distinct()

        val seasonTranslations = if (seasonIds.isNotEmpty()) {
            MediaSeasonTranslationTable.selectAll()
                .where { MediaSeasonTranslationTable.seasonId inList seasonIds }
                .groupBy { it[MediaSeasonTranslationTable.seasonId] }
        } else {
            emptyMap()
        }
        val seasonImages = if (seasonIds.isNotEmpty()) {
            MediaImageTable.selectAll()
                .where {
                    (MediaImageTable.seasonId inList seasonIds) and
                        (MediaImageTable.imageType eq MediaImageType.POSTER)
                }
                .mapNotNull { row -> row[MediaImageTable.seasonId]?.let { it to row } }
                .toMap()
        } else {
            emptyMap()
        }

        return SeasonsBundle(allSeasons, seasonTranslations, seasonImages)
    }

    suspend fun upsertSeasonDetails(
        catalogId: String,
        externalId: String,
        language: String,
        seasonNumber: Int,
        episodes: List<EpisodeItem>
    ) = dbWriteQuery {
        val metadataRow = MediaTable.selectAll()
            .where {
                (MediaTable.catalogId eq catalogId) and
                    (MediaTable.externalId eq externalId) and
                    (MediaTable.mediaType.lowerCase() eq "tv")
            }
            .firstOrNull()
            ?: return@dbWriteQuery

        val mediaId = metadataRow[MediaTable.id]
        val now = Clock.System.now()
        val seasonId = upsertSeasonForDetails(mediaId, seasonNumber, episodes.size, now)

        val existingByNumber = MediaEpisodeTable.selectAll()
            .where { MediaEpisodeTable.seasonId eq seasonId }
            .associateBy { it[MediaEpisodeTable.episodeNumber] }

        deleteOrphanedEpisodes(existingByNumber, episodes)
        episodes.forEach { episode ->
            upsertEpisodeRow(mediaId, seasonId, episode, existingByNumber[episode.episodeNumber], language, now)
        }
    }

    suspend fun getSeasonDetails(
        catalogId: String,
        externalId: String,
        language: String,
        seasonNumber: Int
    ): CachedSeasonDetails? = dbReadQuery {
        val mediaId = MediaTable.selectAll()
            .where {
                (MediaTable.catalogId eq catalogId) and
                    (MediaTable.externalId eq externalId) and
                    (MediaTable.mediaType.lowerCase() eq "tv")
            }
            .firstOrNull()?.get(MediaTable.id) ?: return@dbReadQuery null
        val seasonRow = MediaSeasonTable.selectAll()
            .where { (MediaSeasonTable.mediaId eq mediaId) and (MediaSeasonTable.seasonNumber eq seasonNumber) }
            .firstOrNull() ?: return@dbReadQuery null

        val episodeRows = MediaEpisodeTable.selectAll()
            .where { MediaEpisodeTable.seasonId eq seasonRow[MediaSeasonTable.id] }
            .orderBy(MediaEpisodeTable.episodeNumber to SortOrder.ASC)
            .toList()
        if (episodeRows.isEmpty()) return@dbReadQuery null

        val episodeIds = episodeRows.map { it[MediaEpisodeTable.id] }
        val translationsByEpId = MediaEpisodeTranslationTable.selectAll()
            .where {
                (MediaEpisodeTranslationTable.episodeId inList episodeIds) and
                    (MediaEpisodeTranslationTable.language eq language)
            }
            .associateBy { it[MediaEpisodeTranslationTable.episodeId] }
        val imagesByEpId = MediaImageTable.selectAll()
            .where {
                (MediaImageTable.episodeId inList episodeIds) and
                    (MediaImageTable.imageType eq MediaImageType.POSTER)
            }
            .associateBy { it[MediaImageTable.episodeId] }

        val mappedEpisodes = episodeRows.map { epRow ->
            val epId = epRow[MediaEpisodeTable.id]
            MediaCatalogRowMapper.toEpisodeItem(epRow, translationsByEpId[epId], imagesByEpId[epId])
        }
        CachedSeasonDetails(
            episodes = mappedEpisodes,
            updatedAt = seasonRow[MediaSeasonTable.updatedAt],
            expectedCount = seasonRow[MediaSeasonTable.episodeCount]
        )
    }

    private fun upsertSingleSeasonSummary(mediaId: EntityID<Uuid>, season: SeasonMetadata, normLang: String) {
        val existingSeason = MediaSeasonTable.selectAll()
            .where { (MediaSeasonTable.mediaId eq mediaId) and (MediaSeasonTable.seasonNumber eq season.seasonNumber) }
            .firstOrNull()
        val seasonId = if (existingSeason != null) {
            val sid = existingSeason[MediaSeasonTable.id]
            MediaSeasonTable.update({ MediaSeasonTable.id eq sid }) {
                it[airDate] = season.airDate
                it[episodeCount] = season.episodeCount
            }
            sid
        } else {
            MediaSeasonTable.insert {
                it[this.mediaId] = mediaId
                it[seasonNumber] = season.seasonNumber
                it[airDate] = season.airDate
                it[episodeCount] = season.episodeCount
            } get MediaSeasonTable.id
        }

        upsertSeasonTranslation(seasonId, season, normLang)
        season.posterUrl?.let { url ->
            MediaImageTable.deleteWhere {
                (MediaImageTable.seasonId eq seasonId) and (MediaImageTable.language eq normLang)
            }
            MediaImageTable.insert {
                it[this.mediaId] = mediaId
                it[this.seasonId] = seasonId
                it[imageType] = MediaImageType.POSTER
                it[this.language] = normLang
                it[this.url] = url.take(MAX_VARCHAR_LENGTH)
            }
        }
    }

    private fun upsertSeasonTranslation(seasonId: EntityID<Uuid>, season: SeasonMetadata, normLang: String) {
        val existingTrans = MediaSeasonTranslationTable.selectAll()
            .where {
                (MediaSeasonTranslationTable.seasonId eq seasonId) and
                    (MediaSeasonTranslationTable.language eq normLang)
            }
            .firstOrNull()
        if (existingTrans != null) {
            MediaSeasonTranslationTable.update({
                MediaSeasonTranslationTable.id eq existingTrans[MediaSeasonTranslationTable.id]
            }) {
                it[name] = season.name
                it[overview] = season.overview
            }
        } else {
            MediaSeasonTranslationTable.insert {
                it[this.seasonId] = seasonId
                it[this.language] = normLang
                it[name] = season.name
                it[overview] = season.overview
            }
        }
    }

    private fun upsertSeasonForDetails(
        mediaId: EntityID<Uuid>,
        seasonNumber: Int,
        episodeCount: Int,
        now: Instant
    ): EntityID<Uuid> {
        val existingSeason = MediaSeasonTable.selectAll()
            .where { (MediaSeasonTable.mediaId eq mediaId) and (MediaSeasonTable.seasonNumber eq seasonNumber) }
            .firstOrNull()
        return if (existingSeason != null) {
            val sid = existingSeason[MediaSeasonTable.id]
            MediaSeasonTable.update({ MediaSeasonTable.id eq sid }) {
                it[this.episodeCount] = episodeCount
                it[this.updatedAt] = now
            }
            sid
        } else {
            MediaSeasonTable.insert {
                it[this.mediaId] = mediaId
                it[this.seasonNumber] = seasonNumber
                it[this.episodeCount] = episodeCount
                it[this.updatedAt] = now
            } get MediaSeasonTable.id
        }
    }

    private fun deleteOrphanedEpisodes(existingByNumber: Map<Int, ResultRow>, episodes: List<EpisodeItem>) {
        val retainedNumbers = episodes.map { it.episodeNumber }.toSet()
        val orphanedIds = existingByNumber
            .filterKeys { it !in retainedNumbers }
            .values
            .map { it[MediaEpisodeTable.id] }
        if (orphanedIds.isNotEmpty()) {
            MediaEpisodeTable.deleteWhere { MediaEpisodeTable.id inList orphanedIds }
        }
    }

    private fun upsertEpisodeRow(
        mediaId: EntityID<Uuid>,
        seasonId: EntityID<Uuid>,
        episode: EpisodeItem,
        existingRow: ResultRow?,
        language: String,
        now: Instant
    ) {
        val episodeId = if (existingRow != null) {
            val id = existingRow[MediaEpisodeTable.id]
            MediaEpisodeTable.update({ MediaEpisodeTable.id eq id }) {
                it[this.airDate] = episode.airDate
                it[this.runtime] = episode.runtime
                it[this.updatedAt] = now
            }
            id
        } else {
            MediaEpisodeTable.insert {
                it[this.seasonId] = seasonId
                it[this.episodeNumber] = episode.episodeNumber
                it[this.airDate] = episode.airDate
                it[this.runtime] = episode.runtime
                it[this.updatedAt] = now
            } get MediaEpisodeTable.id
        }

        MediaEpisodeTranslationTable.upsert(
            MediaEpisodeTranslationTable.episodeId,
            MediaEpisodeTranslationTable.language
        ) {
            it[this.episodeId] = episodeId
            it[this.language] = language
            it[this.name] = episode.name.trim()
            it[this.overview] = episode.overview
            it[this.updatedAt] = now
        }
        episode.stillUrl?.let { url -> upsertEpisodeImage(mediaId, episodeId, url, language, now) }
    }

    private fun upsertEpisodeImage(
        mediaId: EntityID<Uuid>,
        episodeId: EntityID<Uuid>,
        url: String,
        language: String,
        now: Instant
    ) {
        val existingImg = MediaImageTable.selectAll()
            .where { (MediaImageTable.episodeId eq episodeId) and (MediaImageTable.imageType eq MediaImageType.POSTER) }
            .firstOrNull()
        if (existingImg != null) {
            MediaImageTable.update({ MediaImageTable.id eq existingImg[MediaImageTable.id] }) {
                it[this.url] = url.take(MAX_VARCHAR_LENGTH)
                it[this.updatedAt] = now
            }
        } else {
            MediaImageTable.insert {
                it[this.mediaId] = mediaId
                it[this.episodeId] = episodeId
                it[imageType] = MediaImageType.POSTER
                it[this.language] = language
                it[this.url] = url.take(MAX_VARCHAR_LENGTH)
                it[this.updatedAt] = now
            }
        }
    }

    private companion object {
        const val MAX_VARCHAR_LENGTH = 255
    }
}
