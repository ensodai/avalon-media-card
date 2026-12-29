package org.ensodai.avalonmediacard.repository

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.contract.model.UserInfo
import org.ensodai.avalonmediacard.contract.model.UserRole
import org.ensodai.avalonmediacard.contract.model.UserStatus
import org.ensodai.avalonmediacard.database.UserTable
import org.ensodai.avalonmediacard.database.dbQuery
import org.ensodai.avalonmediacard.database.dbReadQuery
import org.ensodai.avalonmediacard.database.dbWriteQuery
import org.ensodai.avalonmediacard.security.PasswordHasher
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.slf4j.LoggerFactory

private val adminBootstrapLogger = LoggerFactory.getLogger("AdminBootstrap")

suspend fun UserRepository.countTotalUsers(): Long = dbQuery {
    UserTable.selectAll().count()
}

suspend fun UserRepository.countActiveUsers(): Long = dbQuery {
    UserTable.selectAll().where { UserTable.status eq UserStatus.ACTIVE }.count()
}

suspend fun UserRepository.hasAnyAdmin(): Boolean = dbReadQuery {
    UserTable.selectAll()
        .where { UserTable.role eq UserRole.ADMIN }
        .limit(1)
        .any()
}

suspend fun UserRepository.createInitialAdminAtomic(
    username: String,
    passwordHash: String
): InitialAdminInsertResult = dbWriteQuery {
    val adminExists = UserTable.selectAll()
        .where { UserTable.role eq UserRole.ADMIN }
        .limit(1)
        .any()
    val usernameExists = !adminExists && UserTable.selectAll()
        .where { UserTable.username eq username }
        .limit(1)
        .any()
    when {
        adminExists -> InitialAdminInsertResult.AlreadyInitialized
        usernameExists -> InitialAdminInsertResult.UsernameTaken
        else -> {
            val newId = Uuid.random()
            UserTable.insert {
                it[id] = newId
                it[UserTable.username] = username
                it[UserTable.passwordHash] = passwordHash
                it[UserTable.role] = UserRole.ADMIN
                it[UserTable.status] = UserStatus.ACTIVE
            }
            InitialAdminInsertResult.Created(newId)
        }
    }
}

internal fun ResultRow.toUserInfo(): UserInfo = UserInfo(
    id = UserId(this[UserTable.id].value),
    username = this[UserTable.username],
    role = this[UserTable.role],
    status = this[UserTable.status]
)

suspend fun UserRepository.createAdminIfNotExists(username: String, passwordRaw: String) {
    val existing = findByUsername(username)
    if (existing == null) {
        val passwordHash = PasswordHasher.hash(passwordRaw)
        val createdUserId = createUser(
            username = username,
            passwordHash = passwordHash,
            role = org.ensodai.avalonmediacard.contract.model.UserRole.ADMIN
        )
        adminBootstrapLogger.info("Администратор {} успешно создан (id={}).", username, createdUserId)
    } else {
        val currentHash = getPasswordHashByUsername(username)
        if (currentHash != null && !PasswordHasher.verify(passwordRaw, currentHash)) {
            updatePasswordHash(username, PasswordHasher.hash(passwordRaw))
            adminBootstrapLogger.info("Пароль администратора {} успешно обновлен.", username)
        }
        if (existing.role != org.ensodai.avalonmediacard.contract.model.UserRole.ADMIN) {
            val updated = updateRole(existing.id.value, org.ensodai.avalonmediacard.contract.model.UserRole.ADMIN)
            if (updated) {
                adminBootstrapLogger.info("Роль пользователя {} обновлена до ADMIN.", username)
            } else {
                adminBootstrapLogger.warn("Не удалось обновить роль пользователя {} до ADMIN.", username)
            }
        }
    }
}
