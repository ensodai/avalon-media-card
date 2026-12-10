package org.ensodai.avalonmediacard.data.repository

import org.ensodai.avalonmediacard.contract.admin.AdminActionResponse
import org.ensodai.avalonmediacard.contract.admin.CreateUserRequest
import org.ensodai.avalonmediacard.contract.admin.UserDto
import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.contract.model.UserRole
import org.ensodai.avalonmediacard.contract.model.UserStatus
import org.ensodai.avalonmediacard.contract.rpc.AdminRpcService
import org.koin.core.annotation.Single

@Single
class AdminUsersRepository(private val adminRpcService: AdminRpcService) {
    suspend fun createUser(request: CreateUserRequest): AdminActionResponse =
        adminRpcService.createUser(request)

    suspend fun getUsers(): List<UserDto> = adminRpcService.getUsers()

    suspend fun updateUserStatus(userId: UserId, status: UserStatus): AdminActionResponse =
        adminRpcService.updateUserStatus(userId, status)

    suspend fun updateUserRole(userId: UserId, role: UserRole): AdminActionResponse =
        adminRpcService.updateUserRole(userId, role)

    suspend fun resetUserPassword(userId: UserId, newPasswordRaw: String): AdminActionResponse =
        adminRpcService.resetUserPassword(userId, newPasswordRaw)

    suspend fun deleteUser(userId: UserId): AdminActionResponse =
        adminRpcService.deleteUser(userId)
}
