package org.ensodai.avalonmediacard.database

import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.sync.SyncAction
import org.ensodai.avalonmediacard.contract.sync.SyncStatus
import org.jetbrains.exposed.v1.datetime.timestamp


object UserMediaSyncQueueTable : BaseUuidTable("user_media_sync_queue") {
    val userId = uuid("user_id")
    val mediaType = enumerationByName("media_type", COL_LEN_CODE, MediaType::class)
    val mediaId = reference("media_id", MediaTable)
    val service = varchar("service", COL_LEN_SHORT)
    val action = enumerationByName("action", COL_LEN_SHORT, SyncAction::class)
    val progressSeconds = long("progress_seconds").nullable()
    val durationSeconds = long("duration_seconds").nullable()
    val rating = integer("rating").nullable()
    val episodeId = reference("episode_id", MediaEpisodeTable).nullable()
    val status = enumerationByName("status", COL_LEN_CODE, SyncStatus::class).default(SyncStatus.PENDING)
    val attempts = integer("attempts").default(0)
    val lastAttemptAt = timestamp("last_attempt_at").nullable()
}
