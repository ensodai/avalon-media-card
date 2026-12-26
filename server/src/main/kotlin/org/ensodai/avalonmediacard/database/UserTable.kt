package org.ensodai.avalonmediacard.database

import org.ensodai.avalonmediacard.contract.model.UserRole
import org.ensodai.avalonmediacard.contract.model.UserStatus


object UserTable : BaseUuidTable("users") {
    val username = varchar("username", COL_LEN_MEDIUM).uniqueIndex()
    val passwordHash = varchar("password_hash", COL_LEN_STANDARD)
    val role = enumerationByName("role", COL_LEN_CODE, UserRole::class).default(UserRole.USER)
    val status = enumerationByName("status", COL_LEN_CODE, UserStatus::class).default(UserStatus.ACTIVE)
}
