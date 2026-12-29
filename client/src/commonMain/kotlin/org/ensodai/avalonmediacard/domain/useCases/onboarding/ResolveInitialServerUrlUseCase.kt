package org.ensodai.avalonmediacard.domain.useCases.onboarding

import org.ensodai.avalonmediacard.data.TokenStorage
import org.ensodai.avalonmediacard.data.platformServerUrl
import org.ensodai.avalonmediacard.domain.model.ServerHost
import org.koin.core.annotation.Factory

@Factory
class ResolveInitialServerUrlUseCase(
    private val tokenStorage: TokenStorage
) {
    operator fun invoke(): ServerHost =
        ServerHost(tokenStorage.cachedServerUrl ?: platformServerUrl)
}
