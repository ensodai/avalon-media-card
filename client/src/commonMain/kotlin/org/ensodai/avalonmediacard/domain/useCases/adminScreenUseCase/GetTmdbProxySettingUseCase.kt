package org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase

import org.ensodai.avalonmediacard.contract.admin.TmdbProxySettingDto
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.data.repository.AdminSystemRepository
import org.koin.core.annotation.Factory

@Factory
class GetTmdbProxySettingUseCase(private val adminRepository: AdminSystemRepository) {
    suspend operator fun invoke(): Result<TmdbProxySettingDto> =
        suspendRunCatching { adminRepository.getTmdbProxySetting() }
}
