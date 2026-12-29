package org.ensodai.avalonmediacard.repository

import kotlin.uuid.Uuid

sealed interface InitialAdminInsertResult {
    data class Created(val userId: Uuid) : InitialAdminInsertResult
    data object AlreadyInitialized : InitialAdminInsertResult
    data object UsernameTaken : InitialAdminInsertResult
}
