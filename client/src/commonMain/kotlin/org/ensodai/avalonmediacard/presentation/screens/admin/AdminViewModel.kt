package org.ensodai.avalonmediacard.presentation.screens.admin

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.data.AppSettingsStorage
import org.ensodai.avalonmediacard.data.TokenStorage
import org.ensodai.avalonmediacard.data.repository.GlobalManifestRepository
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.AddUserUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.ClearDiscoverCacheUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.ClearFeedCacheUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.ClearMediaCacheUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.DeleteUserUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.GetGlobalIntegrationSettingsUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.GetPluginProxySettingsUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.GetSystemInfoUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.GetTmdbProxySettingUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.GetUsersUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.ReloadPluginsUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.ResetUserPasswordUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.TestJackettConnectionUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.TestPluginProxyUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.TestProwlarrConnectionUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.TestTmdbConnectionUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.TestTmdbProxyUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.TestTorrServerConnectionUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.UpdateGlobalIntegrationSettingsUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.UpdateJackettSettingsUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.UpdatePluginProxySettingUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.UpdateProwlarrSettingsUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.UpdateTmdbProxySettingUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.UpdateTmdbSettingsUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.UpdateTorrServerSettingsUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.UpdateUserRoleUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.UpdateUserStatusUseCase
import org.ensodai.avalonmediacard.presentation.core.mvi.BaseViewModel
import org.ensodai.avalonmediacard.presentation.screens.admin.action.AdminActions
import org.ensodai.avalonmediacard.presentation.screens.admin.action.clearDiscoverCache
import org.ensodai.avalonmediacard.presentation.screens.admin.action.clearFeedCache
import org.ensodai.avalonmediacard.presentation.screens.admin.action.clearMediaCache
import org.ensodai.avalonmediacard.presentation.screens.admin.action.clearMessages
import org.ensodai.avalonmediacard.presentation.screens.admin.action.loadGlobalIntegrations
import org.ensodai.avalonmediacard.presentation.screens.admin.action.loadSystemInfo
import org.ensodai.avalonmediacard.presentation.screens.admin.action.loadUsers
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onCreateUserClicked
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onDeleteUser
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onJackettApiKeyChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onJackettShareChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onJackettUrlChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onPasswordChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onProwlarrApiKeyChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onProwlarrShareChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onProwlarrUrlChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onResetUserPassword
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onTabSelected
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onTmdbShareChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onTmdbTokenChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onTorrServerHostChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onTorrServerLoginChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onTorrServerPasswordChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onTorrServerShareChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onTorrServerUseGstChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onUserRoleChange
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onUserStatusChange
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onUsernameChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.reloadPlugins
import org.ensodai.avalonmediacard.presentation.screens.admin.action.saveGlobalIntegrations
import org.ensodai.avalonmediacard.presentation.screens.admin.action.saveJackettSettings
import org.ensodai.avalonmediacard.presentation.screens.admin.action.saveProwlarrSettings
import org.ensodai.avalonmediacard.presentation.screens.admin.action.saveTmdbSettings
import org.ensodai.avalonmediacard.presentation.screens.admin.action.saveTorrServerSettings
import org.ensodai.avalonmediacard.presentation.screens.admin.action.testJackettConnection
import org.ensodai.avalonmediacard.presentation.screens.admin.action.testProwlarrConnection
import org.ensodai.avalonmediacard.presentation.screens.admin.action.testTmdbConnection
import org.ensodai.avalonmediacard.presentation.screens.admin.action.testTorrServerConnection
import org.ensodai.avalonmediacard.presentation.screens.admin.action.openPluginProxiesDialog
import org.ensodai.avalonmediacard.presentation.screens.admin.action.closePluginProxiesDialog
import org.ensodai.avalonmediacard.presentation.screens.admin.action.selectPluginForEdit
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onEditProxyEnabledChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onEditProxyTypeChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onEditProxyHostChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onEditProxyPortChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onEditProxyUsernameChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onEditProxyPasswordChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.testPluginProxy
import org.ensodai.avalonmediacard.presentation.screens.admin.action.TmdbProxyActions
import org.ensodai.avalonmediacard.presentation.screens.admin.action.TmdbProxyFieldActions
import org.ensodai.avalonmediacard.presentation.screens.admin.action.TmdbProxyScopeActions
import org.ensodai.avalonmediacard.presentation.screens.admin.action.closeTmdbProxyDialog
import org.ensodai.avalonmediacard.presentation.screens.admin.action.loadTmdbProxySummary
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onTmdbProxyApiChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onTmdbProxyEnabledChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onTmdbProxyHostChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onTmdbProxyImagesChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onTmdbProxyPasswordChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onTmdbProxyPortChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onTmdbProxyTypeChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.onTmdbProxyUsernameChanged
import org.ensodai.avalonmediacard.presentation.screens.admin.action.openTmdbProxyDialog
import org.ensodai.avalonmediacard.presentation.screens.admin.action.savePluginProxy
import org.ensodai.avalonmediacard.presentation.screens.admin.action.saveTmdbProxy
import org.ensodai.avalonmediacard.presentation.screens.admin.action.testTmdbProxy
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.AdminViewState
import org.koin.core.annotation.Factory

