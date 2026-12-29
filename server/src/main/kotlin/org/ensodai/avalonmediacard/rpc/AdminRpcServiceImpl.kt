package org.ensodai.avalonmediacard.rpc

import io.ktor.client.HttpClient
import org.ensodai.avalonmediacard.contract.admin.AdminActionResponse
import org.ensodai.avalonmediacard.contract.admin.CreateUserRequest
import org.ensodai.avalonmediacard.contract.admin.GlobalIntegrationSettingsDto
import org.ensodai.avalonmediacard.contract.admin.PluginProxySettingDto
import org.ensodai.avalonmediacard.contract.admin.ServerSystemInfoDto
import org.ensodai.avalonmediacard.contract.admin.TestPluginProxyRequest
import org.ensodai.avalonmediacard.contract.admin.TestTmdbProxyRequest
import org.ensodai.avalonmediacard.contract.admin.TmdbConnectionOutcome
import org.ensodai.avalonmediacard.contract.admin.TmdbProxySettingDto
import org.ensodai.avalonmediacard.contract.admin.UpdateGlobalIntegrationSettingsRequest
import org.ensodai.avalonmediacard.contract.admin.UpdateJackettSettingsRequest
import org.ensodai.avalonmediacard.contract.admin.UpdatePluginProxyRequest
import org.ensodai.avalonmediacard.contract.admin.UpdateProwlarrSettingsRequest
import org.ensodai.avalonmediacard.contract.admin.UpdateTmdbProxyRequest
import org.ensodai.avalonmediacard.contract.admin.UpdateTmdbSettingsRequest
import org.ensodai.avalonmediacard.contract.admin.UpdateTorrServerSettingsRequest
import org.ensodai.avalonmediacard.contract.admin.UserDto
import org.ensodai.avalonmediacard.contract.auth.AuthState
import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.UserRole
import org.ensodai.avalonmediacard.contract.model.UserStatus
import org.ensodai.avalonmediacard.contract.rpc.AdminRpcService
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.MediaDiscoverCacheRepository
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.MediaRepository
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.TmdbApi
import org.ensodai.avalonmediacard.plugin.PluginManager
import org.ensodai.avalonmediacard.repository.SystemSettingsRepository
import org.ensodai.avalonmediacard.repository.UserFeedCacheRepository
import org.ensodai.avalonmediacard.repository.UserRepository
import org.ensodai.avalonmediacard.security.PasswordHasher
import org.ensodai.avalonmediacard.security.RpcSessionContext
import org.ensodai.avalonmediacard.service.PluginProxyService
import org.ensodai.avalonmediacard.service.ProxyHttpClientFactory
import org.ensodai.avalonmediacard.service.TmdbProxyService
import org.koin.core.annotation.Factory
import org.koin.core.annotation.InjectedParam

private const val MIN_USERNAME_LENGTH = 3
private const val MIN_PASSWORD_LENGTH = 4

