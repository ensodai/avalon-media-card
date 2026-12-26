package org.ensodai.avalonmediacard.plugins.torrserver.domain.repository

import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalText
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalUserId
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrSettingKey
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrSettingValue

interface SettingsRepository {
    suspend fun saveGlobalSetting(key: TorrSettingKey, value: TorrSettingValue)
    suspend fun saveUserSetting(user: TorrOptionalUserId.Identified, key: TorrSettingKey, value: TorrSettingValue)
}

suspend fun SettingsRepository.saveSetting(
    user: TorrOptionalUserId,
    key: TorrSettingKey,
    value: TorrOptionalText
) {
    if (value is TorrOptionalText.Present) {
        val settingValue = TorrSettingValue(value.text.value)
        saveGlobalSetting(key, settingValue)
        if (user is TorrOptionalUserId.Identified) {
            saveUserSetting(user, key, settingValue)
        }
    }
}
