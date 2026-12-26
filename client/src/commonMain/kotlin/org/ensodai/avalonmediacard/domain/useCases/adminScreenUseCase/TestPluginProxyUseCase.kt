package org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.admin.AdminActionResponse
import org.ensodai.avalonmediacard.contract.admin.TestPluginProxyRequest
import org.ensodai.avalonmediacard.data.repository.AdminSystemRepository
import org.koin.core.annotation.Factory

@Factory
class TestPluginProxyUseCase(private val adminRepository: AdminSystemRepository) {
    suspend operator fun invoke(request: TestPluginProxyRequest): Result<AdminActionResponse> {
        return suspendRunCatching {
            val response = adminRepository.testPluginProxy(request)
            response
        }
    }
}
