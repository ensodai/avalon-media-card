package org.ensodai.avalonmediacard.plugins.torrserver.data.repository

import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalUserId
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrSettingKey
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrSettingValue
import org.ensodai.avalonmediacard.plugins.torrserver.domain.repository.SettingsRepository

class SettingsRepositoryImpl(
    private val context: PluginContext
) : SettingsRepository {

    override suspend fun saveGlobalSetting(key: TorrSettingKey, value: TorrSettingValue) {
        context.settings.setString(key.value, value.value)
    }

    override suspend fun saveUserSetting(
        user: TorrOptionalUserId.Identified,
        key: TorrSettingKey,
        value: TorrSettingValue
    ) {
        context.userSettings.setString(user.userId, key.value, value.value)
    }
}
