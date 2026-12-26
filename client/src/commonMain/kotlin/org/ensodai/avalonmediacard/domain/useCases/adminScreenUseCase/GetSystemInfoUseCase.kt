package org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.admin.ServerSystemInfoDto
import org.ensodai.avalonmediacard.data.repository.AdminSystemRepository
import org.koin.core.annotation.Factory

@Factory
class GetSystemInfoUseCase(private val adminRepository: AdminSystemRepository) {
    suspend operator fun invoke(): Result<ServerSystemInfoDto> {
        return suspendRunCatching {
            val info = adminRepository.getSystemInfo()
            info
        }
    }
}
