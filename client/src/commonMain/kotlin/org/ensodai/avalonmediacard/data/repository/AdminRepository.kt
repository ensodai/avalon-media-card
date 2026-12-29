package org.ensodai.avalonmediacard.data.repository

import org.ensodai.avalonmediacard.contract.admin.AdminActionResponse
import org.ensodai.avalonmediacard.contract.admin.GlobalIntegrationSettingsDto
import org.ensodai.avalonmediacard.contract.admin.TmdbConnectionOutcome
import org.ensodai.avalonmediacard.contract.admin.UpdateGlobalIntegrationSettingsRequest
import org.ensodai.avalonmediacard.contract.admin.UpdateJackettSettingsRequest
import org.ensodai.avalonmediacard.contract.admin.UpdateProwlarrSettingsRequest
import org.ensodai.avalonmediacard.contract.admin.UpdateTmdbSettingsRequest
import org.ensodai.avalonmediacard.contract.admin.UpdateTorrServerSettingsRequest
import org.ensodai.avalonmediacard.contract.rpc.AdminRpcService
import org.koin.core.annotation.Single

@Single
class AdminRepository(private val adminRpcService: AdminRpcService) {
    suspend fun getGlobalIntegrationSettings(): GlobalIntegrationSettingsDto =
        adminRpcService.getGlobalIntegrationSettings()

    suspend fun updateGlobalIntegrationSettings(
        request: UpdateGlobalIntegrationSettingsRequest
    ): AdminActionResponse = adminRpcService.updateGlobalIntegrationSettings(request)

    suspend fun updateTmdbSettings(request: UpdateTmdbSettingsRequest): AdminActionResponse =
        adminRpcService.updateTmdbSettings(request)

    suspend fun updateTorrServerSettings(
        request: UpdateTorrServerSettingsRequest
    ): AdminActionResponse = adminRpcService.updateTorrServerSettings(request)

    suspend fun updateProwlarrSettings(request: UpdateProwlarrSettingsRequest): AdminActionResponse =
        adminRpcService.updateProwlarrSettings(request)

    suspend fun updateJackettSettings(request: UpdateJackettSettingsRequest): AdminActionResponse =
        adminRpcService.updateJackettSettings(request)

    suspend fun testTmdbConnection(token: String): AdminActionResponse =
        adminRpcService.testTmdbConnection(token)

    suspend fun diagnoseTmdbConnection(token: String): TmdbConnectionOutcome =
        adminRpcService.diagnoseTmdbConnection(token)

    suspend fun testTorrServerConnection(
        host: String,
        login: String?,
        password: String?
    ): AdminActionResponse = adminRpcService.testTorrServerConnection(host, login, password)

    suspend fun testProwlarrConnection(url: String, apiKey: String): AdminActionResponse =
        adminRpcService.testProwlarrConnection(url, apiKey)

    suspend fun testJackettConnection(url: String, apiKey: String): AdminActionResponse =
        adminRpcService.testJackettConnection(url, apiKey)
}
