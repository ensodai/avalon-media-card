package org.ensodai.avalonmediacard.feature.stats.infrastructure

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.common.Iso3166CountryCode
import org.ensodai.avalonmediacard.contract.model.MediaImageType
import org.ensodai.avalonmediacard.contract.utils.toProxyImageUrl
import org.ensodai.avalonmediacard.database.MediaCountryTable
import org.ensodai.avalonmediacard.database.MediaCreditTable
import org.ensodai.avalonmediacard.database.MediaCreditTranslationTable
import org.ensodai.avalonmediacard.database.MediaGenreDictionaryTable
import org.ensodai.avalonmediacard.database.MediaGenreTable
import org.ensodai.avalonmediacard.database.MediaImageTable
import org.ensodai.avalonmediacard.database.MediaPersonTable
import org.ensodai.avalonmediacard.database.MediaPersonTranslationTable
import org.ensodai.avalonmediacard.database.MediaTable
import org.ensodai.avalonmediacard.database.dbReadQuery
import org.ensodai.avalonmediacard.feature.stats.domain.PersonMediaCredit
import org.ensodai.avalonmediacard.feature.stats.domain.TmdbPersonId
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.jdbc.select
import org.koin.core.annotation.Single


private val TMDB_SELF_CREDIT_MARKERS: Set<String> = setOf(
    "self", "himself", "herself", "themselves",
    "сам себя", "сама себя", "в роли самого себя", "в роли самой себя"
)

/**
 * Репозиторий чтения метаданных каталога для расчёта статистики (жанры, страны, годы, кредиты и фото).
 */
@Single
class StatsMetadataRepository {

    suspend fun getMediaCountries(mediaIds: Set<Uuid>): List<Iso3166CountryCode> = dbReadQuery {
        if (mediaIds.isEmpty()) return@dbReadQuery emptyList()

        mediaIds.chunked(SQL_CHUNK_SIZE).flatMap { chunk ->
            MediaCountryTable
                .select(MediaCountryTable.countryCode)
                .where { MediaCountryTable.mediaId inList chunk }
                .mapNotNull { Iso3166CountryCode.parseOrNull(it[MediaCountryTable.countryCode]) }
        }
    }

    suspend fun getMediaGenres(mediaIds: Set<Uuid>, locale: String): List<Pair<Int, String>> = dbReadQuery {
        if (mediaIds.isEmpty()) return@dbReadQuery emptyList()

        val genreIds = mediaIds.chunked(SQL_CHUNK_SIZE).flatMap { chunk ->
            MediaGenreTable
                .select(MediaGenreTable.genreId)
                .where { MediaGenreTable.mediaId inList chunk }
                .map { it[MediaGenreTable.genreId] }
        }
        if (genreIds.isEmpty()) return@dbReadQuery emptyList()

        val uniqueIds = genreIds.distinct()
        val namesMap = queryGenreNames(uniqueIds, locale).toMutableMap()
        val missingIds = uniqueIds - namesMap.keys
        if (missingIds.isNotEmpty()) {
            namesMap.putAll(queryGenreNames(missingIds, fallbackLanguage(locale)))
        }

        genreIds.mapNotNull { gid ->
            namesMap[gid]?.let { gid to it }
        }
    }

    private fun queryGenreNames(genreIds: Collection<Int>, language: String): Map<Int, String> =
        MediaGenreDictionaryTable
            .select(MediaGenreDictionaryTable.genreId, MediaGenreDictionaryTable.name)
            .where {
                (MediaGenreDictionaryTable.genreId inList genreIds.toList()) and
                    (MediaGenreDictionaryTable.languageCode eq language)
            }
            .associate { it[MediaGenreDictionaryTable.genreId] to it[MediaGenreDictionaryTable.name] }

    suspend fun getMediaReleaseYears(mediaIds: Set<Uuid>): List<Int> = dbReadQuery {
        if (mediaIds.isEmpty()) return@dbReadQuery emptyList()

        mediaIds.chunked(SQL_CHUNK_SIZE).flatMap { chunk ->
            MediaTable
                .select(MediaTable.releaseYear)
                .where { (MediaTable.id inList chunk) and MediaTable.releaseYear.isNotNull() }
                .mapNotNull { it[MediaTable.releaseYear] }
        }
    }

