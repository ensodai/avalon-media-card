package org.ensodai.avalonmediacard.database

import org.jetbrains.exposed.v1.core.ReferenceOption


object SourceMappingTable : BaseUuidTable("source_mappings") {
    val sourceType = varchar("source_type", COL_LEN_HASH).default("torrserver").index()
    val sourceId = varchar("source_id", COL_LEN_PATH).index()
    val itemKey = text("item_key")

    val seasons = text("seasons").nullable()
    val episodes = text("episodes").nullable()

    val isAbsolute = bool("is_absolute").default(false)
    val isManual = bool("is_manual").default(false)
    val mediaId = reference("media_id", MediaTable, onDelete = ReferenceOption.SET_NULL).nullable().index()
    val fileIndex = integer("file_index").nullable()
    val fileSize = long("file_size").nullable()
    val streamUrl = text("stream_url").nullable()
    val quality = varchar("quality", COL_LEN_KEY).nullable()

    init {
        uniqueIndex(sourceId, itemKey)
    }
}
