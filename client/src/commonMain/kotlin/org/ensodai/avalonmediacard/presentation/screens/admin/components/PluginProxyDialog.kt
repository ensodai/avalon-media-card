package org.ensodai.avalonmediacard.presentation.screens.admin.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.admin_plugin_proxy_close
import avalonmediacard.client.generated.resources.admin_plugin_proxy_dialog_subtitle
import avalonmediacard.client.generated.resources.admin_plugin_proxy_dialog_title
import avalonmediacard.client.generated.resources.admin_plugin_proxy_no_plugins
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonDialog
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonIconButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.admin.action.AdminActions
import org.ensodai.avalonmediacard.presentation.screens.admin.components.proxy.PluginProxyConfigPanel
import org.ensodai.avalonmediacard.presentation.screens.admin.components.proxy.PluginProxyListItem
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.AdminViewState
import org.jetbrains.compose.resources.stringResource

private const val DIALOG_HEIGHT_FRACTION = 0.92f
private const val LIST_WEIGHT = 0.42f
private const val PANEL_WEIGHT = 0.58f
private const val HEADER_ICON_BG_ALPHA = 0.12f

@Composable
fun PluginProxyDialog(
    state: AdminViewState,
    actions: AdminActions
) {
    AvalonDialog(
        isOpen = state.isPluginProxiesDialogOpen,
        onDismissRequest = actions.onClosePluginProxiesDialog,
        modifier = Modifier.widthIn(max = 920.dp).fillMaxHeight(DIALOG_HEIGHT_FRACTION)
    ) {
        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            PluginProxyDialogHeader(onClose = actions.onClosePluginProxiesDialog)
            PluginProxyDialogBody(
                state = state,
                actions = actions,
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
        }
    }
}

@Composable
private fun PluginProxyDialogHeader(onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PluginProxyHeaderTitle()
        AvalonIconButton(
            onClick = onClose,
            contentDescription = stringResource(Res.string.admin_plugin_proxy_close),
            modifier = Modifier.size(36.dp)
        ) {
            AvalonIcon(Lucide.X, null, tint = AvalonTheme.colors.textSecondary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun PluginProxyHeaderTitle() {
    val colors = AvalonTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(AvalonTheme.shapes.control)
                .background(colors.accentPrimary.copy(alpha = HEADER_ICON_BG_ALPHA)),
            contentAlignment = Alignment.Center
        ) {
            AvalonIcon(Lucide.Globe, null, tint = colors.accentPrimary, modifier = Modifier.size(22.dp))
        }
        Column {
            AvalonText(
                text = stringResource(Res.string.admin_plugin_proxy_dialog_title),
                style = AvalonTheme.typography.sectionTitle,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            AvalonText(
                text = stringResource(Res.string.admin_plugin_proxy_dialog_subtitle),
                style = AvalonTheme.typography.metadata,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
private fun PluginProxyDialogBody(
    state: AdminViewState,
    actions: AdminActions,
    modifier: Modifier = Modifier
) {
    when {
        state.isPluginProxiesLoading -> Box(modifier = modifier, contentAlignment = Alignment.Center) {
            AvalonCircularProgressIndicator(color = AvalonTheme.colors.accentPrimary, modifier = Modifier.size(36.dp))
        }
        state.pluginProxySettings.isEmpty() -> Box(modifier = modifier, contentAlignment = Alignment.Center) {
            AvalonText(
                text = stringResource(Res.string.admin_plugin_proxy_no_plugins),
                style = AvalonTheme.typography.cardTitle,
                color = AvalonTheme.colors.textSecondary
            )
        }
        else -> PluginProxySplitView(state = state, actions = actions, modifier = modifier)
    }
}

@Composable
private fun PluginProxySplitView(
    state: AdminViewState,
    actions: AdminActions,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        LazyColumn(
            modifier = Modifier.weight(LIST_WEIGHT).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(items = state.pluginProxySettings, key = { it.pluginId.value }) { plugin ->
                PluginProxyListItem(
                    plugin = plugin,
                    isSelected = plugin.pluginId.value == state.editingPluginId,
                    onClick = { actions.onSelectPluginForEdit(plugin.pluginId.value) }
                )
            }
        }
        val selectedPlugin = state.pluginProxySettings.find { it.pluginId.value == state.editingPluginId }
        if (selectedPlugin != null) {
            PluginProxyConfigPanel(
                selectedPlugin = selectedPlugin,
                state = state,
                actions = actions,
                modifier = Modifier.weight(PANEL_WEIGHT)
            )
        }
    }
}
