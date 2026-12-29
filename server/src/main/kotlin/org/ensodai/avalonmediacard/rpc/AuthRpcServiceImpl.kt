package org.ensodai.avalonmediacard.rpc

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.auth.OAuthProvider
import org.ensodai.avalonmediacard.contract.auth.AuthResponse
import org.ensodai.avalonmediacard.contract.auth.AuthState
import org.ensodai.avalonmediacard.contract.auth.CatalogSetupState
import org.ensodai.avalonmediacard.contract.auth.InitialAdminRejectionReason
import org.ensodai.avalonmediacard.contract.auth.InitialAdminSetupOutcome
import org.ensodai.avalonmediacard.contract.auth.InitialAdminSetupRequest
import org.ensodai.avalonmediacard.contract.auth.LoginRequest
import org.ensodai.avalonmediacard.contract.auth.RegisterRequest
import org.ensodai.avalonmediacard.contract.auth.ServerSetupStatus
import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.contract.model.IntegrationService
import org.ensodai.avalonmediacard.contract.model.IntegrationStatus
import org.ensodai.avalonmediacard.contract.model.UserRole
import org.ensodai.avalonmediacard.contract.rpc.AuthRpcService
import org.ensodai.avalonmediacard.repository.InitialAdminInsertResult
import org.ensodai.avalonmediacard.repository.SystemSettingsRepository
import org.ensodai.avalonmediacard.repository.UserExternalAuthRepository
import org.ensodai.avalonmediacard.repository.UserRepository
import org.ensodai.avalonmediacard.repository.UserSettingsRepository
import org.ensodai.avalonmediacard.repository.createInitialAdminAtomic
import org.ensodai.avalonmediacard.repository.hasAnyAdmin
import org.ensodai.avalonmediacard.security.JwtProvider
import org.ensodai.avalonmediacard.security.PasswordHasher
import org.ensodai.avalonmediacard.security.RpcSessionContext
import org.ensodai.avalonmediacard.utils.EnvHelper
import org.koin.core.annotation.Factory
import org.koin.core.annotation.InjectedParam

private const val MIN_USERNAME_LENGTH = 3
private const val MIN_PASSWORD_LENGTH = 4
private const val TMDB_READ_TOKEN_KEY = "tmdb_read_token"
private const val TMDB_READ_TOKEN_ENV = "TMDB_READ_TOKEN"

