package org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase

import org.ensodai.avalonmediacard.contract.admin.AdminActionResponse
import org.ensodai.avalonmediacard.data.repository.AdminRepository
import org.ensodai.avalonmediacard.domain.model.ServiceToken
import org.koin.core.annotation.Factory

@Factory
class TestTmdbConnectionUseCase(private val adminRepository: AdminRepository) {
    suspend operator fun invoke(token: ServiceToken): Result<AdminActionResponse> {
        return try {
            val response = adminRepository.testTmdbConnection(token.value)
            Result.success(response)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
