package org.ensodai.avalonmediacard.domain.useCases.onboarding

import org.ensodai.avalonmediacard.contract.auth.InitialAdminSetupOutcome
import org.ensodai.avalonmediacard.contract.auth.InitialAdminSetupRequest
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.rpc.AuthRpcService
import org.ensodai.avalonmediacard.data.TokenStorage
import org.ensodai.avalonmediacard.data.rpc.RpcConnectionManager
import org.ensodai.avalonmediacard.domain.model.PasswordRaw
import org.ensodai.avalonmediacard.domain.model.ServerHost
import org.ensodai.avalonmediacard.domain.model.ServiceLogin
import org.koin.core.annotation.Factory

@Factory
class CreateInitialAdminUseCase(
    private val authRpcService: AuthRpcService,
    private val tokenStorage: TokenStorage,
    private val connectionManager: RpcConnectionManager
) {
    suspend operator fun invoke(
        host: ServerHost,
        login: ServiceLogin,
        password: PasswordRaw
    ): Result<InitialAdminSetupOutcome> = suspendRunCatching {
        tokenStorage.saveServerUrl(host.value.trim())
        connectionManager.clearConnection()
        val outcome = authRpcService.createInitialAdmin(
            InitialAdminSetupRequest(username = login.value.trim(), password = password.value)
        )
        if (outcome is InitialAdminSetupOutcome.Created) {
            tokenStorage.saveToken(
                token = outcome.token,
                role = outcome.role,
                userId = outcome.userId.value.toString(),
                username = outcome.username
            )
        }
        outcome
    }
}
