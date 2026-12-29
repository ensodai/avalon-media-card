package org.ensodai.avalonmediacard.domain.useCases.onboarding

import org.ensodai.avalonmediacard.contract.admin.TmdbConnectionOutcome
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.data.repository.AdminRepository
import org.ensodai.avalonmediacard.domain.model.ServiceToken
import org.koin.core.annotation.Factory

@Factory
class DiagnoseTmdbConnectionUseCase(
    private val adminRepository: AdminRepository
) {
    suspend operator fun invoke(token: ServiceToken): Result<TmdbConnectionOutcome> = suspendRunCatching {
        adminRepository.diagnoseTmdbConnection(token.value.trim())
    }
}
