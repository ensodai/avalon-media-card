package org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.admin.PluginProxySettingDto
import org.ensodai.avalonmediacard.data.repository.AdminSystemRepository
import org.koin.core.annotation.Factory

@Factory
class GetPluginProxySettingsUseCase(private val adminRepository: AdminSystemRepository) {
    suspend operator fun invoke(): Result<List<PluginProxySettingDto>> {
        return suspendRunCatching {
            val settings = adminRepository.getPluginProxySettings()
            settings
        }
    }
}