@Factory
class AuthRpcServiceImpl(
    @InjectedParam private val session: RpcSessionContext,
    private val userRepository: UserRepository,
    private val userExternalAuthRepository: UserExternalAuthRepository,
    private val userSettingsRepository: UserSettingsRepository,
    private val systemSettingsRepository: SystemSettingsRepository,
    private val oauthProviders: List<OAuthProvider>
) : AuthRpcService {

    override suspend fun getSetupStatus(): ServerSetupStatus {
        if (!userRepository.hasAnyAdmin()) {
            return ServerSetupStatus.NeedsInitialAdmin
        }
        val configuredToken = systemSettingsRepository.getSetting(TMDB_READ_TOKEN_KEY)
            ?.takeIf { it.isNotBlank() }
            ?: EnvHelper.getEnv(TMDB_READ_TOKEN_ENV)?.takeIf { it.isNotBlank() }
        val catalogState = if (configuredToken != null) {
            CatalogSetupState.CONFIGURED
        } else {
            CatalogSetupState.MISSING_TMDB_TOKEN
        }
        return ServerSetupStatus.Ready(catalogState = catalogState)
    }

    override suspend fun createInitialAdmin(request: InitialAdminSetupRequest): InitialAdminSetupOutcome {
        val usernameTrimmed = request.username.trim()
        val rejectionReason = validateInitialAdminInput(usernameTrimmed, request.password)
        if (rejectionReason != null) {
            return InitialAdminSetupOutcome.Rejected(rejectionReason)
        }
        val passwordHash = PasswordHasher.hash(request.password)
        return when (val inserted = userRepository.createInitialAdminAtomic(usernameTrimmed, passwordHash)) {
            InitialAdminInsertResult.AlreadyInitialized ->
                InitialAdminSetupOutcome.Rejected(InitialAdminRejectionReason.ALREADY_INITIALIZED)
            InitialAdminInsertResult.UsernameTaken ->
                InitialAdminSetupOutcome.Rejected(InitialAdminRejectionReason.USERNAME_TAKEN)
            is InitialAdminInsertResult.Created -> authorizeCreatedAdmin(inserted.userId, usernameTrimmed)
        }
    }

    private fun validateInitialAdminInput(
        username: String,
        password: String
    ): InitialAdminRejectionReason? = when {
        username.length < MIN_USERNAME_LENGTH -> InitialAdminRejectionReason.USERNAME_TOO_SHORT
        password.length < MIN_PASSWORD_LENGTH -> InitialAdminRejectionReason.PASSWORD_TOO_SHORT
        else -> null
    }

    private fun authorizeCreatedAdmin(userId: Uuid, username: String): InitialAdminSetupOutcome.Created {
        val token = JwtProvider.generateToken(userId, username, UserRole.ADMIN)
        val domainUserId = UserId(userId)
        session.updateState(AuthState.Authorized(userId = domainUserId, username = username, role = UserRole.ADMIN))
        return InitialAdminSetupOutcome.Created(
            token = token,
            userId = domainUserId,
            username = username,
            role = UserRole.ADMIN
        )
    }

    override suspend fun login(request: LoginRequest): AuthResponse {
        val user = userRepository.findByUsername(request.username)
        val storedHash = if (user != null) userRepository.getPasswordHashByUsername(request.username) else null
        val errorMessage = when {
            user == null -> "Пользователь не найден"
            storedHash == null -> "Ошибка проверки пароля"
            !PasswordHasher.verify(request.password, storedHash) -> "Неверный пароль"
            else -> null
        }
        if (errorMessage != null || user == null) {
            return AuthResponse(success = false, error = errorMessage ?: "Ошибка авторизации")
        }

        val token = JwtProvider.generateToken(user.id.value, user.username, user.role)
        session.updateState(AuthState.Authorized(userId = user.id, username = user.username, role = user.role))
        return AuthResponse(
            success = true,
            token = token,
            role = user.role,
            userId = user.id.value.toString(),
            username = user.username
        )
    }

    override suspend fun register(request: RegisterRequest): AuthResponse {
        val usernameTrimmed = request.username.trim()
        val validationError = when {
            usernameTrimmed.length < MIN_USERNAME_LENGTH ->
                "Имя пользователя должно быть не менее $MIN_USERNAME_LENGTH символов"
            request.password.length < MIN_PASSWORD_LENGTH ->
                "Пароль должен быть не менее $MIN_PASSWORD_LENGTH символов"
            userRepository.findByUsername(usernameTrimmed) != null ->
                "Имя пользователя уже занято"
            else -> null
        }
        if (validationError != null) {
            return AuthResponse(success = false, error = validationError)
        }

        val passwordHash = PasswordHasher.hash(request.password)
        val userId = userRepository.createUser(usernameTrimmed, passwordHash, UserRole.USER)
        val token = JwtProvider.generateToken(userId, usernameTrimmed, UserRole.USER)
        session.updateState(
            AuthState.Authorized(userId = UserId(userId), username = usernameTrimmed, role = UserRole.USER)
        )
        return AuthResponse(
            success = true,
            token = token,
            role = UserRole.USER,
            userId = userId.toString(),
            username = usernameTrimmed
        )
    }

    override suspend fun authenticate(token: String): AuthResponse? {
        val payload = JwtProvider.verifyToken(token)
        val user = payload?.let { userRepository.findById(it.userId) } ?: return null

        session.updateState(AuthState.Authorized(userId = user.id, username = user.username, role = user.role))
        return AuthResponse(
            success = true,
            token = token,
            role = user.role,
            userId = user.id.value.toString(),
            username = user.username
        )
    }

    override suspend fun getOAuthUrl(service: String): String {
        val authState = session.state.value
        if (authState !is AuthState.Authorized) {
            throw SecurityException("Пользователь не авторизован")
        }
        val provider = oauthProviders.find { it.serviceName.equals(service, ignoreCase = true) }
            ?: throw IllegalArgumentException("Неподдерживаемый сервис: $service")
        return provider.getAuthUrl(state = service.lowercase())
    }

    override suspend fun exchangeOAuthCode(service: String, code: String): Boolean {
        val authState = session.state.value
        if (authState !is AuthState.Authorized) {
            throw SecurityException("Пользователь не авторизован")
        }
        val userId = authState.userId.value
        val provider = oauthProviders.find { it.serviceName.equals(service, ignoreCase = true) }
            ?: throw IllegalArgumentException("Неподдерживаемый сервис: $service")

        val tokenResponse = provider.exchangeCode(code)
        return userExternalAuthRepository.saveToken(
            userId = userId,
            service = IntegrationService.fromId(provider.serviceName) ?: IntegrationService.TRAKT,
            accessToken = tokenResponse.accessToken,
            refreshToken = tokenResponse.refreshToken,
            expiresIn = tokenResponse.expiresIn
        )
    }

    override suspend fun getIntegrationsStatus(): List<IntegrationStatus> {
        val authState = session.state.value
        if (authState !is AuthState.Authorized) return emptyList()
        val userId = authState.userId.value

        return oauthProviders.map { provider ->
            val serviceEnum = IntegrationService.fromId(provider.serviceName) ?: IntegrationService.TRAKT
            val token = userExternalAuthRepository.getToken(userId, serviceEnum)
            if (token != null) {
                val username = provider.getUserProfile(token.accessToken)
                IntegrationStatus(
                    service = provider.serviceName,
                    connected = true,
                    username = username ?: "Аккаунт ${provider.displayName}",
                    displayName = provider.displayName,
                    description = provider.description,
                    comingSoon = provider.comingSoon
                )
            } else {
                IntegrationStatus(
                    service = provider.serviceName,
                    connected = false,
                    displayName = provider.displayName,
                    description = provider.description,
                    comingSoon = provider.comingSoon
                )
            }
        }
    }

    override suspend fun updateLocale(locale: String): Boolean {
        val state = session.state.value
        val userId = (state as? AuthState.Authorized)?.userId?.value ?: return false
        userSettingsRepository.saveUserLocale(userId, locale)
        return true
    }
}
