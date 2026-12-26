package org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.admin.AdminActionResponse
import org.ensodai.avalonmediacard.data.repository.AdminRepository
import org.ensodai.avalonmediacard.domain.model.ApiKey
import org.ensodai.avalonmediacard.domain.model.ServiceUrl
import org.koin.core.annotation.Factory

@Factory
class TestProwlarrConnectionUseCase(private val adminRepository: AdminRepository) {
    suspend operator fun invoke(url: ServiceUrl, apiKey: ApiKey): Result<AdminActionResponse> {
        return suspendRunCatching {
            val response = adminRepository.testProwlarrConnection(url.value, apiKey.value)
            response
        }
    }
}
