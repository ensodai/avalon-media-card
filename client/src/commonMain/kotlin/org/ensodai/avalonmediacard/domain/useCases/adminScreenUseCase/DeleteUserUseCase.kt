package org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.data.repository.AdminUsersRepository
import org.koin.core.annotation.Single

@Single
class DeleteUserUseCase(private val adminRepository: AdminUsersRepository) {
    suspend operator fun invoke(userId: UserId): Result<Unit> {
        return suspendRunCatching {
            val response = adminRepository.deleteUser(userId)
            if (response.success) {
                Result.success(Unit)
            } else {
                Result.failure(Exception(response.error ?: "Unknown error"))
            }
        }.fold(onSuccess = { it }, onFailure = { Result.failure(it) })
    }
}
