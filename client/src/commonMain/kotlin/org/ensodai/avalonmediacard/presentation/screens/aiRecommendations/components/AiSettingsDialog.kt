package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_admin_share_desc
import avalonmediacard.client.generated.resources.ai_recommendations_admin_share_title
import avalonmediacard.client.generated.resources.ai_recommendations_btn_test
import avalonmediacard.client.generated.resources.ai_recommendations_settings_subtitle
import avalonmediacard.client.generated.resources.ai_recommendations_settings_title
import avalonmediacard.client.generated.resources.ai_recommendations_tab_admin
import avalonmediacard.client.generated.resources.ai_recommendations_tab_personal
import avalonmediacard.client.generated.resources.ai_recommendations_vertex_location_label
import avalonmediacard.client.generated.resources.common_save
import org.ensodai.avalonmediacard.contract.model.AiModelRoutingDto
import org.ensodai.avalonmediacard.contract.model.AiProviderType
import org.ensodai.avalonmediacard.contract.model.AiSettingsStateDto
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonDialog
import org.ensodai.avalonmediacard.designsystem.components.AvalonSegmentedControl
import org.ensodai.avalonmediacard.designsystem.components.AvalonSwitch
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.action.AiRecommendationsActions
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiSettingsEditorUiState
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiSettingsTab
import org.jetbrains.compose.resources.stringResource

@Composable
fun AiSettingsDialog(
    editor: AiSettingsEditorUiState,
    settingsState: AiSettingsStateDto?,
    actions: AiRecommendationsActions
) {
    val isAdmin = settingsState?.isAdmin == true
    val isAdminTab = editor.activeTab == AiSettingsTab.ADMIN && isAdmin
    AvalonDialog(
        isOpen = editor.isOpen,
        onDismissRequest = actions.onCloseSettings,
        title = stringResource(Res.string.ai_recommendations_settings_title),
        subtitle = stringResource(Res.string.ai_recommendations_settings_subtitle)
    ) {
        AiSettingsDialogBody(
            editor = editor,
            settingsState = settingsState,
            isAdmin = isAdmin,
            isAdminTab = isAdminTab,
            actions = actions
        )
    }
}

private data class ActiveScopeConfig(
    val provider: AiProviderType,
    val keyInput: String,
    val vertexLocation: String,
    val hasKey: Boolean,
    val models: AiModelRoutingDto
)

private fun resolveActiveScopeConfig(
    editor: AiSettingsEditorUiState,
    settingsState: AiSettingsStateDto?,
    isAdminTab: Boolean
): ActiveScopeConfig = if (isAdminTab) {
    ActiveScopeConfig(
        provider = editor.adminProvider,
        keyInput = editor.adminApiKeyInput,
        vertexLocation = editor.adminVertexLocation,
        hasKey = settingsState?.hasAdminKey == true && !editor.adminClearKey,
        models = editor.adminModels
    )
} else {
    ActiveScopeConfig(
        provider = editor.personalProvider,
        keyInput = editor.personalApiKeyInput,
        vertexLocation = editor.personalVertexLocation,
        hasKey = settingsState?.hasPersonalKey == true && !editor.personalClearKey,
        models = editor.personalModels
    )
}

@Composable
private fun AiSettingsDialogBody(
    editor: AiSettingsEditorUiState,
    settingsState: AiSettingsStateDto?,
    isAdmin: Boolean,
    isAdminTab: Boolean,
    actions: AiRecommendationsActions
) {
    val active = resolveActiveScopeConfig(editor, settingsState, isAdminTab)

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (isAdmin) AiSettingsRoleTabs(activeTab = editor.activeTab, onSelect = actions.onSelectSettingsTab)
        ProviderSelector(provider = active.provider, onSelect = actions.onChangeProvider)
        ApiKeyBlock(active.provider, active.keyInput, active.hasKey, actions.onChangeApiKey, actions.onClearApiKey)
        if (active.provider == AiProviderType.VERTEX_AI) {
            ModelField(
                label = stringResource(Res.string.ai_recommendations_vertex_location_label),
                value = active.vertexLocation,
                onValueChange = actions.onChangeVertexLocation
            )
        }
        if (isAdminTab) AdminShareToggle(editor.adminShareWithUsers, actions.onChangeShareWithUsers)
        ModelsRoutingBlock(active.models, actions.onChangeModels, actions.onResetDefaultModels)
        editor.testResultMessage?.let { TestStatusBanner(message = it, success = editor.testSuccess == true) }
        Spacer(modifier = Modifier.height(4.dp))
        AiSettingsFooterButtons(editor = editor, actions = actions)
    }
}

@Composable
private fun AiSettingsRoleTabs(
    activeTab: AiSettingsTab,
    onSelect: (AiSettingsTab) -> Unit
) {
    AvalonSegmentedControl(
        items = AiSettingsTab.entries,
        selectedItem = activeTab,
        onItemSelected = onSelect,
        itemLabel = { tab ->
            val labelRes = when (tab) {
                AiSettingsTab.PERSONAL -> Res.string.ai_recommendations_tab_personal
                AiSettingsTab.ADMIN -> Res.string.ai_recommendations_tab_admin
            }
            val color = if (tab == activeTab) AvalonTheme.colors.textPrimary else AvalonTheme.colors.textSecondary
            AvalonText(text = stringResource(labelRes), style = AvalonTheme.typography.uiLabel, color = color)
        }
    )
}

@Composable
private fun AdminShareToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            AvalonText(
                text = stringResource(Res.string.ai_recommendations_admin_share_title),
                style = AvalonTheme.typography.uiLabel,
                color = AvalonTheme.colors.textPrimary
            )
            AvalonText(
                text = stringResource(Res.string.ai_recommendations_admin_share_desc),
                style = AvalonTheme.typography.bodyMedium,
                color = AvalonTheme.colors.textSecondary
            )
        }
        AvalonSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AiSettingsFooterButtons(
    editor: AiSettingsEditorUiState,
    actions: AiRecommendationsActions
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
    ) {
        AvalonButton(
            text = stringResource(Res.string.ai_recommendations_btn_test),
            onClick = actions.onTestConnection,
            variant = AvalonButtonVariant.Secondary,
            isLoading = editor.isTesting,
            enabled = !editor.isSaving && !editor.isTesting
        )
        AvalonButton(
            text = stringResource(Res.string.common_save),
            onClick = actions.onSaveSettings,
            variant = AvalonButtonVariant.Primary,
            isLoading = editor.isSaving,
            enabled = !editor.isSaving
        )
    }
}
