package org.ensodai.avalonmediacard.presentation.screens.admin.components.proxy

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.admin_plugin_proxy_btn_disable
import avalonmediacard.client.generated.resources.admin_plugin_proxy_btn_save
import avalonmediacard.client.generated.resources.admin_plugin_proxy_btn_saving
import avalonmediacard.client.generated.resources.admin_plugin_proxy_btn_test
import avalonmediacard.client.generated.resources.admin_plugin_proxy_btn_testing
import avalonmediacard.client.generated.resources.admin_plugin_proxy_close
import avalonmediacard.client.generated.resources.admin_plugin_proxy_disabled_title
import avalonmediacard.client.generated.resources.admin_tmdb_proxy_btn_configure
import avalonmediacard.client.generated.resources.admin_tmdb_proxy_dialog_subtitle
import avalonmediacard.client.generated.resources.admin_tmdb_proxy_dialog_title
import avalonmediacard.client.generated.resources.admin_tmdb_proxy_disabled_desc
import avalonmediacard.client.generated.resources.admin_tmdb_proxy_enable_switch
import avalonmediacard.client.generated.resources.admin_tmdb_proxy_pending_disable_desc
import avalonmediacard.client.generated.resources.admin_tmdb_proxy_row_active
import avalonmediacard.client.generated.resources.admin_tmdb_proxy_row_direct
import avalonmediacard.client.generated.resources.admin_tmdb_proxy_row_title
import avalonmediacard.client.generated.resources.admin_tmdb_proxy_scope_api
import avalonmediacard.client.generated.resources.admin_tmdb_proxy_scope_images
import avalonmediacard.client.generated.resources.admin_tmdb_proxy_test_required_hint
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ShieldOff
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.contract.admin.TmdbProxySettingDto
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonDialog
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonIconButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonSwitch
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.admin.action.TmdbProxyActions
import org.ensodai.avalonmediacard.presentation.screens.admin.viewState.TmdbProxyEditorState
import org.jetbrains.compose.resources.stringResource

private const val DIALOG_MAX_WIDTH_DP = 640
private const val DIALOG_MAX_HEIGHT_DP = 680
private const val HEADER_ICON_BG_ALPHA = 0.12f
private const val TEST_BUTTON_WEIGHT = 0.42f
private const val SAVE_BUTTON_WEIGHT = 0.58f

@Composable
fun TmdbProxyStatusRow(
    savedSetting: TmdbProxySettingDto,
    onConfigureClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes
    val isActive = savedSetting.isEnabled && savedSetting.host.isNotBlank() &&
        (savedSetting.proxyApi || savedSetting.proxyImages)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shapes.media)
            .background(colors.bgElevated)
            .border(1.dp, colors.borderSubtle, shapes.media)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        TmdbProxyStatusInfo(
            statusText = formatTmdbProxySummary(savedSetting),
            isActive = isActive,
            modifier = Modifier.weight(1f).padding(end = 16.dp)
        )
        AvalonButton(
            text = stringResource(Res.string.admin_tmdb_proxy_btn_configure),
            onClick = onConfigureClick,
            variant = AvalonButtonVariant.Secondary,
            size = AvalonButtonSize.Compact
        )
    }
}

@Composable
private fun TmdbProxyStatusInfo(
    statusText: String,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AvalonIcon(
            imageVector = Lucide.Globe,
            contentDescription = null,
            tint = if (isActive) colors.statusLive else colors.textSecondary,
            modifier = Modifier.size(20.dp)
        )
        Column {
            AvalonText(
                text = stringResource(Res.string.admin_tmdb_proxy_row_title),
                style = AvalonTheme.typography.uiLabel,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            AvalonText(
                text = statusText,
                style = AvalonTheme.typography.microCaption,
                color = if (isActive) colors.statusLive else colors.textSecondary
            )
        }
    }
}

@Composable
private fun formatTmdbProxySummary(setting: TmdbProxySettingDto): String {
    val hasScope = setting.proxyApi || setting.proxyImages
    if (!setting.isEnabled || setting.host.isBlank() || !hasScope) {
        return stringResource(Res.string.admin_tmdb_proxy_row_direct)
    }
    val scopes = buildList {
        if (setting.proxyApi) add(stringResource(Res.string.admin_tmdb_proxy_scope_api))
        if (setting.proxyImages) add(stringResource(Res.string.admin_tmdb_proxy_scope_images))
    }.joinToString(" + ")
    return stringResource(
        Res.string.admin_tmdb_proxy_row_active,
        setting.type.name,
        "${setting.host}:${setting.port}",
        scopes
    )
}

@Composable
fun TmdbProxyDialog(
    state: TmdbProxyEditorState,
    actions: TmdbProxyActions
) {
    AvalonDialog(
        isOpen = state.isDialogOpen,
        onDismissRequest = actions.onCloseDialog,
        modifier = Modifier.widthIn(max = DIALOG_MAX_WIDTH_DP.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = DIALOG_MAX_HEIGHT_DP.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TmdbProxyDialogHeader(onClose = actions.onCloseDialog)
            if (state.isLoading) {
                Box(modifier = Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                    AvalonCircularProgressIndicator(
                        color = AvalonTheme.colors.accentPrimary,
                        modifier = Modifier.size(36.dp)
                    )
                }
            } else {
                TmdbProxyDialogBody(state = state, actions = actions)
            }
        }
    }
}

