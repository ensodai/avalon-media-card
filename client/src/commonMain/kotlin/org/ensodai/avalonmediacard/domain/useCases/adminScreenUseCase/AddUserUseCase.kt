package org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.admin.AdminActionResponse
import org.ensodai.avalonmediacard.contract.admin.CreateUserRequest
import org.ensodai.avalonmediacard.contract.model.UserRole
import org.ensodai.avalonmediacard.data.repository.AdminUsersRepository
import org.ensodai.avalonmediacard.domain.model.PasswordRaw
import org.ensodai.avalonmediacard.domain.model.Username
import org.koin.core.annotation.Single

@Single
class AddUserUseCase(private val adminRepository: AdminUsersRepository) {
    suspend operator fun invoke(
        username: Username,
        passwordRaw: PasswordRaw,
        role: UserRole
    ): Result<AdminActionResponse> {
        return suspendRunCatching {
            val request = CreateUserRequest(username.value, passwordRaw.value, role)
            val response = adminRepository.createUser(request)
            if (response.success) {
                Result.success(response)
            } else {
                Result.failure(Exception(response.error ?: "Failed to create user"))
            }
        }.fold(onSuccess = { it }, onFailure = { Result.failure(it) })
    }
}
