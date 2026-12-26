package org.ensodai.avalonmediacard.database

import org.jetbrains.exposed.v1.core.ReferenceOption


object UserFeedSectionCacheTable : BaseUuidTable("user_feed_section_cache") {
    val userId = reference("user_id", UserTable, onDelete = ReferenceOption.CASCADE)
    val scope = varchar("scope", COL_LEN_KEY)
    val language = varchar("language", COL_LEN_LOCALE)
    val sectionsJson = text("sections_json")

    init {
        uniqueIndex("user_feed_section_cache_user_scope_lang", userId, scope, language)
    }
}
