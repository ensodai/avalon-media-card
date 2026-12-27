package org.ensodai.avalonmediacard.presentation.screens.admin.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.admin_integrations_jackett_desc
import avalonmediacard.client.generated.resources.admin_integrations_jackett_key
import avalonmediacard.client.generated.resources.admin_integrations_jackett_provide_all
import avalonmediacard.client.generated.resources.admin_integrations_jackett_provide_desc
import avalonmediacard.client.generated.resources.admin_integrations_jackett_url_hint
import avalonmediacard.client.generated.resources.admin_integrations_login_optional
import avalonmediacard.client.generated.resources.admin_integrations_password_optional
import avalonmediacard.client.generated.resources.admin_integrations_provide_all
import avalonmediacard.client.generated.resources.admin_integrations_prowlarr_desc
import avalonmediacard.client.generated.resources.admin_integrations_prowlarr_key
import avalonmediacard.client.generated.resources.admin_integrations_prowlarr_provide_all
import avalonmediacard.client.generated.resources.admin_integrations_prowlarr_provide_desc
import avalonmediacard.client.generated.resources.admin_integrations_prowlarr_url_hint
import avalonmediacard.client.generated.resources.admin_integrations_shared_desc
import avalonmediacard.client.generated.resources.admin_integrations_shared_providers
import avalonmediacard.client.generated.resources.admin_integrations_tmdb_desc
import avalonmediacard.client.generated.resources.admin_integrations_tmdb_fallback_hint
import avalonmediacard.client.generated.resources.admin_integrations_torrserver_desc
import avalonmediacard.client.generated.resources.admin_integrations_torrserver_gst
import avalonmediacard.client.generated.resources.admin_integrations_torrserver_gst_desc
import avalonmediacard.client.generated.resources.admin_integrations_torrserver_provide_all
import avalonmediacard.client.generated.resources.admin_integrations_torrserver_url_hint
import com.composables.icons.lucide.Film
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.Key
import com.composables.icons.lucide.KeyRound
import com.composables.icons.lucide.Layers
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.Server
import com.composables.icons.lucide.User
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.AvalonTextField
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.admin.action.AdminActions
import org.ensodai.avalonmediacard.presentation.screens.admin.components.proxy.TmdbProxyDialog
import org.ensodai.avalonmediacard.presentation.screens.admin.components.proxy.TmdbProxyStatusRow
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.AdminViewState
import org.jetbrains.compose.resources.stringResource

@Composable
fun AdminIntegrationsTab(
    state: AdminViewState,
    actions: AdminActions
) {
    LaunchedEffect(Unit) {
        actions.loadGlobalIntegrations()
    }

    val isInitialLoading = state.isIntegrationsLoading &&
        state.tmdbReadTokenInput.isEmpty() &&
        state.torrServerHostInput.isEmpty() &&
        state.prowlarrUrlInput.isEmpty() &&
        state.jackettUrlInput.isEmpty()

    if (isInitialLoading) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            AvalonCircularProgressIndicator(color = AvalonTheme.colors.accentPrimary)
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        SharedProvidersBanner()
        TmdbIntegrationSection(state = state, actions = actions)
        TorrServerIntegrationSection(state = state, actions = actions)
        ProwlarrIntegrationSection(state = state, actions = actions)
        JackettIntegrationSection(state = state, actions = actions)
        AdminAiProviderSection()
        Spacer(modifier = Modifier.height(32.dp))
    }

    TmdbProxyDialog(state = state.tmdbProxy, actions = actions.tmdbProxy)
}

