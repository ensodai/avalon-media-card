package org.ensodai.avalonmediacard.database

import org.ensodai.avalonmediacard.contract.model.ClickstreamContext
import org.ensodai.avalonmediacard.contract.model.ClickstreamEventType
import org.ensodai.avalonmediacard.contract.model.ClickstreamTargetType


object UserClickstreamTable : BaseUuidTable("user_clickstream") {
    val userId = uuid("user_id").index()
    val eventType = enumerationByName("event_type", COL_LEN_SHORT, ClickstreamEventType::class)
    val targetType = enumerationByName("target_type", COL_LEN_SHORT, ClickstreamTargetType::class).nullable()
    val targetId = varchar("target_id", COL_LEN_URL).nullable()
    val context = enumerationByName("context", COL_LEN_SHORT, ClickstreamContext::class)
    val dwellTimeMs = long("dwell_time_ms").default(0)
    val payload = text("payload").nullable()
}
