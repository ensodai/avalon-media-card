package org.ensodai.avalonmediacard.presentation.screens.admin.action

import org.ensodai.avalonmediacard.contract.admin.ProxyType
import org.ensodai.avalonmediacard.contract.common.UserId
import org.ensodai.avalonmediacard.contract.model.UserRole
import org.ensodai.avalonmediacard.contract.model.UserStatus
import org.ensodai.avalonmediacard.presentation.core.mvi.BaseActions
import org.ensodai.avalonmediacard.presentation.screens.admin.model.AdminTab

data class AdminActions(
    val onTabSelected: (AdminTab) -> Unit,
    val onUsernameChanged: (String) -> Unit,
    val onPasswordChanged: (String) -> Unit,
    val onCreateUserClicked: () -> Unit,
    val clearMessages: () -> Unit,
    val loadUsers: () -> Unit,
    val onUserStatusChange: (UserId, UserStatus) -> Unit,
    val onUserRoleChange: (UserId, UserRole) -> Unit,
    val onResetUserPassword: (UserId, String) -> Unit,
    val onDeleteUser: (UserId) -> Unit,
    
    // Integrations Tab
    val onTmdbTokenChanged: (String) -> Unit,
    val onTmdbShareChanged: (Boolean) -> Unit,
    val onTorrServerHostChanged: (String) -> Unit,
    val onTorrServerLoginChanged: (String) -> Unit,
    val onTorrServerPasswordChanged: (String) -> Unit,
    val onTorrServerShareChanged: (Boolean) -> Unit,
    val onTorrServerUseGstChanged: (Boolean) -> Unit,
    val onProwlarrUrlChanged: (String) -> Unit,
    val onProwlarrApiKeyChanged: (String) -> Unit,
    val onProwlarrShareChanged: (Boolean) -> Unit,
    val onTestProwlarrConnection: () -> Unit,
    val onJackettUrlChanged: (String) -> Unit,
    val onJackettApiKeyChanged: (String) -> Unit,
    val onJackettShareChanged: (Boolean) -> Unit,
    val onTestJackettConnection: () -> Unit,
    val onTestTmdbConnection: () -> Unit,
    val onTestTorrServerConnection: () -> Unit,
    val onSaveTmdbSettings: () -> Unit,
    val onSaveTorrServerSettings: () -> Unit,
    val onSaveProwlarrSettings: () -> Unit,
    val onSaveJackettSettings: () -> Unit,
    val loadGlobalIntegrations: () -> Unit,
    val saveGlobalIntegrations: () -> Unit,

    // System Tab
    val loadSystemInfo: () -> Unit,
    val onClearDiscoverCache: () -> Unit,
    val onClearFeedCache: () -> Unit,
    val onClearMediaCache: () -> Unit,
    val onReloadPlugins: () -> Unit,

    // Plugin Proxy Actions
    val onOpenPluginProxiesDialog: () -> Unit,
    val onClosePluginProxiesDialog: () -> Unit,
    val onSelectPluginForEdit: (String) -> Unit,
    val onEditProxyEnabledChanged: (Boolean) -> Unit,
    val onEditProxyTypeChanged: (ProxyType) -> Unit,
    val onEditProxyHostChanged: (String) -> Unit,
    val onEditProxyPortChanged: (String) -> Unit,
    val onEditProxyUsernameChanged: (String) -> Unit,
    val onEditProxyPasswordChanged: (String) -> Unit,
    val onTestPluginProxy: () -> Unit,
    val onSavePluginProxy: () -> Unit,

    // TMDB Proxy Actions
    val tmdbProxy: TmdbProxyActions
) : BaseActions
