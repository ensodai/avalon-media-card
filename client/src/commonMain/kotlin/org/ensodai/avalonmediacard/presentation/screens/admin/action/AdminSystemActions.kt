package org.ensodai.avalonmediacard.presentation.screens.admin.action

import androidx.lifecycle.viewModelScope
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.admin_msg_cache_feed_flushed
import avalonmediacard.client.generated.resources.admin_msg_cache_media_flushed
import avalonmediacard.client.generated.resources.admin_msg_cache_tmdb_flushed
import avalonmediacard.client.generated.resources.admin_msg_error_flush_cache
import avalonmediacard.client.generated.resources.admin_msg_error_flush_feed
import avalonmediacard.client.generated.resources.admin_msg_error_flush_media
import avalonmediacard.client.generated.resources.admin_msg_error_load_system
import avalonmediacard.client.generated.resources.admin_msg_error_reload_plugins
import avalonmediacard.client.generated.resources.admin_msg_plugins_reloaded
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.admin.AdminActionResponse
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.ClearDiscoverCacheUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.ClearFeedCacheUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.ClearMediaCacheUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.GetSystemInfoUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.ReloadPluginsUseCase
import org.ensodai.avalonmediacard.presentation.screens.admin.AdminViewModel
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

fun AdminViewModel.loadSystemInfo(getSystemInfoUseCase: GetSystemInfoUseCase) {
    updateViewState { it.copy(isSystemLoading = true) }
    viewModelScope.launch {
        getSystemInfoUseCase().fold(
            onSuccess = { info ->
                updateViewState { it.copy(isSystemLoading = false, systemInfo = info) }
            },
            onFailure = { error ->
                val msg = getString(Res.string.admin_msg_error_load_system, error.message.orEmpty())
                updateViewState { it.copy(isSystemLoading = false, systemActionMessage = msg) }
            }
        )
    }
}

fun AdminViewModel.clearDiscoverCache(
    clearDiscoverCacheUseCase: ClearDiscoverCacheUseCase,
    getSystemInfoUseCase: GetSystemInfoUseCase
) {
    runSystemAction(
        getSystemInfoUseCase = getSystemInfoUseCase,
        defaultSuccessRes = Res.string.admin_msg_cache_tmdb_flushed,
        errorFmtRes = Res.string.admin_msg_error_flush_cache
    ) { clearDiscoverCacheUseCase() }
}

fun AdminViewModel.clearFeedCache(
    clearFeedCacheUseCase: ClearFeedCacheUseCase,
    getSystemInfoUseCase: GetSystemInfoUseCase
) {
    runSystemAction(
        getSystemInfoUseCase = getSystemInfoUseCase,
        defaultSuccessRes = Res.string.admin_msg_cache_feed_flushed,
        errorFmtRes = Res.string.admin_msg_error_flush_feed
    ) { clearFeedCacheUseCase() }
}

fun AdminViewModel.clearMediaCache(
    clearMediaCacheUseCase: ClearMediaCacheUseCase,
    getSystemInfoUseCase: GetSystemInfoUseCase
) {
    runSystemAction(
        getSystemInfoUseCase = getSystemInfoUseCase,
        defaultSuccessRes = Res.string.admin_msg_cache_media_flushed,
        errorFmtRes = Res.string.admin_msg_error_flush_media
    ) { clearMediaCacheUseCase() }
}

fun AdminViewModel.reloadPlugins(
    reloadPluginsUseCase: ReloadPluginsUseCase,
    getSystemInfoUseCase: GetSystemInfoUseCase
) {
    runSystemAction(
        getSystemInfoUseCase = getSystemInfoUseCase,
        defaultSuccessRes = Res.string.admin_msg_plugins_reloaded,
        errorFmtRes = Res.string.admin_msg_error_reload_plugins
    ) { reloadPluginsUseCase() }
}

private fun AdminViewModel.runSystemAction(
    getSystemInfoUseCase: GetSystemInfoUseCase,
    defaultSuccessRes: StringResource,
    errorFmtRes: StringResource,
    call: suspend () -> Result<AdminActionResponse>
) {
    updateViewState { it.copy(isSystemActionLoading = true, systemActionMessage = null) }
    viewModelScope.launch {
        call().fold(
            onSuccess = { res ->
                val defaultMsg = getString(defaultSuccessRes)
                updateViewState {
                    it.copy(
                        isSystemActionLoading = false,
                        systemActionMessage = res.error ?: defaultMsg
                    )
                }
                loadSystemInfo(getSystemInfoUseCase)
            },
            onFailure = { err ->
                val msg = getString(errorFmtRes, err.message.orEmpty())
                updateViewState {
                    it.copy(
                        isSystemActionLoading = false,
                        systemActionMessage = msg
                    )
                }
            }
        )
    }
}
