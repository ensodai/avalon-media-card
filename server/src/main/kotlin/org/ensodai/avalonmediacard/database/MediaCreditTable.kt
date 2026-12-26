package org.ensodai.avalonmediacard.database

object MediaCreditTable : BaseUuidTable("credits") {
    val mediaId = reference("media_id", MediaTable)
    val personId = reference("person_id", MediaPersonTable)
    val role = varchar("role", COL_LEN_SHORT) // "Actor", "Director"

    init {
        index(false, mediaId)
        index(false, personId, role)
    }
}