@Composable
private fun TmdbProxyDialogHeader(onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TmdbProxyDialogTitle(modifier = Modifier.weight(1f).padding(end = 12.dp))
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
private fun TmdbProxyDialogTitle(modifier: Modifier = Modifier) {
    val colors = AvalonTheme.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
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
                text = stringResource(Res.string.admin_tmdb_proxy_dialog_title),
                style = AvalonTheme.typography.sectionTitle,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            AvalonText(
                text = stringResource(Res.string.admin_tmdb_proxy_dialog_subtitle),
                style = AvalonTheme.typography.metadata,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
private fun TmdbProxyDialogBody(
    state: TmdbProxyEditorState,
    actions: TmdbProxyActions
) {
    val colors = AvalonTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvalonText(
                text = stringResource(Res.string.admin_tmdb_proxy_enable_switch),
                style = AvalonTheme.typography.uiLabel,
                fontWeight = FontWeight.SemiBold,
                color = if (state.form.isEnabled) colors.accentPrimary else colors.textPrimary
            )
            AvalonSwitch(checked = state.form.isEnabled, onCheckedChange = actions.fields.onEnabledChanged)
        }
        if (!state.form.isEnabled) {
            TmdbProxyDisabledSection(state = state, onDisableAndSave = actions.onSave)
        } else {
            TmdbProxyEnabledSection(state = state, actions = actions)
        }
    }
}

@Composable
private fun TmdbProxyDisabledSection(
    state: TmdbProxyEditorState,
    onDisableAndSave: () -> Unit
) {
    val colors = AvalonTheme.colors
    val descRes = if (state.savedSetting.isEnabled) {
        Res.string.admin_tmdb_proxy_pending_disable_desc
    } else {
        Res.string.admin_tmdb_proxy_disabled_desc
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AvalonIcon(Lucide.ShieldOff, null, tint = colors.textMuted, modifier = Modifier.size(36.dp))
        AvalonText(
            text = stringResource(Res.string.admin_plugin_proxy_disabled_title),
            style = AvalonTheme.typography.cardTitle,
            color = colors.textPrimary
        )
        AvalonText(
            text = stringResource(descRes),
            style = AvalonTheme.typography.metadata,
            color = colors.textSecondary
        )
        state.status.saveResult?.let {
            PluginProxyStatusBanners(testResult = null, testSuccess = null, saveResult = it)
        }
        if (state.savedSetting.isEnabled) {
            Spacer(modifier = Modifier.height(6.dp))
            AvalonButton(
                text = stringResource(Res.string.admin_plugin_proxy_btn_disable),
                onClick = onDisableAndSave,
                variant = AvalonButtonVariant.Primary,
                isLoading = state.status.isSaving
            )
        }
    }
}

@Composable
private fun TmdbProxyEnabledSection(
    state: TmdbProxyEditorState,
    actions: TmdbProxyActions
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TmdbProxyFormFields(state = state.form, actions = actions.fields)
        TmdbProxyScopeSwitches(state = state.scope, actions = actions.scope)
        if (state.status.testSuccess != true) {
            AvalonText(
                text = stringResource(Res.string.admin_tmdb_proxy_test_required_hint),
                style = AvalonTheme.typography.microCaption,
                color = AvalonTheme.colors.textSecondary
            )
        }
        PluginProxyStatusBanners(
            testResult = state.status.testResult,
            testSuccess = state.status.testSuccess,
            saveResult = state.status.saveResult
        )
        TmdbProxyActionButtons(state = state, actions = actions)
    }
}

@Composable
private fun TmdbProxyActionButtons(
    state: TmdbProxyEditorState,
    actions: TmdbProxyActions
) {
    val testLabelRes = if (state.status.isTesting) {
        Res.string.admin_plugin_proxy_btn_testing
    } else {
        Res.string.admin_plugin_proxy_btn_test
    }
    val saveLabelRes = if (state.status.isSaving) {
        Res.string.admin_plugin_proxy_btn_saving
    } else {
        Res.string.admin_plugin_proxy_btn_save
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AvalonButton(
            text = stringResource(testLabelRes),
            onClick = actions.onTest,
            variant = AvalonButtonVariant.Secondary,
            isLoading = state.status.isTesting,
            enabled = state.canTest,
            modifier = Modifier.weight(TEST_BUTTON_WEIGHT)
        )
        AvalonButton(
            text = stringResource(saveLabelRes),
            onClick = actions.onSave,
            variant = AvalonButtonVariant.Primary,
            isLoading = state.status.isSaving,
            enabled = state.canSave,
            modifier = Modifier.weight(SAVE_BUTTON_WEIGHT)
        )
    }
}