// Contract interface defines >11 RPC methods; all logic delegated
@Suppress("TooManyFunctions")
@Factory
class AdminRpcServiceImpl(
    @InjectedParam private val session: RpcSessionContext,
    pluginManager: PluginManager,
    pluginProxyService: PluginProxyService,
    private val tmdbProxyService: TmdbProxyService,
    private val userRepository: UserRepository,
    systemSettingsRepository: SystemSettingsRepository,
    tmdbApi: TmdbApi,
    httpClient: HttpClient,
    discoverCacheRepository: MediaDiscoverCacheRepository,
    userFeedCacheRepository: UserFeedCacheRepository,
    mediaRepository: MediaRepository
) : AdminRpcService {

    private val settingsDelegate = AdminSettingsRpcDelegate(
        systemSettingsRepository = systemSettingsRepository,
        pluginManager = pluginManager,
        tmdbApi = tmdbApi,
        httpClient = httpClient,
        discoverCacheRepository = discoverCacheRepository,
        userFeedCacheRepository = userFeedCacheRepository
    )

    private val systemDelegate = AdminSystemRpcDelegate(
        pluginManager = pluginManager,
        pluginProxyService = pluginProxyService,
        userRepository = userRepository,
        discoverCacheRepository = discoverCacheRepository,
        userFeedCacheRepository = userFeedCacheRepository,
        mediaRepository = mediaRepository
    )

    private fun requireAdmin() {
        val authState = session.state.value
        if (authState !is AuthState.Authorized || authState.role != UserRole.ADMIN) {
            throw SecurityException("Forbidden: Administrator access required")
        }
    }

    private fun getCallerAdmin(): AuthState.Authorized {
        val authState = session.state.value
        if (authState !is AuthState.Authorized || authState.role != UserRole.ADMIN) {
            throw SecurityException("Forbidden: Administrator access required")
        }
        return authState
    }

    override suspend fun uploadPlugin(fileName: String, fileContent: ByteArray): Boolean {
        requireAdmin()
        return systemDelegate.uploadPlugin(fileName, fileContent)
    }

    override suspend fun createUser(request: CreateUserRequest): AdminActionResponse {
        requireAdmin()
        val usernameTrimmed = request.username.trim()
        val validationError = when {
            usernameTrimmed.length < MIN_USERNAME_LENGTH ->
                "Имя пользователя должно быть не менее $MIN_USERNAME_LENGTH символов"
            request.passwordRaw.length < MIN_PASSWORD_LENGTH ->
                "Пароль должен быть не менее $MIN_PASSWORD_LENGTH символов"
            userRepository.findByUsername(usernameTrimmed) != null -> "Имя пользователя уже занято"
            else -> null
        }
        return if (validationError != null) {
            AdminActionResponse(success = false, error = validationError)
        } else {
            val passwordHash = PasswordHasher.hash(request.passwordRaw)
            val _ = userRepository.createUser(usernameTrimmed, passwordHash, request.role)
            AdminActionResponse(success = true)
        }
    }

    override suspend fun getUsers(): List<UserDto> {
        requireAdmin()
        return userRepository.getAllUsers().map {
            UserDto(id = it.id, username = it.username, role = it.role, status = it.status)
        }
    }

    override suspend fun updateUserStatus(userId: UserId, status: UserStatus): AdminActionResponse {
        val caller = getCallerAdmin()
        return if (caller.userId == userId && status == UserStatus.FROZEN) {
            AdminActionResponse(success = false, error = "Вы не можете заморозить собственный аккаунт")
        } else {
            executeUserMutation { userRepository.updateStatus(userId.value, status) }
        }
    }

    override suspend fun updateUserRole(userId: UserId, role: UserRole): AdminActionResponse {
        val caller = getCallerAdmin()
        return if (caller.userId == userId && role != UserRole.ADMIN) {
            AdminActionResponse(
                success = false,
                error = "Вы не можете отозвать права администратора у собственного аккаунта"
            )
        } else {
            executeUserMutation { userRepository.updateRole(userId.value, role) }
        }
    }

    override suspend fun deleteUser(userId: UserId): AdminActionResponse {
        val caller = getCallerAdmin()
        return if (caller.userId == userId) {
            AdminActionResponse(success = false, error = "Вы не можете удалить собственный аккаунт")
        } else {
            executeUserMutation { userRepository.deleteUser(userId.value) }
        }
    }

    override suspend fun resetUserPassword(userId: UserId, newPasswordRaw: String): AdminActionResponse {
        requireAdmin()
        return executeUserMutation {
            val newHash = PasswordHasher.hash(newPasswordRaw)
            userRepository.updatePasswordHashById(userId.value, newHash)
        }
    }

    override suspend fun getGlobalIntegrationSettings(): GlobalIntegrationSettingsDto {
        requireAdmin()
        return settingsDelegate.getGlobalIntegrationSettings()
    }

    override suspend fun updateGlobalIntegrationSettings(
        request: UpdateGlobalIntegrationSettingsRequest
    ): AdminActionResponse {
        requireAdmin()
        return settingsDelegate.updateGlobalIntegrationSettings(request)
    }

    override suspend fun updateTmdbSettings(request: UpdateTmdbSettingsRequest): AdminActionResponse {
        requireAdmin()
        return settingsDelegate.updateTmdbSettings(request)
    }

    override suspend fun updateTorrServerSettings(request: UpdateTorrServerSettingsRequest): AdminActionResponse {
        requireAdmin()
        return settingsDelegate.updateTorrServerSettings(request)
    }

    override suspend fun updateProwlarrSettings(request: UpdateProwlarrSettingsRequest): AdminActionResponse {
        requireAdmin()
        return settingsDelegate.updateProwlarrSettings(request)
    }

    override suspend fun updateJackettSettings(request: UpdateJackettSettingsRequest): AdminActionResponse {
        requireAdmin()
        return settingsDelegate.updateJackettSettings(request)
    }

    override suspend fun testTmdbConnection(token: String): AdminActionResponse {
        requireAdmin()
        return settingsDelegate.testTmdbConnection(token)
    }

    override suspend fun diagnoseTmdbConnection(token: String): TmdbConnectionOutcome {
        requireAdmin()
        return settingsDelegate.diagnoseTmdbConnection(token)
    }

    override suspend fun testTorrServerConnection(
        host: String,
        login: String?,
        password: String?
    ): AdminActionResponse {
        requireAdmin()
        return settingsDelegate.testTorrServerConnection(host, login, password)
    }

    override suspend fun testProwlarrConnection(url: String, apiKey: String): AdminActionResponse {
        requireAdmin()
        return settingsDelegate.testProwlarrConnection(url, apiKey)
    }

    override suspend fun testJackettConnection(url: String, apiKey: String): AdminActionResponse {
        requireAdmin()
        return settingsDelegate.testJackettConnection(url, apiKey)
    }

    override suspend fun getSystemInfo(): ServerSystemInfoDto {
        requireAdmin()
        return systemDelegate.getSystemInfo()
    }

    override suspend fun clearDiscoverCache(): AdminActionResponse {
        requireAdmin()
        return systemDelegate.clearDiscoverCache()
    }

    override suspend fun clearFeedCache(): AdminActionResponse {
        requireAdmin()
        return systemDelegate.clearFeedCache()
    }

    override suspend fun clearMediaCache(): AdminActionResponse {
        requireAdmin()
        return systemDelegate.clearMediaCache()
    }

    override suspend fun reloadPlugins(): AdminActionResponse {
        requireAdmin()
        return systemDelegate.reloadPlugins()
    }

    override suspend fun getPluginProxySettings(): List<PluginProxySettingDto> {
        requireAdmin()
        return systemDelegate.getPluginProxySettings()
    }

    override suspend fun updatePluginProxySetting(request: UpdatePluginProxyRequest): AdminActionResponse {
        requireAdmin()
        return systemDelegate.updatePluginProxySetting(request)
    }

    override suspend fun testPluginProxy(request: TestPluginProxyRequest): AdminActionResponse {
        requireAdmin()
        return systemDelegate.testPluginProxy(request)
    }

    override suspend fun getTmdbProxySetting(): TmdbProxySettingDto {
        requireAdmin()
        return tmdbProxyService.getProxySetting()
    }

    override suspend fun updateTmdbProxySetting(request: UpdateTmdbProxyRequest): AdminActionResponse {
        requireAdmin()
        return saveTmdbProxySetting(tmdbProxyService, request)
    }

    override suspend fun testTmdbProxy(request: TestTmdbProxyRequest): AdminActionResponse {
        requireAdmin()
        return tmdbProxyService.testProxy(request)
    }
}

private suspend fun saveTmdbProxySetting(
    tmdbProxyService: TmdbProxyService,
    request: UpdateTmdbProxyRequest
): AdminActionResponse {
    if (request.isEnabled) {
        val validationError = when {
            !request.proxyApi && !request.proxyImages ->
                "Выберите хотя бы одну область проксирования (TMDB API или картинки)"
            else -> ProxyHttpClientFactory.validateEndpoint(request.host, request.port)
        }
        if (validationError != null) {
            return AdminActionResponse(success = false, error = validationError)
        }
    }
    return suspendRunCatching {
        tmdbProxyService.saveProxySetting(request)
        AdminActionResponse(success = true, error = "Настройки прокси TMDB сохранены и применены.")
    }.getOrElse { e ->
        AdminActionResponse(success = false, error = e.message ?: "Ошибка при сохранении настроек прокси TMDB")
    }
}

private suspend inline fun executeUserMutation(crossinline block: suspend () -> Boolean): AdminActionResponse =
    suspendRunCatching {
        if (block()) {
            AdminActionResponse(success = true)
        } else {
            AdminActionResponse(success = false, error = "Пользователь не найден")
        }
    }.getOrElse { e ->
        AdminActionResponse(success = false, error = e.message)
    }
