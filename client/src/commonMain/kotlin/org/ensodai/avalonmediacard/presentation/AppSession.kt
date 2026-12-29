package org.ensodai.avalonmediacard.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import org.ensodai.avalonmediacard.contract.auth.AuthResponse
import org.ensodai.avalonmediacard.contract.auth.LoginRequest
import org.ensodai.avalonmediacard.contract.auth.RegisterRequest
import org.ensodai.avalonmediacard.contract.auth.ServerSetupStatus
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.SidebarItem
import org.ensodai.avalonmediacard.contract.model.UserRole
import org.ensodai.avalonmediacard.contract.rpc.ActionRpcService
import org.ensodai.avalonmediacard.contract.rpc.AuthRpcService
import org.ensodai.avalonmediacard.contract.rpc.SduiRpcService
import org.ensodai.avalonmediacard.core.AppUpdateManager
import org.ensodai.avalonmediacard.data.TokenStorage
import org.ensodai.avalonmediacard.data.platformServerUrl
import org.ensodai.avalonmediacard.data.repository.GlobalManifestRepository
import org.ensodai.avalonmediacard.data.rpc.RpcConnectionManager
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.domain.model.ServerHost
import org.ensodai.avalonmediacard.domain.useCases.onboarding.CheckServerSetupStatusUseCase
import org.ensodai.avalonmediacard.presentation.components.UpdateBannerOverlay
import org.ensodai.avalonmediacard.presentation.navigation.ScreenKey
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.DeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.ProvideAdaptiveTvDensity
import org.ensodai.avalonmediacard.presentation.screens.login.LoginScreen
import org.ensodai.avalonmediacard.presentation.screens.onboarding.OnboardingTvNoticeScreen
import org.ensodai.avalonmediacard.presentation.screens.onboarding.OnboardingWizardScreen
import org.ensodai.avalonmediacard.presentation.telemetry.LocalTelemetryTracker
import org.ensodai.avalonmediacard.presentation.telemetry.TelemetryTracker
import org.koin.compose.koinInject

@Composable
internal fun AppSessionContent(
    isLoaded: Boolean,
    tokenState: String?,
    userRoleState: UserRole?,
    finalTarget: DeviceTarget,
    tokenStorage: TokenStorage
) {
    val scope = rememberCoroutineScope()
    var isOnboardingActive by remember { mutableStateOf(false) }

    when {
        !isLoaded -> AppLoadingScreen()
        isOnboardingActive -> OnboardingWizardScreen(
            onFinishOnboarding = { isOnboardingActive = false }
        )
        tokenState == null -> AppLoginHost(
            tokenStorage = tokenStorage,
            finalTarget = finalTarget,
            scope = scope,
            onStartOnboarding = { isOnboardingActive = true }
        )
        else -> AppAuthenticatedHost(
            tokenState = tokenState,
            userRoleState = userRoleState,
            finalTarget = finalTarget,
            tokenStorage = tokenStorage,
            scope = scope
        )
    }
}

@Composable
private fun AppLoadingScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        AvalonCircularProgressIndicator(color = Color.White)
    }
}

private sealed interface SetupProbeState {
    data object Checking : SetupProbeState
    data object NeedsInitialAdmin : SetupProbeState
    data object Ready : SetupProbeState
}

@Composable
private fun AppLoginHost(
    tokenStorage: TokenStorage,
    finalTarget: DeviceTarget,
    scope: CoroutineScope,
    onStartOnboarding: () -> Unit
) {
    val authRpcService = koinInject<AuthRpcService>()
    val connectionManager = koinInject<RpcConnectionManager>()
    val checkSetupStatusUseCase = koinInject<CheckServerSetupStatusUseCase>()
    val initialServerUrl = tokenStorage.cachedServerUrl ?: platformServerUrl
    var probeState by remember { mutableStateOf<SetupProbeState>(SetupProbeState.Checking) }
    var probeTick by remember { mutableStateOf(0) }

    LaunchedEffect(initialServerUrl, probeTick) {
        probeState = SetupProbeState.Checking
        val status = checkSetupStatusUseCase(ServerHost(initialServerUrl)).getOrNull()
        probeState = when (status) {
            ServerSetupStatus.NeedsInitialAdmin -> {
                if (!finalTarget.isTv) onStartOnboarding()
                SetupProbeState.NeedsInitialAdmin
            }
            is ServerSetupStatus.Ready, null -> SetupProbeState.Ready
        }
    }

    when (probeState) {
        SetupProbeState.Checking -> AppLoadingScreen()
        SetupProbeState.NeedsInitialAdmin -> OnboardingTvNoticeScreen(
            serverUrl = initialServerUrl,
            isChecking = false,
            onRecheck = { probeTick += 1 }
        )
        SetupProbeState.Ready -> AppLoginForm(
            initialServerUrl = initialServerUrl,
            tokenStorage = tokenStorage,
            connectionManager = connectionManager,
            authRpcService = authRpcService,
            scope = scope
        )
    }
}

@Composable
private fun AppLoginForm(
    initialServerUrl: String,
    tokenStorage: TokenStorage,
    connectionManager: RpcConnectionManager,
    authRpcService: AuthRpcService,
    scope: CoroutineScope
) {
    LoginScreen(
        initialServerUrl = initialServerUrl,
        onLoginSuccess = { authResponse -> saveAuthToken(scope, tokenStorage, authResponse) },
        onLoginClick = { username, password, url ->
            authenticateWithServer(tokenStorage, connectionManager, url, "Login failed") {
                authRpcService.login(LoginRequest(username, password))
            }
        },
        onRegisterClick = { username, password, url ->
            authenticateWithServer(tokenStorage, connectionManager, url, "Registration failed") {
                authRpcService.register(RegisterRequest(username, password))
            }
        }
    )
}