    internal suspend fun getCreditsByRole(mediaIds: Set<Uuid>, role: String): List<PersonMediaCredit> = dbReadQuery {
        if (mediaIds.isEmpty()) return@dbReadQuery emptyList()

        mediaIds.chunked(SQL_CHUNK_SIZE).flatMap { chunk ->
            (MediaCreditTable innerJoin MediaPersonTable)
                .select(
                    MediaPersonTable.id,
                    MediaPersonTable.personId,
                    MediaCreditTable.mediaId,
                    MediaCreditTable.id
                )
                .where { (MediaCreditTable.mediaId inList chunk) and (MediaCreditTable.role eq role) }
                .map { row ->
                    PersonMediaCredit(
                        personUuid = row[MediaPersonTable.id].value,
                        tmdbPersonId = TmdbPersonId(row[MediaPersonTable.personId]),
                        mediaId = row[MediaCreditTable.mediaId].value,
                        creditId = row[MediaCreditTable.id].value
                    )
                }
        }
    }

    suspend fun findSelfCreditIds(creditIds: List<Uuid>): Set<Uuid> = dbReadQuery {
        if (creditIds.isEmpty()) return@dbReadQuery emptySet()

        val result = mutableSetOf<Uuid>()
        for (chunk in creditIds.chunked(SQL_CHUNK_SIZE)) {
            MediaCreditTranslationTable
                .select(MediaCreditTranslationTable.creditId, MediaCreditTranslationTable.characterName)
                .where {
                    (MediaCreditTranslationTable.creditId inList chunk) and
                        MediaCreditTranslationTable.characterName.isNotNull()
                }
                .forEach { row ->
                    val charName = row[MediaCreditTranslationTable.characterName]?.trim()?.lowercase()
                    if (charName != null && TMDB_SELF_CREDIT_MARKERS.any { charName.contains(it) }) {
                        result.add(row[MediaCreditTranslationTable.creditId].value)
                    }
                }
        }
        result
    }

    suspend fun getLocalizedPersonNames(personIds: List<Uuid>, locale: String): Map<Uuid, String> = dbReadQuery {
        if (personIds.isEmpty()) return@dbReadQuery emptyMap()

        val namesMap = mutableMapOf<Uuid, String>()
        for (chunk in personIds.chunked(SQL_CHUNK_SIZE)) {
            namesMap.putAll(queryPersonNames(chunk, locale))
            val missing = chunk.filterNot { namesMap.containsKey(it) }
            if (missing.isNotEmpty()) {
                namesMap.putAll(queryPersonNames(missing, fallbackLanguage(locale)))
            }
        }
        namesMap
    }

    private fun queryPersonNames(personIds: List<Uuid>, language: String): Map<Uuid, String> =
        MediaPersonTranslationTable
            .select(MediaPersonTranslationTable.personId, MediaPersonTranslationTable.name)
            .where {
                (MediaPersonTranslationTable.personId inList personIds) and
                    (MediaPersonTranslationTable.language eq language)
            }
            .associate { it[MediaPersonTranslationTable.personId].value to it[MediaPersonTranslationTable.name] }

    suspend fun getPersonProfilePhotos(personIds: List<Uuid>): Map<Uuid, String> = dbReadQuery {
        if (personIds.isEmpty()) return@dbReadQuery emptyMap()

        val photosMap = mutableMapOf<Uuid, String>()
        for (chunk in personIds.chunked(SQL_CHUNK_SIZE)) {
            MediaImageTable
                .select(MediaImageTable.personId, MediaImageTable.url)
                .where {
                    (MediaImageTable.personId inList chunk) and
                        (MediaImageTable.imageType eq MediaImageType.PROFILE)
                }
                .forEach { row ->
                    val personId = row[MediaImageTable.personId]?.value ?: return@forEach
                    val proxyUrl = row[MediaImageTable.url].toProxyImageUrl(PROFILE_IMAGE_SIZE) ?: return@forEach
                    photosMap[personId] = proxyUrl
                }
        }
        photosMap
    }

    private fun fallbackLanguage(locale: String): String =
        if (locale != LOCALE_RU) LOCALE_RU else LOCALE_EN

    private companion object {
        const val SQL_CHUNK_SIZE = 400
        const val LOCALE_RU = "ru"
        const val LOCALE_EN = "en"
        const val PROFILE_IMAGE_SIZE = "w185"
    }
}
