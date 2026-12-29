package org.ensodai.avalonmediacard.domain.useCases.onboarding

import org.ensodai.avalonmediacard.contract.auth.ServerSetupStatus
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.rpc.AuthRpcService
import org.ensodai.avalonmediacard.data.TokenStorage
import org.ensodai.avalonmediacard.data.rpc.RpcConnectionManager
import org.ensodai.avalonmediacard.domain.model.ServerHost
import org.koin.core.annotation.Factory

@Factory
class CheckServerSetupStatusUseCase(
    private val authRpcService: AuthRpcService,
    private val tokenStorage: TokenStorage,
    private val connectionManager: RpcConnectionManager
) {
    suspend operator fun invoke(host: ServerHost): Result<ServerSetupStatus> = suspendRunCatching {
        tokenStorage.saveServerUrl(host.value.trim())
        connectionManager.clearConnection()
        authRpcService.getSetupStatus()
    }
}
