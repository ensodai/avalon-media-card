package org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase

import org.ensodai.avalonmediacard.contract.admin.AdminActionResponse
import org.ensodai.avalonmediacard.data.repository.AdminRepository
import org.ensodai.avalonmediacard.domain.model.OptionalPasswordRaw
import org.ensodai.avalonmediacard.domain.model.OptionalServiceLogin
import org.ensodai.avalonmediacard.domain.model.ServerHost
import org.koin.core.annotation.Factory

@Factory
class TestTorrServerConnectionUseCase(private val adminRepository: AdminRepository) {
    suspend operator fun invoke(
        host: ServerHost,
        login: OptionalServiceLogin,
        password: OptionalPasswordRaw
    ): Result<AdminActionResponse> {
        return try {
            val response = adminRepository.testTorrServerConnection(
                host.value,
                (login as? OptionalServiceLogin.Present)?.value?.value,
                (password as? OptionalPasswordRaw.Present)?.value?.value
            )
            Result.success(response)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
