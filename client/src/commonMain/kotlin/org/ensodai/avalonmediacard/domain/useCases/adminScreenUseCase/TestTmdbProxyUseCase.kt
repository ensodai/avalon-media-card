package org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase

import org.ensodai.avalonmediacard.contract.admin.AdminActionResponse
import org.ensodai.avalonmediacard.contract.admin.TestTmdbProxyRequest
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.data.repository.AdminSystemRepository
import org.koin.core.annotation.Factory

@Factory
class TestTmdbProxyUseCase(private val adminRepository: AdminSystemRepository) {
    suspend operator fun invoke(request: TestTmdbProxyRequest): Result<AdminActionResponse> =
        suspendRunCatching { adminRepository.testTmdbProxy(request) }
}
