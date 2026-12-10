package org.ensodai.avalonmediacard.feature.catalog.infrastructure.media

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.classification.AnimeClassificationEngine
import org.ensodai.avalonmediacard.contract.classification.AnimeSubType
import org.ensodai.avalonmediacard.contract.model.ActorMetadata
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.GenreMetadata
import org.ensodai.avalonmediacard.contract.model.KeywordMetadata
import org.ensodai.avalonmediacard.contract.model.MediaImageType
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.model.SeasonMetadata
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.contract.utils.toProxyImageUrl
import org.ensodai.avalonmediacard.database.MediaCountryTable
import org.ensodai.avalonmediacard.database.MediaCreditTable
import org.ensodai.avalonmediacard.database.MediaCreditTranslationTable
import org.ensodai.avalonmediacard.database.MediaEpisodeTable
import org.ensodai.avalonmediacard.database.MediaEpisodeTranslationTable
import org.ensodai.avalonmediacard.database.MediaGenreTable
import org.ensodai.avalonmediacard.database.MediaImageTable
import org.ensodai.avalonmediacard.database.MediaKeywordTable
import org.ensodai.avalonmediacard.database.MediaPersonTable
import org.ensodai.avalonmediacard.database.MediaPersonTranslationTable
import org.ensodai.avalonmediacard.database.MediaSeasonTable
import org.ensodai.avalonmediacard.database.MediaSeasonTranslationTable
import org.ensodai.avalonmediacard.database.MediaTable
import org.ensodai.avalonmediacard.database.MediaTranslationTable
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.CountryBackfillTarget
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.dao.id.EntityID


internal data class CreditsBundle(
    val creditsByMediaId: Map<EntityID<Uuid>, List<ResultRow>>,
    val persons: Map<EntityID<Uuid>, ResultRow>,
    val personTranslations: Map<EntityID<Uuid>, List<ResultRow>>,
    val creditTranslations: Map<EntityID<Uuid>, List<ResultRow>>,
    val personImages: Map<EntityID<Uuid>, ResultRow>
)

internal data class SeasonsBundle(
    val seasonsByMediaId: Map<EntityID<Uuid>, List<ResultRow>>,
    val seasonTranslations: Map<EntityID<Uuid>, List<ResultRow>>,
    val seasonImages: Map<EntityID<Uuid>, ResultRow>
)

internal data class MediaCatalogBundle(
    val translations: Map<EntityID<Uuid>, List<ResultRow>>,
    val images: Map<EntityID<Uuid>, List<ResultRow>>,
    val genres: Map<EntityID<Uuid>, List<ResultRow>>,
    val keywords: Map<EntityID<Uuid>, List<ResultRow>>,
    val countries: Map<EntityID<Uuid>, List<ResultRow>>,
    val genreDict: Map<String, String>
)

internal data class AssembledMediaResult(
    val metadata: MediaMetadata,
    val reclassifiedSubType: AnimeSubType?
)

/**
 * Общие мапперы строк Exposed для каталога медиа, сезонов, эпизодов и персон.
 */
internal object MediaCatalogRowMapper {
    const val ROLE_DIRECTOR = "Director"
    const val ROLE_ACTOR = "Actor"

    private const val DEFAULT_LANG = "ru"
    private const val FALLBACK_LANG = "en"
    private const val ANIMATION_GENRE_ID = 16
    private const val UNKNOWN_GENRE_NAME = "Unknown"
    private const val POSTER_SIZE = "w342"
    private const val BACKDROP_SIZE = "w1280"
    private const val PROFILE_SIZE = "w185"

    fun normalizeLang(language: String?): String {
        val normalized = if (language.isNullOrBlank()) {
            DEFAULT_LANG
        } else {
            val code = language.lowercase().substringBefore("-").substringBefore("_")
            if (code == DEFAULT_LANG || code == FALLBACK_LANG) code else DEFAULT_LANG
        }
        return normalized
    }

