package org.ensodai.avalonmediacard.feature.catalog.infrastructure.media

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.classification.AnimeSubType
import org.ensodai.avalonmediacard.contract.model.GenreMetadata
import org.ensodai.avalonmediacard.contract.model.MediaImageType
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.plugins.GenreDictionaryProvider
import org.ensodai.avalonmediacard.database.MediaCountryTable
import org.ensodai.avalonmediacard.database.MediaEpisodeTable
import org.ensodai.avalonmediacard.database.MediaGenreTable
import org.ensodai.avalonmediacard.database.MediaImageTable
import org.ensodai.avalonmediacard.database.MediaKeywordTable
import org.ensodai.avalonmediacard.database.MediaSeasonTable
import org.ensodai.avalonmediacard.database.MediaTable
import org.ensodai.avalonmediacard.database.MediaTranslationTable
import org.ensodai.avalonmediacard.database.UserEpisodeTable
import org.ensodai.avalonmediacard.database.UserMovieTable
import org.ensodai.avalonmediacard.database.dbReadQuery
import org.ensodai.avalonmediacard.database.dbWriteQuery
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.CountryBackfillTarget
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update


/**
 * Хранилище основных метаданных каталога `media`, переводов, постеров, жанров и стран.
 */
internal class MediaMetadataStore(
    private val personStore: MediaPersonStore,
    private val seasonStore: MediaSeasonStore
) {

    suspend fun upsertMetadata(
        catalogId: String,
        externalId: String,
        mediaType: String,
        metadata: MediaMetadata,
        language: String
    ) = dbWriteQuery {
        val normLang = MediaCatalogRowMapper.normalizeLang(language)
        val mediaId = upsertCoreMediaRow(catalogId, externalId, mediaType, metadata)

        upsertMediaTranslation(mediaId, metadata, normLang)
        replaceMediaImages(mediaId, metadata, normLang)
        replaceMediaGenres(mediaId, metadata.genres)

        if (metadata.productionCountries.isNotEmpty()) {
            replaceProductionCountries(mediaId, metadata.productionCountries)
        }
        personStore.replaceMediaCredits(mediaId, metadata, normLang)
        seasonStore.upsertSeasonsSummary(mediaId, metadata.seasons, normLang)
    }

    suspend fun getMetadataBatch(
        catalogId: String,
        externalIds: List<String>,
        language: String,
        genreDictionaryProvider: GenreDictionaryProvider
    ): Map<String, MediaMetadata> {
        if (externalIds.isEmpty()) return emptyMap()
        val normLang = MediaCatalogRowMapper.normalizeLang(language)
        val genreDict = genreDictionaryProvider.getLocalizedGenres(normLang)

        val reclassifiedToPersist = mutableListOf<Pair<EntityID<Uuid>, AnimeSubType>>()
        val result = dbReadQuery {
            val medias = MediaTable.selectAll()
                .where { (MediaTable.catalogId eq catalogId) and (MediaTable.externalId inList externalIds) }
                .associateBy { it[MediaTable.id] }
            if (medias.isEmpty()) return@dbReadQuery emptyMap()

            val mediaIds = medias.keys.toList()
            val catalogBundle = loadCatalogBundle(mediaIds, genreDict)
            val creditsBundle = personStore.loadCreditsBundle(mediaIds)
            val seasonsBundle = seasonStore.loadSeasonsBundle(mediaIds)

            medias.mapNotNull { (id, mediaRow) ->
                val assembled = MediaCatalogRowMapper.assembleMediaMetadata(
                    mediaRow = mediaRow,
                    normLang = normLang,
                    catalogBundle = catalogBundle,
                    creditsBundle = creditsBundle,
                    seasonsBundle = seasonsBundle
                ) ?: return@mapNotNull null

                assembled.reclassifiedSubType?.let { newSubType ->
                    reclassifiedToPersist.add(id to newSubType)
                }
                mediaRow[MediaTable.externalId] to assembled.metadata
            }.toMap()
        }

        if (reclassifiedToPersist.isNotEmpty()) {
            persistReclassifiedSubTypes(reclassifiedToPersist)
        }
        return result
    }

    suspend fun getTmdbMediaWithoutCountries(): List<CountryBackfillTarget> = dbReadQuery {
        val mediaIdsWithCountries = MediaCountryTable
            .select(MediaCountryTable.mediaId)
            .withDistinct(true)
            .map { it[MediaCountryTable.mediaId].value }
            .toSet()

        val userMovieMediaIds = UserMovieTable
            .select(UserMovieTable.mediaId)
            .withDistinct(true)
            .map { it[UserMovieTable.mediaId].value }
            .toSet()

        val userEpisodeMediaIds = (UserEpisodeTable innerJoin MediaEpisodeTable innerJoin MediaSeasonTable)
            .select(MediaSeasonTable.mediaId)
            .withDistinct(true)
            .map { it[MediaSeasonTable.mediaId].value }
            .toSet()

        val prioritizedMediaIds = userMovieMediaIds + userEpisodeMediaIds

        MediaTable
            .select(MediaTable.id, MediaTable.mediaType, MediaTable.externalId)
            .where { MediaTable.catalogId eq TMDB_CATALOG_ID }
            .mapNotNull { row ->
                if (row[MediaTable.id].value in mediaIdsWithCountries) {
                    null
                } else {
                    MediaCatalogRowMapper.toCountryBackfillTarget(row)
                }
            }
            .sortedByDescending { it.mediaId in prioritizedMediaIds }
    }

    suspend fun saveProductionCountries(mediaId: Uuid, countries: List<String>) = dbWriteQuery {
        if (countries.isEmpty()) return@dbWriteQuery
        val mediaEntityId = MediaTable
            .select(MediaTable.id)
            .where { MediaTable.id eq mediaId }
            .singleOrNull()
            ?.get(MediaTable.id)
            ?: return@dbWriteQuery

        replaceProductionCountries(mediaEntityId, countries)
    }

    suspend fun count(): Long = dbReadQuery {
        MediaTable.selectAll().count()
    }

    suspend fun clearAll(): Int = dbWriteQuery {
        MediaTable.deleteAll()
    }

    private fun loadCatalogBundle(
        mediaIds: List<EntityID<Uuid>>,
        genreDict: Map<String, String>
    ): MediaCatalogBundle {
        val translations = MediaTranslationTable.selectAll()
            .where { MediaTranslationTable.mediaId inList mediaIds }
            .groupBy { it[MediaTranslationTable.mediaId] }
        val images = MediaImageTable.selectAll()
            .where {
                (MediaImageTable.mediaId inList mediaIds) and
                    (MediaImageTable.seasonId.isNull()) and
                    (MediaImageTable.episodeId.isNull())
            }
            .groupBy { it[MediaImageTable.mediaId] }
        val genres = MediaGenreTable.selectAll()
            .where { MediaGenreTable.mediaId inList mediaIds }
            .groupBy { it[MediaGenreTable.mediaId] }
        val keywords = MediaKeywordTable.selectAll()
            .where { MediaKeywordTable.mediaId inList mediaIds }
            .groupBy { it[MediaKeywordTable.mediaId] }
        val countries = MediaCountryTable.selectAll()
            .where { MediaCountryTable.mediaId inList mediaIds }
            .groupBy { it[MediaCountryTable.mediaId] }

        return MediaCatalogBundle(translations, images, genres, keywords, countries, genreDict)
    }

    private suspend fun persistReclassifiedSubTypes(updates: List<Pair<EntityID<Uuid>, AnimeSubType>>) =
        dbWriteQuery {
            updates.forEach { (id, subType) ->
                MediaTable.update({ MediaTable.id eq id }) {
                    it[animeSubType] = subType
                }
            }
        }

    private fun upsertCoreMediaRow(
        catalogId: String,
        externalId: String,
        mediaType: String,
        metadata: MediaMetadata
    ): EntityID<Uuid> {
        val existing = MediaTable.selectAll()
            .where { (MediaTable.catalogId eq catalogId) and (MediaTable.externalId eq externalId) }
            .firstOrNull()
        val year = metadata.releaseDate?.take(YEAR_PREFIX_LENGTH)?.toIntOrNull()
        val parsedRating = metadata.rating?.replace(',', '.')?.toDoubleOrNull()

        return if (existing != null) {
            val id = existing[MediaTable.id]
            MediaTable.update({ MediaTable.id eq id }) {
                it[this.mediaType] = mediaType
                if (metadata.imdbId != null) it[imdbId] = metadata.imdbId
                it[releaseYear] = year
                it[tmdbRating] = parsedRating
                it[status] = metadata.status
                it[animeSubType] = metadata.animeSubType
            }
            id
        } else {
            MediaTable.insert {
                it[this.catalogId] = catalogId
                it[this.externalId] = externalId
                it[this.mediaType] = mediaType
                it[this.imdbId] = metadata.imdbId
                it[this.releaseYear] = year
                it[this.tmdbRating] = parsedRating
                it[this.status] = metadata.status
                it[this.animeSubType] = metadata.animeSubType
            } get MediaTable.id
        }
    }

    private fun upsertMediaTranslation(mediaId: EntityID<Uuid>, metadata: MediaMetadata, normLang: String) {
        val existingTrans = MediaTranslationTable.selectAll()
            .where { (MediaTranslationTable.mediaId eq mediaId) and (MediaTranslationTable.language eq normLang) }
            .firstOrNull()
        if (existingTrans != null) {
            MediaTranslationTable.update({ MediaTranslationTable.id eq existingTrans[MediaTranslationTable.id] }) {
                it[title] = metadata.title.take(MAX_VARCHAR_LENGTH)
                it[originalTitle] = metadata.originalTitle?.take(MAX_VARCHAR_LENGTH)
                it[overview] = metadata.description
            }
        } else {
            MediaTranslationTable.insert {
                it[this.mediaId] = mediaId
                it[this.language] = normLang
                it[title] = metadata.title.take(MAX_VARCHAR_LENGTH)
                it[originalTitle] = metadata.originalTitle?.take(MAX_VARCHAR_LENGTH)
                it[overview] = metadata.description
            }
        }
    }

    private fun replaceMediaImages(mediaId: EntityID<Uuid>, metadata: MediaMetadata, normLang: String) {
        MediaImageTable.deleteWhere {
            (MediaImageTable.mediaId eq mediaId) and
                (MediaImageTable.language eq normLang) and
                (MediaImageTable.seasonId.isNull()) and
                (MediaImageTable.episodeId.isNull())
        }
        insertImageIfPresent(mediaId, MediaImageType.POSTER, normLang, metadata.posterUrl)
        insertImageIfPresent(mediaId, MediaImageType.BACKDROP, normLang, metadata.backgroundUrl)
    }

    private companion object {
        const val TMDB_CATALOG_ID = "tmdb"
        const val YEAR_PREFIX_LENGTH = 4
        const val MAX_VARCHAR_LENGTH = 255
    }
}

