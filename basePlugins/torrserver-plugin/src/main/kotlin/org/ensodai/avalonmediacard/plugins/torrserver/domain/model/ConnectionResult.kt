package org.ensodai.avalonmediacard.plugins.torrserver.domain.model

sealed interface ConnectionResult {
    data object Success : ConnectionResult
    data class AuthError(val message: TorrOptionalText) : ConnectionResult
    data class NetworkError(val message: TorrOptionalText) : ConnectionResult
    data class UnknownError(val message: TorrOptionalText) : ConnectionResult
}
