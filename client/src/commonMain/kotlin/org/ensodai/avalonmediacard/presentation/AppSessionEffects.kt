package org.ensodai.avalonmediacard.presentation

import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.nav_oauth_auth_error
import avalonmediacard.client.generated.resources.nav_oauth_error
import avalonmediacard.client.generated.resources.nav_oauth_success
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.model.SidebarItem
import org.ensodai.avalonmediacard.contract.rpc.ActionRpcService
import org.ensodai.avalonmediacard.contract.rpc.AuthRpcService
import org.ensodai.avalonmediacard.contract.rpc.SduiRpcService
import org.ensodai.avalonmediacard.contract.slot.RefreshIntegrationsCommand
import org.ensodai.avalonmediacard.core.clearUrlQueryParameters
import org.ensodai.avalonmediacard.core.getUrlQueryParameters
import org.ensodai.avalonmediacard.data.repository.GlobalManifestRepository
import org.jetbrains.compose.resources.getString

private val logger = AppLogging.logger("AppSessionEffects")

@Suppress("LongParameterList")
internal fun CoroutineScope.launchAuthenticatedSync(
    manifestRepository: GlobalManifestRepository,
    sduiRpcService: SduiRpcService,
    authRpcService: AuthRpcService,
    actionRpcService: ActionRpcService,
    currentSelected: () -> SidebarItem?,
    onSidebarLoaded: (List<SidebarItem>, SidebarItem?) -> Unit,
    onStatusChange: (String) -> Unit
) {
    launch { refreshManifestSafe(manifestRepository) }
    launch { collectSidebarStream(sduiRpcService, currentSelected, onSidebarLoaded) }
    launch { processOAuthCallback(authRpcService, actionRpcService, onStatusChange) }
}

private suspend fun refreshManifestSafe(manifestRepository: GlobalManifestRepository) {
    try {
        manifestRepository.refreshManifest()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logger.w(e) { "Failed to refresh global manifest" }
    }
}

private suspend fun collectSidebarStream(
    sduiRpcService: SduiRpcService,
    currentSelected: () -> SidebarItem?,
    onItemsLoaded: (List<SidebarItem>, SidebarItem?) -> Unit
) {
    try {
        sduiRpcService.streamSidebar().collect { items ->
            val titles = items.map { it.title ?: it.itemId }
            logger.d { "[CLIENT_SIDEBAR_LOG] streamSidebar collected ${items.size} items: $titles" }
            val current = currentSelected()
            val nextSelected = if (current == null) {
                items.firstOrNull()
            } else {
                items.firstOrNull { it.itemId == current.itemId } ?: items.firstOrNull()
            }
            onItemsLoaded(items, nextSelected)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logger.w(e) { "Failed to collect sidebar stream" }
    }
}

private suspend fun processOAuthCallback(
    authRpcService: AuthRpcService,
    actionRpcService: ActionRpcService,
    onStatusChange: (String) -> Unit
) {
    val params = getUrlQueryParameters()
    val code = params["code"]
    val state = params["state"]
    if (code.isNullOrBlank() || state.isNullOrBlank()) return

    try {
        val success = authRpcService.exchangeOAuthCode(service = state, code = code)
        if (success) {
            val formattedState = state.replaceFirstChar { it.uppercase() }
            onStatusChange(getString(Res.string.nav_oauth_success, formattedState))
            refreshIntegrationsAfterOAuth(actionRpcService, state)
        } else {
            onStatusChange(getString(Res.string.nav_oauth_error, state))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        onStatusChange(getString(Res.string.nav_oauth_auth_error, e.message.orEmpty()))
    } finally {
        clearUrlQueryParameters()
    }
}

private suspend fun refreshIntegrationsAfterOAuth(
    actionRpcService: ActionRpcService,
    state: String
) {
    try {
        val _ = actionRpcService.handleAction(RefreshIntegrationsCommand(service = state))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logger.w(e) { "Failed to refresh integrations after OAuth" }
    }
}
