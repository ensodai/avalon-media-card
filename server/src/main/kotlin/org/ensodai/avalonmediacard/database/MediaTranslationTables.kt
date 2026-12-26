package org.ensodai.avalonmediacard.database

import org.ensodai.avalonmediacard.contract.model.MediaImageType
import org.jetbrains.exposed.v1.core.ReferenceOption

object MediaImageTable : BaseUuidTable("media_images") {
    val mediaId = reference("media_id", MediaTable, onDelete = ReferenceOption.CASCADE)
    val seasonId = reference("season_id", MediaSeasonTable, onDelete = ReferenceOption.CASCADE).nullable()
    val episodeId = reference("episode_id", MediaEpisodeTable, onDelete = ReferenceOption.CASCADE).nullable()
    val personId = reference("person_id", MediaPersonTable, onDelete = ReferenceOption.CASCADE).nullable()
    val imageType = enumerationByName("image_type", COL_LEN_CODE, MediaImageType::class)
    val language = varchar("language", COL_LEN_LOCALE).nullable()
    val url = text("url")

    init {
        index(false, personId, imageType)
    }
}

object MediaTranslationTable : BaseUuidTable("media_translations") {
    val mediaId = reference("media_id", MediaTable, onDelete = ReferenceOption.CASCADE)
    val language = varchar("language", COL_LEN_LOCALE)
    val title = varchar("title", COL_LEN_STANDARD)
    val originalTitle = varchar("original_title", COL_LEN_STANDARD).nullable()
    val overview = text("overview").nullable()

    init {
        uniqueIndex(mediaId, language)
    }
}

object MediaSeasonTranslationTable : BaseUuidTable("season_translations") {
    val seasonId = reference("season_id", MediaSeasonTable, onDelete = ReferenceOption.CASCADE)
    val language = varchar("language", COL_LEN_LOCALE)
    val name = varchar("name", COL_LEN_STANDARD).nullable()
    val overview = text("overview").nullable()

    init {
        uniqueIndex(seasonId, language)
    }
}

object MediaEpisodeTranslationTable : BaseUuidTable("episode_translations") {
    val episodeId = reference("episode_id", MediaEpisodeTable, onDelete = ReferenceOption.CASCADE)
    val language = varchar("language", COL_LEN_LOCALE)
    val name = varchar("name", COL_LEN_STANDARD).nullable()
    val overview = text("overview").nullable()

    init {
        uniqueIndex(episodeId, language)
    }
}

object MediaPersonTranslationTable : BaseUuidTable("person_translations") {
    val personId = reference("person_id", MediaPersonTable, onDelete = ReferenceOption.CASCADE)
    val language = varchar("language", COL_LEN_LOCALE)
    val name = varchar("name", COL_LEN_STANDARD)
    val biography = text("biography").nullable()

    init {
        uniqueIndex(personId, language)
    }
}

object MediaCreditTranslationTable : BaseUuidTable("credit_translations") {
    val creditId = reference("credit_id", MediaCreditTable, onDelete = ReferenceOption.CASCADE)
    val language = varchar("language", COL_LEN_LOCALE)
    val characterName = varchar("character_name", COL_LEN_STANDARD).nullable()

    init {
        uniqueIndex(creditId, language)
    }
}
