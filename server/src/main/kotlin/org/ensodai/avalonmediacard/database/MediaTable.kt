package org.ensodai.avalonmediacard.database

import org.ensodai.avalonmediacard.contract.classification.AnimeSubType


object MediaTable : BaseUuidTable("media") {
    val catalogId = varchar("catalog_id", COL_LEN_SHORT)
    val externalId = varchar("external_id", COL_LEN_MEDIUM)

    val mediaType = varchar("media_type", COL_LEN_CODE) // "movie" или "tv"
    val imdbId = varchar("imdb_id", COL_LEN_PROVIDER).nullable()
    val releaseYear = integer("release_year").nullable()
    val tmdbRating = double("tmdb_rating").nullable()
    val status = varchar("status", COL_LEN_SHORT).nullable()
    val animeSubType = enumerationByName("anime_sub_type", COL_LEN_PROVIDER, AnimeSubType::class)
        .default(AnimeSubType.NOT_ANIME)
    val countriesBackfilled = bool("countries_backfilled").default(false)

    init {
        uniqueIndex(catalogId, externalId, mediaType)
        index(false, imdbId)
    }
}