private fun saveAuthToken(
    scope: CoroutineScope,
    tokenStorage: TokenStorage,
    authResponse: AuthResponse
) {
    val token = authResponse.token
    if (!token.isNullOrBlank()) {
        scope.launch {
            tokenStorage.saveToken(
                token = token,
                role = authResponse.role,
                userId = authResponse.userId,
                username = authResponse.username
            )
        }
    }
}

private suspend fun authenticateWithServer(
    tokenStorage: TokenStorage,
    connectionManager: RpcConnectionManager,
    url: String,
    fallbackError: String,
    request: suspend () -> AuthResponse
): Result<AuthResponse> = suspendRunCatching {
    tokenStorage.saveServerUrl(url)
    connectionManager.clearConnection()
    val response = request()
    check(response.success && !response.token.isNullOrBlank()) {
        response.error ?: fallbackError
    }
    response
}

@Composable
private fun AppAuthenticatedHost(
    tokenState: String?,
    userRoleState: UserRole?,
    finalTarget: DeviceTarget,
    tokenStorage: TokenStorage,
    scope: CoroutineScope
) {
    val sduiRpcService = koinInject<SduiRpcService>()
    val actionRpcService = koinInject<ActionRpcService>()
    val authRpcService = koinInject<AuthRpcService>()
    val connectionManager = koinInject<RpcConnectionManager>()
    val manifestRepository = koinInject<GlobalManifestRepository>()
    val isManifestLoaded by manifestRepository.isLoaded.collectAsState()
    var sidebarItems by remember { mutableStateOf<List<SidebarItem>>(emptyList()) }
    var isSidebarLoaded by remember { mutableStateOf(false) }
    var selectedItem by remember { mutableStateOf<SidebarItem?>(null) }
    val tabBackStacks = remember { mutableStateMapOf<String, List<ScreenKey>>() }
    var uploadStatus by remember { mutableStateOf("") }

    AppAuthenticatedSyncEffect(
        tokenState = tokenState,
        connectionManager = connectionManager,
        manifestRepository = manifestRepository,
        sduiRpcService = sduiRpcService,
        authRpcService = authRpcService,
        actionRpcService = actionRpcService,
        currentSelected = { selectedItem },
        onSidebarLoaded = { items, next ->
            sidebarItems = items; isSidebarLoaded = true; selectedItem = next
        },
        onReset = {
            sidebarItems = emptyList(); selectedItem = null; isSidebarLoaded = false
            tabBackStacks.clear(); uploadStatus = ""; manifestRepository.clear()
        },
        onStatusChange = { uploadStatus = it }
    )

    if (!isManifestLoaded || !isSidebarLoaded) {
        AppLoadingScreen()
    } else {
        AppAuthenticatedShell(
            sidebarItems, tokenStorage,
            uploadStatus, { uploadStatus = it }, userRoleState, finalTarget, scope
        )
    }
}

@Composable
private fun AppAuthenticatedSyncEffect(
    tokenState: String?,
    connectionManager: RpcConnectionManager,
    manifestRepository: GlobalManifestRepository,
    sduiRpcService: SduiRpcService,
    authRpcService: AuthRpcService,
    actionRpcService: ActionRpcService,
    currentSelected: () -> SidebarItem?,
    onSidebarLoaded: (List<SidebarItem>, SidebarItem?) -> Unit,
    onReset: () -> Unit,
    onStatusChange: (String) -> Unit
) {
    LaunchedEffect(tokenState) {
        connectionManager.clearConnection()
        if (tokenState != null) {
            launchAuthenticatedSync(
                manifestRepository, sduiRpcService, authRpcService, actionRpcService,
                currentSelected = currentSelected,
                onSidebarLoaded = onSidebarLoaded,
                onStatusChange = onStatusChange
            )
        } else {
            onReset()
        }
    }
}

@Composable
private fun AppAuthenticatedShell(
    sidebarItems: List<SidebarItem>,
    tokenStorage: TokenStorage,
    uploadStatus: String,
    onUploadStatusChange: (String) -> Unit,
    userRoleState: UserRole?,
    finalTarget: DeviceTarget,
    scope: CoroutineScope
) {
    val telemetryTracker = koinInject<TelemetryTracker>()
    val appUpdateManager = koinInject<AppUpdateManager>()
    val configuration = remember { createNavSavedStateConfiguration() }
    ProvideAdaptiveTvDensity(isTv = finalTarget.isTv) {
        CompositionLocalProvider(
            LocalTelemetryTracker provides telemetryTracker,
            LocalDeviceTarget provides finalTarget
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                MainAppContent(
                    sidebarItems = sidebarItems,
                    tokenStorage = tokenStorage,
                    configuration = configuration,
                    uploadStatus = uploadStatus,
                    onUploadStatusChange = onUploadStatusChange,
                    userRole = userRoleState,
                    scope = scope
                )
                UpdateBannerOverlay(updateManager = appUpdateManager)
            }
        }
    }
}

private fun createNavSavedStateConfiguration(): SavedStateConfiguration = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(ScreenKey::class)
        }
    }
}
