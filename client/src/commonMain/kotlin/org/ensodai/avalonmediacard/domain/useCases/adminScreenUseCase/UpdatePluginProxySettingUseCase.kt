package org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.admin.AdminActionResponse
import org.ensodai.avalonmediacard.contract.admin.UpdatePluginProxyRequest
import org.ensodai.avalonmediacard.data.repository.AdminSystemRepository
import org.koin.core.annotation.Factory

@Factory
class UpdatePluginProxySettingUseCase(private val adminRepository: AdminSystemRepository) {
    suspend operator fun invoke(request: UpdatePluginProxyRequest): Result<AdminActionResponse> {
        return suspendRunCatching {
            val response = adminRepository.updatePluginProxySetting(request)
            response
        }
    }
}
