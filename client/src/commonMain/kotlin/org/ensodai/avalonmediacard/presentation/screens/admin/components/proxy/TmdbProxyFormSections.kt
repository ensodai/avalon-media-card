package org.ensodai.avalonmediacard.presentation.screens.admin.components.proxy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.admin_plugin_proxy_host_example
import avalonmediacard.client.generated.resources.admin_plugin_proxy_host_placeholder
import avalonmediacard.client.generated.resources.admin_plugin_proxy_password_placeholder
import avalonmediacard.client.generated.resources.admin_plugin_proxy_port_placeholder
import avalonmediacard.client.generated.resources.admin_plugin_proxy_type_label
import avalonmediacard.client.generated.resources.admin_plugin_proxy_username_placeholder
import avalonmediacard.client.generated.resources.admin_tmdb_proxy_scope_api_desc
import avalonmediacard.client.generated.resources.admin_tmdb_proxy_scope_api_title
import avalonmediacard.client.generated.resources.admin_tmdb_proxy_scope_images_desc
import avalonmediacard.client.generated.resources.admin_tmdb_proxy_scope_images_title
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Server
import com.composables.icons.lucide.User
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.AvalonTextField
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.admin.action.TmdbProxyFieldActions
import org.ensodai.avalonmediacard.presentation.screens.admin.action.TmdbProxyScopeActions
import org.ensodai.avalonmediacard.presentation.screens.admin.components.AdminIntegrationSwitchRow
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.TmdbProxyFormState
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.TmdbProxyScopeState
import org.jetbrains.compose.resources.stringResource

private const val PORT_FIELD_WIDTH_DP = 130

@Composable
internal fun TmdbProxyFormFields(
    state: TmdbProxyFormState,
    actions: TmdbProxyFieldActions
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AvalonText(
                    text = stringResource(Res.string.admin_plugin_proxy_type_label),
                    style = AvalonTheme.typography.microCaption,
                    fontWeight = FontWeight.Medium,
                    color = AvalonTheme.colors.textSecondary
                )
                ProxyProtocolSelector(selectedType = state.type, onTypeSelected = actions.onTypeChanged)
            }
            TmdbProxyLabeledInput(
                label = stringResource(Res.string.admin_plugin_proxy_port_placeholder),
                value = state.port,
                onValueChange = actions.onPortChanged,
                placeholder = "8080",
                modifier = Modifier.width(PORT_FIELD_WIDTH_DP.dp)
            )
        }
        TmdbProxyLabeledInput(
            label = stringResource(Res.string.admin_plugin_proxy_host_placeholder),
            value = state.host,
            onValueChange = actions.onHostChanged,
            placeholder = stringResource(Res.string.admin_plugin_proxy_host_example),
            icon = Lucide.Server,
            modifier = Modifier.fillMaxWidth()
        )
        TmdbProxyCredentialsRow(state = state, actions = actions)
    }
}

@Composable
private fun TmdbProxyCredentialsRow(
    state: TmdbProxyFormState,
    actions: TmdbProxyFieldActions
) {
    val userLabel = stringResource(Res.string.admin_plugin_proxy_username_placeholder)
    val passLabel = stringResource(Res.string.admin_plugin_proxy_password_placeholder)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        TmdbProxyLabeledInput(
            label = userLabel,
            value = state.username,
            onValueChange = actions.onUsernameChanged,
            placeholder = userLabel,
            icon = Lucide.User,
            modifier = Modifier.weight(1f)
        )
        TmdbProxyLabeledInput(
            label = passLabel,
            value = state.password,
            onValueChange = actions.onPasswordChanged,
            placeholder = passLabel,
            icon = Lucide.Lock,
            modifier = Modifier.weight(1f),
            isPassword = true
        )
    }
}

@Composable
private fun TmdbProxyLabeledInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isPassword: Boolean = false
) {
    val leadingIcon: (@Composable () -> Unit)? = icon?.let {
        { AvalonIcon(it, null, tint = AvalonTheme.colors.textSecondary, modifier = Modifier.size(16.dp)) }
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AvalonText(
            text = label,
            style = AvalonTheme.typography.microCaption,
            fontWeight = FontWeight.Medium,
            color = AvalonTheme.colors.textSecondary
        )
        AvalonTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            isPassword = isPassword,
            leadingIcon = leadingIcon,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun TmdbProxyScopeSwitches(
    state: TmdbProxyScopeState,
    actions: TmdbProxyScopeActions
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AdminIntegrationSwitchRow(
            title = stringResource(Res.string.admin_tmdb_proxy_scope_api_title),
            description = stringResource(Res.string.admin_tmdb_proxy_scope_api_desc),
            checked = state.proxyApi,
            onCheckedChange = actions.onProxyApiChanged
        )
        AdminIntegrationSwitchRow(
            title = stringResource(Res.string.admin_tmdb_proxy_scope_images_title),
            description = stringResource(Res.string.admin_tmdb_proxy_scope_images_desc),
            checked = state.proxyImages,
            onCheckedChange = actions.onProxyImagesChanged
        )
    }
}
