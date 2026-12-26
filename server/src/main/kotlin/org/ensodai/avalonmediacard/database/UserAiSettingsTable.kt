package org.ensodai.avalonmediacard.database

import org.ensodai.avalonmediacard.contract.model.AiProviderType
import org.jetbrains.exposed.v1.core.ReferenceOption

object UserAiSettingsTable : BaseUuidTable("user_ai_settings") {
    val userId = uuid("user_id").uniqueIndex().references(UserTable.id, onDelete = ReferenceOption.CASCADE)
    val provider = enumerationByName("provider", COL_LEN_KEY, AiProviderType::class)
    val apiKey = varchar("api_key", COL_LEN_URL).nullable()
    val serviceAccountJson = text("service_account_json").nullable()
    val vertexLocation = varchar("vertex_location", COL_LEN_HASH).nullable()
    val fastModel = varchar("fast_model", COL_LEN_TOKEN).nullable()
    val balancedModel = varchar("balanced_model", COL_LEN_TOKEN).nullable()
    val deepModel = varchar("deep_model", COL_LEN_TOKEN).nullable()
    val criticModel = varchar("critic_model", COL_LEN_TOKEN).nullable()
}

