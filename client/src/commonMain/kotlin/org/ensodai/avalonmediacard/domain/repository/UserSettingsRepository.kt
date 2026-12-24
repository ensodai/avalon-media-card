package org.ensodai.avalonmediacard.domain.repository

import kotlinx.coroutines.flow.Flow
import org.ensodai.avalonmediacard.contract.model.UserSettingsDto
import org.ensodai.avalonmediacard.domain.model.LanguageCode

interface UserSettingsRepository {
    val language: Flow<String>
    val cachedLanguage: LanguageCode
    suspend fun getUserSettings(): UserSettingsDto
    suspend fun updateUserSettings(settings: UserSettingsDto): Boolean
}
