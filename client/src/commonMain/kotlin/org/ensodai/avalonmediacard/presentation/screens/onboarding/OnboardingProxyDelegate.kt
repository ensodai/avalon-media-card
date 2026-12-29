package org.ensodai.avalonmediacard.presentation.screens.onboarding

import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.admin_plugin_proxy_error_fmt
import avalonmediacard.client.generated.resources.admin_plugin_proxy_host_required
import avalonmediacard.client.generated.resources.admin_plugin_proxy_network_error
import avalonmediacard.client.generated.resources.admin_plugin_proxy_save_error
import avalonmediacard.client.generated.resources.admin_plugin_proxy_save_success
import avalonmediacard.client.generated.resources.admin_plugin_proxy_test_failed
import avalonmediacard.client.generated.resources.admin_plugin_proxy_test_success
import avalonmediacard.client.generated.resources.admin_tmdb_proxy_load_error
import avalonmediacard.client.generated.resources.admin_tmdb_proxy_scope_required
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.admin.TestTmdbProxyRequest
import org.ensodai.avalonmediacard.contract.admin.TmdbProxySettingDto
import org.ensodai.avalonmediacard.contract.admin.UpdateTmdbProxyRequest
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.GetTmdbProxySettingUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.TestTmdbProxyUseCase
import org.ensodai.avalonmediacard.domain.useCases.adminScreenUseCase.UpdateTmdbProxySettingUseCase
import org.ensodai.avalonmediacard.presentation.screens.admin.action.TmdbProxyActions
import org.ensodai.avalonmediacard.presentation.screens.admin.action.TmdbProxyFieldActions
import org.ensodai.avalonmediacard.presentation.screens.admin.action.TmdbProxyScopeActions
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.TmdbProxyEditorState
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.TmdbProxyFormState
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.TmdbProxyScopeState
import org.jetbrains.compose.resources.getString

private const val DEFAULT_PROXY_PORT = 8080

