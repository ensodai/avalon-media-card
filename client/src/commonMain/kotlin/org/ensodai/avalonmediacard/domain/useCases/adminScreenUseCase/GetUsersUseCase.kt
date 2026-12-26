package org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.admin.UserDto
import org.ensodai.avalonmediacard.data.repository.AdminUsersRepository
import org.koin.core.annotation.Single

@Single
class GetUsersUseCase(private val adminRepository: AdminUsersRepository) {
    suspend operator fun invoke(): Result<List<UserDto>> {
        return suspendRunCatching {
            val users = adminRepository.getUsers()
            users
        }
    }
}
