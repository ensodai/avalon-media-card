package org.ensodai.avalonmediacard.rpc

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import org.ensodai.avalonmediacard.contract.admin.TmdbConnectionFailureReason
import org.ensodai.avalonmediacard.contract.admin.TmdbConnectionOutcome
import org.ensodai.avalonmediacard.contract.auth.AuthState
import org.ensodai.avalonmediacard.contract.auth.CatalogSetupState
import org.ensodai.avalonmediacard.contract.auth.InitialAdminRejectionReason
import org.ensodai.avalonmediacard.contract.auth.InitialAdminSetupOutcome
import org.ensodai.avalonmediacard.contract.auth.InitialAdminSetupRequest
import org.ensodai.avalonmediacard.contract.auth.ServerSetupStatus
import org.ensodai.avalonmediacard.contract.model.UserRole
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.TmdbApi
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.diagnoseToken
import org.ensodai.avalonmediacard.repository.SystemSettingsRepository
import org.ensodai.avalonmediacard.repository.UserExternalAuthRepository
import org.ensodai.avalonmediacard.repository.UserRepository
import org.ensodai.avalonmediacard.repository.UserSettingsRepository
import org.ensodai.avalonmediacard.repository.createTempSqliteFile
import org.ensodai.avalonmediacard.repository.deleteSqliteFiles
import org.ensodai.avalonmediacard.security.RpcSessionContext
import org.ensodai.avalonmediacard.service.TmdbProxyService
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

class InitialSetupOnboardingTest {

    private lateinit var testDbFile: File
    private lateinit var userRepository: UserRepository
    private lateinit var systemSettingsRepository: SystemSettingsRepository
    private lateinit var session: RpcSessionContext
    private lateinit var authService: AuthRpcServiceImpl

    @BeforeTest
    fun setUp() {
        testDbFile = createTempSqliteFile("test-onboarding-")
        Database.connect("jdbc:sqlite:${testDbFile.absolutePath}", driver = "org.sqlite.JDBC")
        transaction {
            exec(
                """
                CREATE TABLE users (
                    id VARCHAR(36) PRIMARY KEY,
                    username VARCHAR(100) UNIQUE NOT NULL,
                    password_hash VARCHAR(255) NOT NULL,
                    role VARCHAR(20) NOT NULL DEFAULT 'USER',
                    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
                    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL
                );
                """.trimIndent()
            )
            exec(
                """
                CREATE TABLE system_settings (
                    key VARCHAR(128) PRIMARY KEY,
                    value TEXT NOT NULL,
                    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL
                );
                """.trimIndent()
            )
        }
        userRepository = UserRepository()
        systemSettingsRepository = SystemSettingsRepository()
        session = RpcSessionContext()
        authService = AuthRpcServiceImpl(
            session = session,
            userRepository = userRepository,
            userExternalAuthRepository = UserExternalAuthRepository(),
            userSettingsRepository = UserSettingsRepository(),
            systemSettingsRepository = systemSettingsRepository,
            oauthProviders = emptyList()
        )
    }

    @AfterTest
    fun tearDown() {
        if (::testDbFile.isInitialized) {
            deleteSqliteFiles(testDbFile)
        }
    }

    @Test
    fun freshServerRequiresInitialAdminAndBlocksSecondCreation() = runTest {
        assertEquals(ServerSetupStatus.NeedsInitialAdmin, authService.getSetupStatus())

        val shortUser = authService.createInitialAdmin(InitialAdminSetupRequest("ab", "secret123"))
        val rejectedShortUser = assertIs<InitialAdminSetupOutcome.Rejected>(shortUser)
        assertEquals(InitialAdminRejectionReason.USERNAME_TOO_SHORT, rejectedShortUser.reason)

        val shortPass = authService.createInitialAdmin(InitialAdminSetupRequest("slava", "123"))
        val rejectedShortPass = assertIs<InitialAdminSetupOutcome.Rejected>(shortPass)
        assertEquals(InitialAdminRejectionReason.PASSWORD_TOO_SHORT, rejectedShortPass.reason)

        val createdOutcome = authService.createInitialAdmin(InitialAdminSetupRequest("slava", "strongpass"))
        val created = assertIs<InitialAdminSetupOutcome.Created>(createdOutcome)
        assertEquals("slava", created.username)
        assertEquals(UserRole.ADMIN, created.role)
        assertTrue(created.token.isNotBlank())
        assertIs<AuthState.Authorized>(session.state.value)

        val statusMissingTmdb = assertIs<ServerSetupStatus.Ready>(authService.getSetupStatus())
        assertEquals(CatalogSetupState.MISSING_TMDB_TOKEN, statusMissingTmdb.catalogState)

        systemSettingsRepository.saveSetting("tmdb_read_token", "eyJhbGciOiJIUzI1NiJ9.test.sig")
        val statusConfigured = assertIs<ServerSetupStatus.Ready>(authService.getSetupStatus())
        assertEquals(CatalogSetupState.CONFIGURED, statusConfigured.catalogState)

        val secondAttempt = authService.createInitialAdmin(InitialAdminSetupRequest("attacker", "strongpass"))
        val rejectedSecond = assertIs<InitialAdminSetupOutcome.Rejected>(secondAttempt)
        assertEquals(InitialAdminRejectionReason.ALREADY_INITIALIZED, rejectedSecond.reason)
    }

    @Test
    fun diagnoseTmdbTokenDetectsEmptyAndV3ApiKeyWithoutNetwork() = runTest {
        val client = HttpClient(OkHttp)
        try {
            val api = TmdbApi(
                tmdbProxyService = TmdbProxyService(systemSettingsRepository, client, client),
                systemSettingsRepository = systemSettingsRepository,
                userRepository = userRepository
            )
            val emptyResult = assertIs<TmdbConnectionOutcome.Failed>(api.diagnoseToken("   "))
            assertEquals(TmdbConnectionFailureReason.EMPTY_TOKEN, emptyResult.reason)

            val v3KeyResult = assertIs<TmdbConnectionOutcome.Failed>(
                api.diagnoseToken("a1b2c3d4e5f60718293a4b5c6d7e8f90")
            )
            assertEquals(TmdbConnectionFailureReason.LOOKS_LIKE_V3_API_KEY, v3KeyResult.reason)
        } finally {
            client.close()
        }
    }
}
