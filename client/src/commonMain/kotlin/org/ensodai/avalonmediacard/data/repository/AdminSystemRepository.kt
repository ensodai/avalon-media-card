package org.ensodai.avalonmediacard.data.repository

import org.ensodai.avalonmediacard.contract.admin.AdminActionResponse
import org.ensodai.avalonmediacard.contract.admin.PluginProxySettingDto
import org.ensodai.avalonmediacard.contract.admin.ServerSystemInfoDto
import org.ensodai.avalonmediacard.contract.admin.TestPluginProxyRequest
import org.ensodai.avalonmediacard.contract.admin.UpdatePluginProxyRequest
import org.ensodai.avalonmediacard.contract.rpc.AdminRpcService
import org.koin.core.annotation.Single

@Single
class AdminSystemRepository(private val adminRpcService: AdminRpcService) {
    suspend fun getSystemInfo(): ServerSystemInfoDto = adminRpcService.getSystemInfo()

    suspend fun clearDiscoverCache(): AdminActionResponse = adminRpcService.clearDiscoverCache()

    suspend fun clearFeedCache(): AdminActionResponse = adminRpcService.clearFeedCache()

    suspend fun clearMediaCache(): AdminActionResponse = adminRpcService.clearMediaCache()

    suspend fun reloadPlugins(): AdminActionResponse = adminRpcService.reloadPlugins()

    suspend fun getPluginProxySettings(): List<PluginProxySettingDto> =
        adminRpcService.getPluginProxySettings()

    suspend fun updatePluginProxySetting(request: UpdatePluginProxyRequest): AdminActionResponse =
        adminRpcService.updatePluginProxySetting(request)

    suspend fun testPluginProxy(request: TestPluginProxyRequest): AdminActionResponse =
        adminRpcService.testPluginProxy(request)
}
