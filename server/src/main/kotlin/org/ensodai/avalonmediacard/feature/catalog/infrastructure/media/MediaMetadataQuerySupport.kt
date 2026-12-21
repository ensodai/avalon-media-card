package org.ensodai.avalonmediacard.feature.catalog.infrastructure.media

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.classification.AnimeSubType
import org.ensodai.avalonmediacard.database.MediaCountryTable
import org.ensodai.avalonmediacard.database.MediaGenreTable
import org.ensodai.avalonmediacard.database.MediaImageTable
import org.ensodai.avalonmediacard.database.MediaKeywordTable
import org.ensodai.avalonmediacard.database.MediaTable
import org.ensodai.avalonmediacard.database.MediaTranslationTable
import org.ensodai.avalonmediacard.database.dbWriteQuery
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

internal fun loadCatalogBundle(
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

internal suspend fun persistReclassifiedSubTypes(
    updates: List<Pair<EntityID<Uuid>, AnimeSubType>>
) = dbWriteQuery {
    updates.forEach { (id, subType) ->
        MediaTable.update({ MediaTable.id eq id }) {
            it[animeSubType] = subType
        }
    }
}
