package org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase

import org.ensodai.avalonmediacard.contract.admin.AdminActionResponse
import org.ensodai.avalonmediacard.contract.admin.UpdateTmdbProxyRequest
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.data.repository.AdminSystemRepository
import org.koin.core.annotation.Factory

@Factory
class UpdateTmdbProxySettingUseCase(private val adminRepository: AdminSystemRepository) {
    suspend operator fun invoke(request: UpdateTmdbProxyRequest): Result<AdminActionResponse> =
        suspendRunCatching { adminRepository.updateTmdbProxySetting(request) }
}
