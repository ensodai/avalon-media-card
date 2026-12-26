package org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.admin.GlobalIntegrationSettingsDto
import org.ensodai.avalonmediacard.data.repository.AdminRepository
import org.koin.core.annotation.Factory

@Factory
class GetGlobalIntegrationSettingsUseCase(private val adminRepository: AdminRepository) {
    suspend operator fun invoke(): Result<GlobalIntegrationSettingsDto> {
        return suspendRunCatching {
            val result = adminRepository.getGlobalIntegrationSettings()
            result
        }
    }
}
