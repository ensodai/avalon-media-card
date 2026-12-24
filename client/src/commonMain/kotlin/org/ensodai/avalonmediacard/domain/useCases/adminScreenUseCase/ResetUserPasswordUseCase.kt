package org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase

import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.data.repository.AdminUsersRepository
import org.ensodai.avalonmediacard.domain.model.PasswordRaw
import org.koin.core.annotation.Single

@Single
class ResetUserPasswordUseCase(private val adminRepository: AdminUsersRepository) {
    suspend operator fun invoke(userId: UserId, newPasswordRaw: PasswordRaw): Result<Unit> {
        return try {
            val response = adminRepository.resetUserPassword(userId, newPasswordRaw.value)
            if (response.success) {
                Result.success(Unit)
            } else {
                Result.failure(Exception(response.error ?: "Unknown error"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