    fun assembleMediaMetadata(
        mediaRow: ResultRow,
        normLang: String,
        catalogBundle: MediaCatalogBundle,
        creditsBundle: CreditsBundle,
        seasonsBundle: SeasonsBundle
    ): AssembledMediaResult? {
        val id = mediaRow[MediaTable.id]
        val trans = catalogBundle.translations[id]
            .orEmpty()
            .firstOrNull { normalizeLang(it[MediaTranslationTable.language]) == normLang }
            ?: return null

        val genres = mapGenreRows(catalogBundle.genres[id].orEmpty(), catalogBundle.genreDict)
        val keywords = mapKeywordRows(catalogBundle.keywords[id].orEmpty())
        val currentSubType = mediaRow[MediaTable.animeSubType]
        val resolvedSubType = resolveAnimeSubType(currentSubType, genres, keywords, trans)
        val seasons = mapSeasons(seasonsBundle.seasonsByMediaId[id].orEmpty(), seasonsBundle, normLang)
        val credits = creditsBundle.creditsByMediaId[id].orEmpty()
        val dir = mapDirector(credits, creditsBundle, normLang)
        val images = catalogBundle.images[id].orEmpty()

        val metadata = MediaMetadata(
            title = trans[MediaTranslationTable.title],
            originalTitle = trans[MediaTranslationTable.originalTitle],
            imdbId = mediaRow[MediaTable.imdbId],
            description = trans[MediaTranslationTable.overview],
            posterUrl = pickLocalizedImage(images, MediaImageType.POSTER, normLang, POSTER_SIZE),
            backgroundUrl = pickLocalizedImage(images, MediaImageType.BACKDROP, normLang, BACKDROP_SIZE),
            rating = mediaRow[MediaTable.tmdbRating]?.toString(),
            genres = genres,
            keywords = keywords,
            productionCountries = catalogBundle.countries[id].orEmpty().map { it[MediaCountryTable.countryCode] },
            releaseDate = mediaRow[MediaTable.releaseYear]?.toString(),
            status = mediaRow[MediaTable.status],
            director = dir.first,
            directorId = dir.second,
            directorImageUrl = dir.third,
            cast = mapCast(credits, creditsBundle, normLang),
            seasons = seasons,
            numberOfSeasons = seasons.count { it.seasonNumber > 0 }.takeIf { it > 0 } ?: seasons.size.takeIf { it > 0 },
            animeSubType = resolvedSubType
        )
        return AssembledMediaResult(metadata, resolvedSubType.takeIf { it != currentSubType })
    }

    fun toEpisodeItem(epRow: ResultRow, translation: ResultRow?, image: ResultRow?): EpisodeItem =
        EpisodeItem(
            id = epRow[MediaEpisodeTable.id].value.toString(),
            episodeNumber = epRow[MediaEpisodeTable.episodeNumber],
            name = translation?.get(MediaEpisodeTranslationTable.name) ?: "",
            overview = translation?.get(MediaEpisodeTranslationTable.overview),
            stillUrl = image?.get(MediaImageTable.url),
            airDate = epRow[MediaEpisodeTable.airDate],
            runtime = epRow[MediaEpisodeTable.runtime],
            voteAverage = null,
            isWatched = false,
            userRating = null
        )

    fun toCountryBackfillTarget(row: ResultRow): CountryBackfillTarget {
        val rawType = row[MediaTable.mediaType]
        val entityType = if (rawType.equals(EntityType.TV.name, ignoreCase = true)) {
            EntityType.TV
        } else {
            EntityType.MOVIE
        }
        return CountryBackfillTarget(
            mediaId = row[MediaTable.id].value,
            mediaType = entityType,
            externalId = row[MediaTable.externalId]
        )
    }

    private fun resolveAnimeSubType(
        current: AnimeSubType,
        genres: List<GenreMetadata>,
        keywords: List<KeywordMetadata>,
        trans: ResultRow
    ): AnimeSubType {
        if (current != AnimeSubType.NOT_ANIME || genres.none { it.id == ANIMATION_GENRE_ID }) {
            return current
        }
        val recheck = AnimeClassificationEngine.analyze(
            genres = genres.map { it.id },
            keywords = keywords.map { it.name },
            originalTitle = trans[MediaTranslationTable.originalTitle],
            title = trans[MediaTranslationTable.title]
        )
        return if (recheck.isAnime) recheck.subType else current
    }

    private fun pickLocalizedImage(
        images: List<ResultRow>,
        type: MediaImageType,
        normLang: String,
        size: String
    ): String? {
        val localized = images.firstOrNull {
            it[MediaImageTable.imageType] == type && normalizeLang(it[MediaImageTable.language]) == normLang
        }
        val row = localized ?: images.firstOrNull { it[MediaImageTable.imageType] == type }
        return row?.get(MediaImageTable.url)?.toProxyImageUrl(size)
    }

