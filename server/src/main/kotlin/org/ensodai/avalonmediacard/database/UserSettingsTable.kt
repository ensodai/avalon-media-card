package org.ensodai.avalonmediacard.database

object UserSettingsTable : BaseUuidTable("user_settings") {
    val userId = uuid("user_id").uniqueIndex()
    val locale = varchar("locale", COL_LEN_LOCALE).default("ru")
    val posterLanguage = varchar("poster_language", COL_LEN_CODE).nullable()
    val titleMode = varchar("title_mode", COL_LEN_CODE).default("LOCALIZED")
    val overviewLanguage = varchar("overview_language", COL_LEN_CODE).nullable()
    val tmdbReadToken = varchar("tmdb_read_token", COL_LEN_URL).nullable()
}
