package org.ensodai.avalonmediacard.repository

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.UserInfo
import org.ensodai.avalonmediacard.contract.model.UserRole
import org.ensodai.avalonmediacard.contract.model.UserStatus
import org.ensodai.avalonmediacard.database.UserTable
import org.ensodai.avalonmediacard.database.dbQuery
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.koin.core.annotation.Single

@Single
class UserRepository {

    suspend fun createUser(
        username: String,
        passwordHash: String,
        role: UserRole = UserRole.USER,
        status: UserStatus = UserStatus.ACTIVE
    ): Uuid = dbQuery {
        val newId = Uuid.random()
        UserTable.insert {
            it[id] = newId
            it[UserTable.username] = username
            it[UserTable.passwordHash] = passwordHash
            it[UserTable.role] = role
            it[UserTable.status] = status
        }
        newId
    }

    suspend fun findByUsername(username: String): UserInfo? = dbQuery {
        UserTable.selectAll()
            .where { UserTable.username eq username }
            .map { it.toUserInfo() }
            .firstOrNull()
    }

    suspend fun getAllUsers(): List<UserInfo> = dbQuery {
        UserTable.selectAll().map { it.toUserInfo() }
    }

    suspend fun findById(id: Uuid): UserInfo? = dbQuery {
        UserTable.selectAll()
            .where { UserTable.id eq id }
            .map { it.toUserInfo() }
            .firstOrNull()
    }

    suspend fun getPasswordHashByUsername(username: String): String? = dbQuery {
        UserTable.selectAll()
            .where { UserTable.username eq username }
            .map { it[UserTable.passwordHash] }
            .firstOrNull()
    }

    suspend fun updatePasswordHash(username: String, newPasswordHash: String): Unit = dbQuery {
        UserTable.update({ UserTable.username eq username }) {
            it[passwordHash] = newPasswordHash
        }
    }

    suspend fun updatePasswordHashById(id: Uuid, newPasswordHash: String): Boolean = dbQuery {
        UserTable.update({ UserTable.id eq id }) { it[passwordHash] = newPasswordHash } > 0
    }

    suspend fun updateStatus(id: Uuid, newStatus: UserStatus): Boolean = dbQuery {
        UserTable.update({ UserTable.id eq id }) { it[status] = newStatus } > 0
    }

    suspend fun updateRole(id: Uuid, newRole: UserRole): Boolean = dbQuery {
        UserTable.update({ UserTable.id eq id }) { it[role] = newRole } > 0
    }

    suspend fun deleteUser(id: Uuid): Boolean = dbQuery {
        UserTable.deleteWhere { UserTable.id eq id } > 0
    }
}
