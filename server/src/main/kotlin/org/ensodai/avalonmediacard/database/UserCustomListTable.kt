package org.ensodai.avalonmediacard.database

import org.ensodai.avalonmediacard.contract.model.IntegrationService


private const val ICON_NAME_COLUMN_LENGTH = 64

object UserCustomListTable : BaseUuidTable("user_custom_lists") {
    val userId = uuid("user_id")
    val service = enumerationByName("service", COL_LEN_SHORT, IntegrationService::class)
        .default(IntegrationService.TRAKT)
    val externalListId = varchar("external_list_id", COL_LEN_MEDIUM)
    val slug = varchar("slug", COL_LEN_TITLE)
    val name = varchar("name", COL_LEN_LONG)
    val iconName = varchar("icon_name", ICON_NAME_COLUMN_LENGTH).nullable()
    val privacy = varchar("privacy", COL_LEN_CODE).default("private")
    val itemCount = integer("item_count").default(0)
    val isSynced = bool("is_synced").default(false)
}
