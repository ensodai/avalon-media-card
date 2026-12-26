package org.ensodai.avalonmediacard.database

import org.jetbrains.exposed.v1.core.ReferenceOption


object UserIntegrationSettingsTable : BaseUuidTable("user_integration_settings") {
    val userId = reference("user_id", UserTable, onDelete = ReferenceOption.CASCADE)
    val pluginId = varchar("plugin_id", COL_LEN_TOKEN)
    val settingKey = varchar("setting_key", COL_LEN_STANDARD)
    val settingValue = text("setting_value").nullable()
}