@Factory
class AdminViewModel(
    addUserUseCase: AddUserUseCase,
    private val getUsersUseCase: GetUsersUseCase,
    updateUserStatusUseCase: UpdateUserStatusUseCase,
    updateUserRoleUseCase: UpdateUserRoleUseCase,
    deleteUserUseCase: DeleteUserUseCase,
    resetUserPasswordUseCase: ResetUserPasswordUseCase,
    private val getGlobalIntegrationSettingsUseCase: GetGlobalIntegrationSettingsUseCase,
    updateGlobalIntegrationSettingsUseCase: UpdateGlobalIntegrationSettingsUseCase,
    updateTmdbSettingsUseCase: UpdateTmdbSettingsUseCase,
    updateTorrServerSettingsUseCase: UpdateTorrServerSettingsUseCase,
    updateProwlarrSettingsUseCase: UpdateProwlarrSettingsUseCase,
    updateJackettSettingsUseCase: UpdateJackettSettingsUseCase,
    testTmdbConnectionUseCase: TestTmdbConnectionUseCase,
    testTorrServerConnectionUseCase: TestTorrServerConnectionUseCase,
    testProwlarrConnectionUseCase: TestProwlarrConnectionUseCase,
    testJackettConnectionUseCase: TestJackettConnectionUseCase,
    private val getSystemInfoUseCase: GetSystemInfoUseCase,
    clearDiscoverCacheUseCase: ClearDiscoverCacheUseCase,
    clearFeedCacheUseCase: ClearFeedCacheUseCase,
    clearMediaCacheUseCase: ClearMediaCacheUseCase,
    reloadPluginsUseCase: ReloadPluginsUseCase,
    getPluginProxySettingsUseCase: GetPluginProxySettingsUseCase,
    updatePluginProxySettingUseCase: UpdatePluginProxySettingUseCase,
    testPluginProxyUseCase: TestPluginProxyUseCase,
    getTmdbProxySettingUseCase: GetTmdbProxySettingUseCase,
    updateTmdbProxySettingUseCase: UpdateTmdbProxySettingUseCase,
    testTmdbProxyUseCase: TestTmdbProxyUseCase,
    appSettingsStorage: AppSettingsStorage,
    manifestRepository: GlobalManifestRepository,
    private val tokenStorage: TokenStorage
) : BaseViewModel<AdminViewState, AdminActions>(
    initialState = AdminViewState(
        currentUserId = tokenStorage.cachedUserId,
        currentUsername = tokenStorage.cachedUsername
    )
) {

    init {
        viewModelScope.launch {
            tokenStorage.userId.collect { uid ->
                updateViewState { it.copy(currentUserId = uid) }
            }
        }
        viewModelScope.launch {
            tokenStorage.username.collect { uname ->
                updateViewState { it.copy(currentUsername = uname) }
            }
        }
        loadUsers(getUsersUseCase)
        loadGlobalIntegrations(getGlobalIntegrationSettingsUseCase)
        loadTmdbProxySummary(getTmdbProxySettingUseCase)
        loadSystemInfo(getSystemInfoUseCase)
    }

    override val actions = AdminActions(
        onTabSelected = ::onTabSelected,
        onUsernameChanged = ::onUsernameChanged,
        onPasswordChanged = ::onPasswordChanged,
        onCreateUserClicked = { onCreateUserClicked(addUserUseCase) },
        clearMessages = ::clearMessages,
        loadUsers = { loadUsers(getUsersUseCase) },
        onUserStatusChange = { userId, status ->
            onUserStatusChange(userId, status, updateUserStatusUseCase, getUsersUseCase)
        },
        onUserRoleChange = { userId, role -> onUserRoleChange(userId, role, updateUserRoleUseCase, getUsersUseCase) },
        onResetUserPassword = { userId, newPassword ->
            onResetUserPassword(userId, newPassword, resetUserPasswordUseCase)
        },
        onDeleteUser = { userId -> onDeleteUser(userId, deleteUserUseCase, getUsersUseCase) },
        onTmdbTokenChanged = ::onTmdbTokenChanged,
        onTmdbShareChanged = ::onTmdbShareChanged,
        onTorrServerHostChanged = ::onTorrServerHostChanged,
        onTorrServerLoginChanged = ::onTorrServerLoginChanged,
        onTorrServerPasswordChanged = ::onTorrServerPasswordChanged,
        onTorrServerShareChanged = ::onTorrServerShareChanged,
        onTorrServerUseGstChanged = ::onTorrServerUseGstChanged,
        onProwlarrUrlChanged = ::onProwlarrUrlChanged,
        onProwlarrApiKeyChanged = ::onProwlarrApiKeyChanged,
        onProwlarrShareChanged = ::onProwlarrShareChanged,
        onTestProwlarrConnection = { testProwlarrConnection(testProwlarrConnectionUseCase) },
        onJackettUrlChanged = ::onJackettUrlChanged,
        onJackettApiKeyChanged = ::onJackettApiKeyChanged,
        onJackettShareChanged = ::onJackettShareChanged,
        onTestJackettConnection = { testJackettConnection(testJackettConnectionUseCase) },
        onTestTmdbConnection = { testTmdbConnection(testTmdbConnectionUseCase) },
        onTestTorrServerConnection = { testTorrServerConnection(testTorrServerConnectionUseCase) },
        onSaveTmdbSettings = { saveTmdbSettings(updateTmdbSettingsUseCase, manifestRepository, appSettingsStorage) },
        onSaveTorrServerSettings = { saveTorrServerSettings(updateTorrServerSettingsUseCase, appSettingsStorage) },
        onSaveProwlarrSettings = { saveProwlarrSettings(updateProwlarrSettingsUseCase, appSettingsStorage) },
        onSaveJackettSettings = { saveJackettSettings(updateJackettSettingsUseCase, appSettingsStorage) },
        loadGlobalIntegrations = { loadGlobalIntegrations(getGlobalIntegrationSettingsUseCase) },
        saveGlobalIntegrations = {
            saveGlobalIntegrations(updateGlobalIntegrationSettingsUseCase, manifestRepository, appSettingsStorage)
        },
        loadSystemInfo = { loadSystemInfo(getSystemInfoUseCase) },
        onClearDiscoverCache = { clearDiscoverCache(clearDiscoverCacheUseCase, getSystemInfoUseCase) },
        onClearFeedCache = { clearFeedCache(clearFeedCacheUseCase, getSystemInfoUseCase) },
        onClearMediaCache = { clearMediaCache(clearMediaCacheUseCase, getSystemInfoUseCase) },
        onReloadPlugins = { reloadPlugins(reloadPluginsUseCase, getSystemInfoUseCase) },
        onOpenPluginProxiesDialog = { openPluginProxiesDialog(getPluginProxySettingsUseCase) },
        onClosePluginProxiesDialog = ::closePluginProxiesDialog,
        onSelectPluginForEdit = ::selectPluginForEdit,
        onEditProxyEnabledChanged = ::onEditProxyEnabledChanged,
        onEditProxyTypeChanged = ::onEditProxyTypeChanged,
        onEditProxyHostChanged = ::onEditProxyHostChanged,
        onEditProxyPortChanged = ::onEditProxyPortChanged,
        onEditProxyUsernameChanged = ::onEditProxyUsernameChanged,
        onEditProxyPasswordChanged = ::onEditProxyPasswordChanged,
        onTestPluginProxy = { testPluginProxy(testPluginProxyUseCase) },
        onSavePluginProxy = { savePluginProxy(updatePluginProxySettingUseCase, getPluginProxySettingsUseCase) },
        tmdbProxy = TmdbProxyActions(
            onOpenDialog = { openTmdbProxyDialog(getTmdbProxySettingUseCase) },
            onCloseDialog = ::closeTmdbProxyDialog,
            onTest = { testTmdbProxy(testTmdbProxyUseCase) },
            onSave = { saveTmdbProxy(updateTmdbProxySettingUseCase, getTmdbProxySettingUseCase) },
            fields = TmdbProxyFieldActions(
                onEnabledChanged = ::onTmdbProxyEnabledChanged,
                onTypeChanged = ::onTmdbProxyTypeChanged,
                onHostChanged = ::onTmdbProxyHostChanged,
                onPortChanged = ::onTmdbProxyPortChanged,
                onUsernameChanged = ::onTmdbProxyUsernameChanged,
                onPasswordChanged = ::onTmdbProxyPasswordChanged
            ),
            scope = TmdbProxyScopeActions(
                onProxyApiChanged = ::onTmdbProxyApiChanged,
                onProxyImagesChanged = ::onTmdbProxyImagesChanged
            )
        )
    )
}
