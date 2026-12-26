package org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.admin.UpdateGlobalIntegrationSettingsRequest
import org.ensodai.avalonmediacard.data.repository.AdminRepository
import org.koin.core.annotation.Factory

@Factory
class UpdateGlobalIntegrationSettingsUseCase(private val adminRepository: AdminRepository) {
    suspend operator fun invoke(request: UpdateGlobalIntegrationSettingsRequest): Result<Unit> {
        return suspendRunCatching {
            val response = adminRepository.updateGlobalIntegrationSettings(request)
            if (response.success) {
                Result.success(Unit)
            } else {
                Result.failure(Exception(response.error ?: "Unknown error"))
            }
        }.fold(onSuccess = { it }, onFailure = { Result.failure(it) })
    }
}
