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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.admin_plugin_proxy_host_example
import avalonmediacard.client.generated.resources.admin_plugin_proxy_host_placeholder
import avalonmediacard.client.generated.resources.admin_plugin_proxy_password_placeholder
import avalonmediacard.client.generated.resources.admin_plugin_proxy_port_placeholder
import avalonmediacard.client.generated.resources.admin_plugin_proxy_type_label
import avalonmediacard.client.generated.resources.admin_plugin_proxy_username_placeholder
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Server
import com.composables.icons.lucide.User
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.AvalonTextField
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.admin.action.AdminActions
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.AdminViewState
import org.jetbrains.compose.resources.stringResource

@Composable
fun PluginProxyFormFields(
    state: AdminViewState,
    actions: AdminActions,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ProxyProtocolAndPortRow(state = state, actions = actions)
        ProxyLabeledInputColumn(
            label = stringResource(Res.string.admin_plugin_proxy_host_placeholder),
            value = state.editProxyHost,
            onValueChange = actions.onEditProxyHostChanged,
            placeholder = stringResource(Res.string.admin_plugin_proxy_host_example),
            icon = Lucide.Server,
            modifier = Modifier.fillMaxWidth()
        )
        ProxyCredentialsRow(state = state, actions = actions)
    }
}

@Composable
private fun ProxyProtocolAndPortRow(state: AdminViewState, actions: AdminActions) {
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
            ProxyProtocolSelector(selectedType = state.editProxyType, onTypeSelected = actions.onEditProxyTypeChanged)
        }
        ProxyLabeledInputColumn(
            label = stringResource(Res.string.admin_plugin_proxy_port_placeholder),
            value = state.editProxyPort,
            onValueChange = actions.onEditProxyPortChanged,
            placeholder = "8080",
            modifier = Modifier.width(130.dp)
        )
    }
}

@Composable
private fun ProxyCredentialsRow(state: AdminViewState, actions: AdminActions) {
    val userLabel = stringResource(Res.string.admin_plugin_proxy_username_placeholder)
    val passLabel = stringResource(Res.string.admin_plugin_proxy_password_placeholder)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ProxyLabeledInputColumn(
            label = userLabel,
            value = state.editProxyUsername,
            onValueChange = actions.onEditProxyUsernameChanged,
            placeholder = userLabel,
            icon = Lucide.User,
            modifier = Modifier.weight(1f)
        )
        ProxyLabeledInputColumn(
            label = passLabel,
            value = state.editProxyPassword,
            onValueChange = actions.onEditProxyPasswordChanged,
            placeholder = passLabel,
            icon = Lucide.Lock,
            modifier = Modifier.weight(1f),
            isPassword = true
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun ProxyLabeledInputColumn(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isPassword: Boolean = false
) {
    val transformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None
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
            visualTransformation = transformation,
            leadingIcon = leadingIcon,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
