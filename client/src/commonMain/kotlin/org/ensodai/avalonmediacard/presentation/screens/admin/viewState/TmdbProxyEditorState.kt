package org.ensodai.avalonmediacard.presentation.screens.admin.viewState

import org.ensodai.avalonmediacard.contract.admin.ProxyType
import org.ensodai.avalonmediacard.contract.admin.TmdbProxySettingDto

data class TmdbProxyFormState(
    val isEnabled: Boolean = false,
    val type: ProxyType = ProxyType.HTTP,
    val host: String = "",
    val port: String = "8080",
    val username: String = "",
    val password: String = ""
)

data class TmdbProxyScopeState(
    val proxyApi: Boolean = true,
    val proxyImages: Boolean = true
) {
    val hasSelectedScope: Boolean
        get() = proxyApi || proxyImages
}

data class TmdbProxyStatusState(
    val isTesting: Boolean = false,
    val testResult: String? = null,
    val testSuccess: Boolean? = null,
    val isSaving: Boolean = false,
    val saveResult: String? = null
)

data class TmdbProxyEditorState(
    val savedSetting: TmdbProxySettingDto = TmdbProxySettingDto(),
    val isDialogOpen: Boolean = false,
    val isLoading: Boolean = false,
    val form: TmdbProxyFormState = TmdbProxyFormState(),
    val scope: TmdbProxyScopeState = TmdbProxyScopeState(),
    val status: TmdbProxyStatusState = TmdbProxyStatusState()
) {
    val canTest: Boolean
        get() = form.isEnabled && form.host.isNotBlank() && scope.hasSelectedScope && !status.isTesting

    val canSave: Boolean
        get() = when {
            status.isSaving || status.isTesting -> false
            !form.isEnabled -> true
            else -> status.testSuccess == true && form.host.isNotBlank() && scope.hasSelectedScope
        }
}
