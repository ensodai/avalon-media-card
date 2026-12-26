package org.ensodai.avalonmediacard.database

object MediaPersonTable : BaseUuidTable("people") {
    val personId = varchar("person_id", COL_LEN_MEDIUM).uniqueIndex() // ID из TMDB
}