@Composable
private fun SharedProvidersBanner() {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.container)
            .background(colors.bgSurface)
            .border(1.dp, colors.borderSubtle, shapes.container)
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            AvalonText(
                text = stringResource(Res.string.admin_integrations_shared_providers),
                style = AvalonTheme.typography.sectionTitle,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            AvalonText(
                text = stringResource(Res.string.admin_integrations_shared_desc),
                style = AvalonTheme.typography.metadata,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
private fun TmdbIntegrationSection(
    state: AdminViewState,
    actions: AdminActions
) {
    AdminIntegrationProviderCard(
        icon = Lucide.Film,
        title = "TMDB (The Movie Database)",
        description = stringResource(Res.string.admin_integrations_tmdb_desc),
        isConfigured = state.tmdbReadTokenInput.isNotBlank(),
        testResult = state.tmdbTestResult,
        testSuccess = state.tmdbTestSuccess,
        isTesting = state.isTmdbTesting,
        isSaving = state.isTmdbSaving,
        onTest = actions.onTestTmdbConnection,
        onSave = actions.onSaveTmdbSettings
    ) {
        AvalonTextField(
            value = state.tmdbReadTokenInput,
            onValueChange = actions.onTmdbTokenChanged,
            placeholder = "TMDB Read Access Token (v4)",
            leadingIcon = { AdminFieldLeadingIcon(Lucide.Key) },
            modifier = Modifier.fillMaxWidth()
        )
        AdminIntegrationSwitchRow(
            title = stringResource(Res.string.admin_integrations_provide_all),
            description = stringResource(Res.string.admin_integrations_tmdb_fallback_hint),
            checked = state.tmdbShareWithUsers,
            onCheckedChange = actions.onTmdbShareChanged
        )
        TmdbProxyStatusRow(
            savedSetting = state.tmdbProxy.savedSetting,
            onConfigureClick = actions.tmdbProxy.onOpenDialog
        )
    }
}

@Composable
private fun TorrServerIntegrationSection(
    state: AdminViewState,
    actions: AdminActions
) {
    AdminIntegrationProviderCard(
        icon = Lucide.Server,
        title = "TorrServer",
        description = stringResource(Res.string.admin_integrations_torrserver_desc),
        isConfigured = state.torrServerHostInput.isNotBlank(),
        testResult = state.torrServerTestResult,
        testSuccess = state.torrServerTestSuccess,
        isTesting = state.isTorrServerTesting,
        isSaving = state.isTorrServerSaving,
        onTest = actions.onTestTorrServerConnection,
        onSave = actions.onSaveTorrServerSettings
    ) {
        AvalonTextField(
            value = state.torrServerHostInput,
            onValueChange = actions.onTorrServerHostChanged,
            placeholder = stringResource(Res.string.admin_integrations_torrserver_url_hint),
            leadingIcon = { AdminFieldLeadingIcon(Lucide.Globe) },
            modifier = Modifier.fillMaxWidth()
        )
        TorrServerCredentialsRow(state = state, actions = actions)
        AdminIntegrationSwitchRow(
            title = stringResource(Res.string.admin_integrations_provide_all),
            description = stringResource(Res.string.admin_integrations_torrserver_provide_all),
            checked = state.torrServerShareWithUsers,
            onCheckedChange = actions.onTorrServerShareChanged
        )
        AdminIntegrationSwitchRow(
            title = stringResource(Res.string.admin_integrations_torrserver_gst),
            description = stringResource(Res.string.admin_integrations_torrserver_gst_desc),
            checked = state.torrServerUseGst,
            onCheckedChange = actions.onTorrServerUseGstChanged
        )
    }
}

@Composable
private fun TorrServerCredentialsRow(
    state: AdminViewState,
    actions: AdminActions
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AvalonTextField(
            value = state.torrServerLoginInput,
            onValueChange = actions.onTorrServerLoginChanged,
            placeholder = stringResource(Res.string.admin_integrations_login_optional),
            leadingIcon = { AdminFieldLeadingIcon(Lucide.User) },
            modifier = Modifier.weight(1f)
        )
        AvalonTextField(
            value = state.torrServerPasswordInput,
            onValueChange = actions.onTorrServerPasswordChanged,
            placeholder = stringResource(Res.string.admin_integrations_password_optional),
            isPassword = true,
            leadingIcon = { AdminFieldLeadingIcon(Lucide.Lock) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ProwlarrIntegrationSection(
    state: AdminViewState,
    actions: AdminActions
) {
    AdminIntegrationProviderCard(
        icon = Lucide.Search,
        title = "Prowlarr",
        description = stringResource(Res.string.admin_integrations_prowlarr_desc),
        isConfigured = state.prowlarrUrlInput.isNotBlank() && state.prowlarrApiKeyInput.isNotBlank(),
        testResult = state.prowlarrTestResult,
        testSuccess = state.prowlarrTestSuccess,
        isTesting = state.isProwlarrTesting,
        isSaving = state.isProwlarrSaving,
        onTest = actions.onTestProwlarrConnection,
        onSave = actions.onSaveProwlarrSettings
    ) {
        AvalonTextField(
            value = state.prowlarrUrlInput,
            onValueChange = actions.onProwlarrUrlChanged,
            placeholder = stringResource(Res.string.admin_integrations_prowlarr_url_hint),
            leadingIcon = { AdminFieldLeadingIcon(Lucide.Globe) },
            modifier = Modifier.fillMaxWidth()
        )
        AvalonTextField(
            value = state.prowlarrApiKeyInput,
            onValueChange = actions.onProwlarrApiKeyChanged,
            placeholder = stringResource(Res.string.admin_integrations_prowlarr_key),
            isPassword = true,
            leadingIcon = { AdminFieldLeadingIcon(Lucide.KeyRound) },
            modifier = Modifier.fillMaxWidth()
        )
        AdminIntegrationSwitchRow(
            title = stringResource(Res.string.admin_integrations_prowlarr_provide_all),
            description = stringResource(Res.string.admin_integrations_prowlarr_provide_desc),
            checked = state.prowlarrShareWithUsers,
            onCheckedChange = actions.onProwlarrShareChanged
        )
    }
}

@Composable
private fun JackettIntegrationSection(
    state: AdminViewState,
    actions: AdminActions
) {
    AdminIntegrationProviderCard(
        icon = Lucide.Layers,
        title = "Jackett",
        description = stringResource(Res.string.admin_integrations_jackett_desc),
        isConfigured = state.jackettUrlInput.isNotBlank() && state.jackettApiKeyInput.isNotBlank(),
        testResult = state.jackettTestResult,
        testSuccess = state.jackettTestSuccess,
        isTesting = state.isJackettTesting,
        isSaving = state.isJackettSaving,
        onTest = actions.onTestJackettConnection,
        onSave = actions.onSaveJackettSettings
    ) {
        AvalonTextField(
            value = state.jackettUrlInput,
            onValueChange = actions.onJackettUrlChanged,
            placeholder = stringResource(Res.string.admin_integrations_jackett_url_hint),
            leadingIcon = { AdminFieldLeadingIcon(Lucide.Globe) },
            modifier = Modifier.fillMaxWidth()
        )
        AvalonTextField(
            value = state.jackettApiKeyInput,
            onValueChange = actions.onJackettApiKeyChanged,
            placeholder = stringResource(Res.string.admin_integrations_jackett_key),
            isPassword = true,
            leadingIcon = { AdminFieldLeadingIcon(Lucide.KeyRound) },
            modifier = Modifier.fillMaxWidth()
        )
        AdminIntegrationSwitchRow(
            title = stringResource(Res.string.admin_integrations_jackett_provide_all),
            description = stringResource(Res.string.admin_integrations_jackett_provide_desc),
            checked = state.jackettShareWithUsers,
            onCheckedChange = actions.onJackettShareChanged
        )
    }
}