    private fun mapDirector(
        credits: List<ResultRow>,
        bundle: CreditsBundle,
        normLang: String
    ): Triple<String?, String?, String?> {
        val directorRow = credits.firstOrNull { it[MediaCreditTable.role] == ROLE_DIRECTOR }
            ?: return Triple(null, null, null)
        val personId = directorRow[MediaCreditTable.personId]
        val transList = bundle.personTranslations[personId].orEmpty()
        val trans = transList.firstOrNull { normalizeLang(it[MediaPersonTranslationTable.language]) == normLang }
            ?: transList.firstOrNull()
        val name = trans?.get(MediaPersonTranslationTable.name)
        val externalId = bundle.persons[personId]?.get(MediaPersonTable.personId)
        val imageUrl = bundle.personImages[personId]?.get(MediaImageTable.url)?.toProxyImageUrl(PROFILE_SIZE)
        return Triple(name, externalId, imageUrl)
    }

    private fun mapCast(
        credits: List<ResultRow>,
        bundle: CreditsBundle,
        normLang: String
    ): List<ActorMetadata> = credits
        .filter { it[MediaCreditTable.role] == ROLE_ACTOR }
        .mapNotNull { creditRow ->
            val personEntityId = creditRow[MediaCreditTable.personId]
            val creditEntityId = creditRow[MediaCreditTable.id]
            val personRow = bundle.persons[personEntityId] ?: return@mapNotNull null
            val externalPersonId = personRow[MediaPersonTable.personId]
            val (actorName, originalName) = resolvePersonNames(
                translations = bundle.personTranslations[personEntityId].orEmpty(),
                normLang = normLang,
                fallbackName = externalPersonId
            )
            val creditTranslations = bundle.creditTranslations[creditEntityId].orEmpty()
            val characterTrans = creditTranslations
                .firstOrNull { normalizeLang(it[MediaCreditTranslationTable.language]) == normLang }
                ?: creditTranslations.firstOrNull()

        val profileUrl = bundle.personImages[personEntityId]
            ?.get(MediaImageTable.url)
            ?.toProxyImageUrl(PROFILE_SIZE)
        ActorMetadata(
            name = actorName,
            originalName = originalName,
            character = characterTrans?.get(MediaCreditTranslationTable.characterName),
            profileUrl = profileUrl,
            id = externalPersonId
        )
    }

    private fun resolvePersonNames(
        translations: List<ResultRow>,
        normLang: String,
        fallbackName: String
    ): Pair<String, String> {
        val localized = translations.firstOrNull {
            normalizeLang(it[MediaPersonTranslationTable.language]) == normLang
        } ?: translations.firstOrNull()
        val english = translations.firstOrNull {
            normalizeLang(it[MediaPersonTranslationTable.language]) == FALLBACK_LANG
        }
        val actorName = localized?.get(MediaPersonTranslationTable.name)
            ?: english?.get(MediaPersonTranslationTable.name)
            ?: fallbackName
        val originalName = english?.get(MediaPersonTranslationTable.name) ?: actorName
        return actorName to originalName
    }

    private fun mapSeasons(
        seasonRows: List<ResultRow>,
        bundle: SeasonsBundle,
        normLang: String
    ): List<SeasonMetadata> = seasonRows
        .map { row ->
            val seasonId = row[MediaSeasonTable.id]
            val translations = bundle.seasonTranslations[seasonId].orEmpty()
            val trans = translations
                .firstOrNull { normalizeLang(it[MediaSeasonTranslationTable.language]) == normLang }
                ?: translations.firstOrNull()
            SeasonMetadata(
                id = seasonId.value.toString(),
                seasonNumber = row[MediaSeasonTable.seasonNumber],
                name = trans?.get(MediaSeasonTranslationTable.name) ?: "Season ${row[MediaSeasonTable.seasonNumber]}",
                overview = trans?.get(MediaSeasonTranslationTable.overview),
                posterUrl = bundle.seasonImages[seasonId]?.get(MediaImageTable.url)?.toProxyImageUrl(POSTER_SIZE),
                episodeCount = row[MediaSeasonTable.episodeCount] ?: 0,
                airDate = row[MediaSeasonTable.airDate]
            )
        }
        .sortedBy { it.seasonNumber }
}

private const val UNKNOWN_GENRE_DISPLAY = "Unknown"

private fun mapGenreRows(rows: List<ResultRow>, genreDict: Map<String, String>): List<GenreMetadata> =
    rows.map { row ->
        val genreId = row[MediaGenreTable.genreId]
        GenreMetadata(
            id = genreId,
            name = genreDict[genreId.toString()] ?: UNKNOWN_GENRE_DISPLAY
        )
    }

private fun mapKeywordRows(rows: List<ResultRow>): List<KeywordMetadata> =
    rows.map { KeywordMetadata(id = it[MediaKeywordTable.keywordId], name = it[MediaKeywordTable.keywordName]) }
        .filter { it.id != 0 }
