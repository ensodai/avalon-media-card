package org.ensodai.avalonmediacard.database

import org.ensodai.avalonmediacard.contract.model.AiProviderType
import org.jetbrains.exposed.v1.core.ReferenceOption

object UserAiSettingsTable : BaseUuidTable("user_ai_settings") {
    val userId = uuid("user_id").uniqueIndex().references(UserTable.id, onDelete = ReferenceOption.CASCADE)
    val provider = enumerationByName("provider", 32, AiProviderType::class)
    val apiKey = varchar("api_key", 512).nullable()
    val serviceAccountJson = text("service_account_json").nullable()
    val vertexLocation = varchar("vertex_location", 64).nullable()
    val fastModel = varchar("fast_model", 128).nullable()
    val balancedModel = varchar("balanced_model", 128).nullable()
    val deepModel = varchar("deep_model", 128).nullable()
    val criticModel = varchar("critic_model", 128).nullable()
}

