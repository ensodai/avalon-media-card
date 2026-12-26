package org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.contract.model.UserStatus
import org.ensodai.avalonmediacard.data.repository.AdminUsersRepository
import org.koin.core.annotation.Single

@Single
class UpdateUserStatusUseCase(private val adminRepository: AdminUsersRepository) {
    suspend operator fun invoke(userId: UserId, status: UserStatus): Result<Unit> {
        return suspendRunCatching {
            val response = adminRepository.updateUserStatus(userId, status)
            if (response.success) {
                Result.success(Unit)
            } else {
                Result.failure(Exception(response.error ?: "Unknown error"))
            }
        }.fold(onSuccess = { it }, onFailure = { Result.failure(it) })
    }
}
