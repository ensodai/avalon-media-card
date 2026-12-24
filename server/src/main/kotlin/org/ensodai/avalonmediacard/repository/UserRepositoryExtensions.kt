package org.ensodai.avalonmediacard.repository

import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.contract.model.UserInfo
import org.ensodai.avalonmediacard.contract.model.UserStatus
import org.ensodai.avalonmediacard.database.UserTable
import org.ensodai.avalonmediacard.database.dbQuery
import org.ensodai.avalonmediacard.security.PasswordHasher
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.slf4j.LoggerFactory

private val adminBootstrapLogger = LoggerFactory.getLogger("AdminBootstrap")

suspend fun UserRepository.countTotalUsers(): Long = dbQuery {
    UserTable.selectAll().count()
}

suspend fun UserRepository.countActiveUsers(): Long = dbQuery {
    UserTable.selectAll().where { UserTable.status eq UserStatus.ACTIVE }.count()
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