internal class OnboardingProxyDelegate(
    private val scope: CoroutineScope,
    private val getTmdbProxySettingUseCase: GetTmdbProxySettingUseCase,
    private val testTmdbProxyUseCase: TestTmdbProxyUseCase,
    private val updateTmdbProxySettingUseCase: UpdateTmdbProxySettingUseCase,
    private val currentEditor: () -> TmdbProxyEditorState,
    private val updateEditor: ((TmdbProxyEditorState) -> TmdbProxyEditorState) -> Unit
) {
    fun buildActions(): TmdbProxyActions = TmdbProxyActions(
        onOpenDialog = ::openDialog,
        onCloseDialog = { updateEditor { it.copy(isDialogOpen = false) } },
        onTest = ::testProxy,
        onSave = ::saveProxy,
        fields = buildFieldActions(),
        scope = buildScopeActions()
    )

    private fun buildFieldActions(): TmdbProxyFieldActions = TmdbProxyFieldActions(
        onEnabledChanged = { enabled ->
            updateForm { it.copy(isEnabled = enabled) }
        },
        onTypeChanged = { type -> updateForm { it.copy(type = type) } },
        onHostChanged = { host -> updateForm { it.copy(host = host) } },
        onPortChanged = { port ->
            updateForm { it.copy(port = port.filter(Char::isDigit)) }
        },
        onUsernameChanged = { user -> updateForm { it.copy(username = user) } },
        onPasswordChanged = { pass -> updateForm { it.copy(password = pass) } }
    )

    private fun buildScopeActions(): TmdbProxyScopeActions = TmdbProxyScopeActions(
        onProxyApiChanged = { enabled ->
            updateEditor {
                it.copy(
                    scope = it.scope.copy(proxyApi = enabled),
                    status = it.status.copy(testResult = null, testSuccess = null, saveResult = null)
                )
            }
        },
        onProxyImagesChanged = { enabled ->
            updateEditor {
                it.copy(
                    scope = it.scope.copy(proxyImages = enabled),
                    status = it.status.copy(testResult = null, testSuccess = null, saveResult = null)
                )
            }
        }
    )

    private fun updateForm(transform: (TmdbProxyFormState) -> TmdbProxyFormState) {
        updateEditor {
            it.copy(
                form = transform(it.form),
                status = it.status.copy(testResult = null, testSuccess = null, saveResult = null)
            )
        }
    }

    private fun openDialog() {
        updateEditor { it.copy(isDialogOpen = true, isLoading = true) }
        scope.launch {
            getTmdbProxySettingUseCase()
                .onSuccess { setting -> applyLoadedSetting(setting) }
                .onFailure { err ->
                    val msg = getString(Res.string.admin_tmdb_proxy_load_error)
                    updateEditor {
                        it.copy(
                            isLoading = false,
                            status = it.status.copy(saveResult = err.message ?: msg)
                        )
                    }
                }
        }
    }

    private fun applyLoadedSetting(setting: TmdbProxySettingDto) {
        updateEditor {
            it.copy(
                savedSetting = setting,
                isLoading = false,
                form = TmdbProxyFormState(
                    isEnabled = setting.isEnabled,
                    type = setting.type,
                    host = setting.host,
                    port = setting.port.toString(),
                    username = setting.username.orEmpty(),
                    password = setting.password.orEmpty()
                ),
                scope = TmdbProxyScopeState(
                    proxyApi = setting.proxyApi,
                    proxyImages = setting.proxyImages
                ),
                status = it.status.copy(testResult = null, testSuccess = null, saveResult = null)
            )
        }
    }

    private fun testProxy() {
        val editor = currentEditor()
        val port = editor.form.port.toIntOrNull() ?: DEFAULT_PROXY_PORT
        scope.launch {
            if (editor.form.host.isBlank()) {
                val msg = getString(Res.string.admin_plugin_proxy_host_required)
                updateEditor { it.copy(status = it.status.copy(testSuccess = false, testResult = msg)) }
                return@launch
            }
            if (!editor.scope.hasSelectedScope) {
                val msg = getString(Res.string.admin_tmdb_proxy_scope_required)
                updateEditor { it.copy(status = it.status.copy(testSuccess = false, testResult = msg)) }
                return@launch
            }
            executeTestProxy(editor, port)
        }
    }

    private suspend fun executeTestProxy(editor: TmdbProxyEditorState, port: Int) {
        updateEditor {
            it.copy(status = it.status.copy(isTesting = true, testResult = null, testSuccess = null))
        }
        val request = TestTmdbProxyRequest(
            type = editor.form.type,
            host = editor.form.host.trim(),
            port = port,
            username = editor.form.username.trim().ifBlank { null },
            password = editor.form.password.ifBlank { null }
        )
        testTmdbProxyUseCase(request).fold(
            onSuccess = { response ->
                val okMsg = getString(Res.string.admin_plugin_proxy_test_success)
                val failMsg = response.error ?: getString(Res.string.admin_plugin_proxy_test_failed)
                updateEditor {
                    it.copy(
                        status = it.status.copy(
                            isTesting = false,
                            testSuccess = response.success,
                            testResult = if (response.success) okMsg else failMsg
                        )
                    )
                }
            },
            onFailure = { err ->
                val fallback = getString(Res.string.admin_plugin_proxy_network_error)
                val formatted = getString(Res.string.admin_plugin_proxy_error_fmt, err.message ?: fallback)
                updateEditor {
                    it.copy(status = it.status.copy(isTesting = false, testSuccess = false, testResult = formatted))
                }
            }
        )
    }

    private fun saveProxy() {
        val editor = currentEditor()
        val port = editor.form.port.toIntOrNull() ?: DEFAULT_PROXY_PORT
        scope.launch {
            updateEditor { it.copy(status = it.status.copy(isSaving = true, saveResult = null)) }
            val request = UpdateTmdbProxyRequest(
                isEnabled = editor.form.isEnabled,
                type = editor.form.type,
                host = editor.form.host.trim(),
                port = port,
                username = editor.form.username.trim().ifBlank { null },
                password = editor.form.password.ifBlank { null },
                proxyApi = editor.scope.proxyApi,
                proxyImages = editor.scope.proxyImages
            )
            updateTmdbProxySettingUseCase(request).fold(
                onSuccess = { response -> applySaveResponse(response.success, response.error, request) },
                onFailure = { err ->
                    val fallback = getString(Res.string.admin_plugin_proxy_save_error)
                    updateEditor {
                        it.copy(status = it.status.copy(isSaving = false, saveResult = err.message ?: fallback))
                    }
                }
            )
        }
    }

    private suspend fun applySaveResponse(
        success: Boolean,
        error: String?,
        request: UpdateTmdbProxyRequest
    ) {
        if (success) {
            val savedDto = TmdbProxySettingDto(
                isEnabled = request.isEnabled,
                type = request.type,
                host = request.host,
                port = request.port,
                username = request.username,
                password = request.password,
                proxyApi = request.proxyApi,
                proxyImages = request.proxyImages
            )
            val okMsg = getString(Res.string.admin_plugin_proxy_save_success)
            updateEditor {
                it.copy(
                    savedSetting = savedDto,
                    isDialogOpen = false,
                    status = it.status.copy(isSaving = false, saveResult = okMsg)
                )
            }
        } else {
            val failMsg = error ?: getString(Res.string.admin_plugin_proxy_save_error)
            updateEditor {
                it.copy(status = it.status.copy(isSaving = false, saveResult = failMsg))
            }
        }
    }
}
