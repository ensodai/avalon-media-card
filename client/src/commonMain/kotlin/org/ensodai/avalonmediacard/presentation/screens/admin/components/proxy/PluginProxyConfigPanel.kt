package org.ensodai.avalonmediacard.presentation.screens.admin.components.proxy

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.admin_plugin_proxy_btn_save
import avalonmediacard.client.generated.resources.admin_plugin_proxy_btn_saving
import avalonmediacard.client.generated.resources.admin_plugin_proxy_btn_test
import avalonmediacard.client.generated.resources.admin_plugin_proxy_btn_testing
import avalonmediacard.client.generated.resources.admin_plugin_proxy_enable_switch
import org.ensodai.avalonmediacard.contract.admin.PluginProxySettingDto
import org.ensodai.avalonmediacard.designsystem.components.AvalonSwitch
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.admin.action.AdminActions
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.AdminViewState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AvalonButton
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource

private const val PANEL_BG_ALPHA = 0.2f
private const val PANEL_BORDER_ALPHA = 0.25f
private const val SWITCH_HOVER_SCALE = 1.04f
private const val TEST_BUTTON_WEIGHT = 0.42f
private const val SAVE_BUTTON_WEIGHT = 0.58f

@Composable
fun PluginProxyConfigPanel(
    selectedPlugin: PluginProxySettingDto,
    state: AdminViewState,
    actions: AdminActions,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(shape)
            .background(AvalonTheme.colors.surfaceVariant.copy(alpha = PANEL_BG_ALPHA))
            .border(1.dp, AvalonTheme.colors.outlineVariant.copy(alpha = PANEL_BORDER_ALPHA), shape)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        PluginProxyPanelHeader(selectedPlugin, state.editProxyEnabled, actions.onEditProxyEnabledChanged)
        AvalonText(
            text = stringResource(Res.string.admin_plugin_proxy_enable_switch),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = if (state.editProxyEnabled) AvalonTheme.colors.primary else AvalonTheme.colors.onSurfaceVariant
        )
        if (!state.editProxyEnabled) {
            PluginProxyDisabledView(
                selectedPlugin = selectedPlugin,
                isSaving = state.isPluginProxySaving,
                onDisableAndSave = actions.onSavePluginProxy,
                modifier = Modifier.weight(1f)
            )
        } else {
            PluginProxyEnabledBody(state = state, actions = actions, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun PluginProxyEnabledBody(
    state: AdminViewState,
    actions: AdminActions,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        PluginProxyFormFields(state = state, actions = actions)
        PluginProxyStatusBanners(
            testResult = state.pluginProxyTestResult,
            testSuccess = state.pluginProxyTestSuccess,
            saveResult = state.pluginProxySaveResult
        )
        Spacer(modifier = Modifier.weight(1f, fill = false))
        PluginProxyActionButtons(state = state, actions = actions)
    }
}

@Composable
private fun PluginProxyPanelHeader(
    selectedPlugin: PluginProxySettingDto,
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            AvalonText(
                text = selectedPlugin.pluginName,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = AvalonTheme.colors.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            AvalonText(
                text = "ID: ${selectedPlugin.pluginId.value} • v${selectedPlugin.pluginVersion}",
                fontSize = 12.sp,
                color = AvalonTheme.colors.onSurfaceVariant
            )
        }
        Box(
            modifier = Modifier.tvAndWebHoverEffect(
                shape = RoundedCornerShape(16.dp),
                scaleTarget = SWITCH_HOVER_SCALE,
                clickEnabled = true,
                onClick = { onEnabledChange(!enabled) },
                activeBorderWidth = 0.dp,
                activeBorderColor = Color.Transparent
            )
        ) {
            AvalonSwitch(checked = enabled, onCheckedChange = null)
        }
    }
}

@Composable
private fun PluginProxyActionButtons(state: AdminViewState, actions: AdminActions) {
    val testLabelRes = if (state.isPluginProxyTesting) {
        Res.string.admin_plugin_proxy_btn_testing
    } else {
        Res.string.admin_plugin_proxy_btn_test
    }
    val saveLabelRes = if (state.isPluginProxySaving) {
        Res.string.admin_plugin_proxy_btn_saving
    } else {
        Res.string.admin_plugin_proxy_btn_save
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AvalonButton(
            text = stringResource(testLabelRes),
            onClick = actions.onTestPluginProxy,
            isLoading = state.isPluginProxyTesting,
            enabled = state.editProxyHost.isNotBlank(),
            containerColor = AvalonTheme.colors.surfaceVariant,
            contentColor = AvalonTheme.colors.onSurfaceVariant,
            height = 44.dp,
            fontSize = 14.sp,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(TEST_BUTTON_WEIGHT)
        )
        AvalonButton(
            text = stringResource(saveLabelRes),
            onClick = actions.onSavePluginProxy,
            isLoading = state.isPluginProxySaving,
            height = 44.dp,
            fontSize = 14.sp,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(SAVE_BUTTON_WEIGHT)
        )
    }
}