private const val MAX_URL_LENGTH = 255

private fun insertImageIfPresent(
    mediaId: EntityID<Uuid>,
    type: MediaImageType,
    normLang: String,
    url: String?
) {
    val safeUrl = url ?: return
    MediaImageTable.insert {
        it[this.mediaId] = mediaId
        it[imageType] = type
        it[this.language] = normLang
        it[this.url] = safeUrl.take(MAX_URL_LENGTH)
    }
}

private fun replaceMediaGenres(mediaId: EntityID<Uuid>, genres: List<GenreMetadata>) {
    MediaGenreTable.deleteWhere { MediaGenreTable.mediaId eq mediaId }
    genres.forEach { genre ->
        MediaGenreTable.insert {
            it[this.mediaId] = mediaId
            it[genreId] = genre.id
        }
    }
}

private fun replaceProductionCountries(mediaId: EntityID<Uuid>, rawCountries: List<String>) {
    val normalized = rawCountries
        .map { it.trim().uppercase() }
        .filter { it.isNotBlank() }
        .distinct()
    if (normalized.isEmpty()) return

    MediaCountryTable.deleteWhere { MediaCountryTable.mediaId eq mediaId }
    normalized.forEach { code ->
        MediaCountryTable.insert {
            it[this.mediaId] = mediaId
            it[countryCode] = code
        }
    }
}
