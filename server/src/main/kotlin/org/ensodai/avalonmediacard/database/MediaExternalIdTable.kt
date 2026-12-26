package org.ensodai.avalonmediacard.database

object MediaExternalIdTable : BaseUuidTable("media_external_ids") {
    val userMovieId = varchar("user_movie_id", COL_LEN_UUID)
    val externalSource = varchar("external_source", COL_LEN_SHORT)
    val externalId = varchar("external_id", COL_LEN_MEDIUM)
}
