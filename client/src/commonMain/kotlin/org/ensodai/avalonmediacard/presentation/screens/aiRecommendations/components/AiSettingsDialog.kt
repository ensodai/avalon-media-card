package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_admin_moved_hint
import avalonmediacard.client.generated.resources.ai_recommendations_btn_test
import avalonmediacard.client.generated.resources.ai_recommendations_settings_subtitle
import avalonmediacard.client.generated.resources.ai_recommendations_settings_title
import avalonmediacard.client.generated.resources.ai_recommendations_using_server_key_banner
import avalonmediacard.client.generated.resources.ai_recommendations_vertex_location_label
import avalonmediacard.client.generated.resources.common_save
import org.ensodai.avalonmediacard.contract.model.AiProviderType
import org.ensodai.avalonmediacard.contract.model.AiSettingsStateDto
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonDialog
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.action.AiRecommendationsActions
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiSettingsEditorUiState
import org.jetbrains.compose.resources.stringResource

@Composable
fun AiSettingsDialog(
    editor: AiSettingsEditorUiState,
    settingsState: AiSettingsStateDto?,
    actions: AiRecommendationsActions
) {
    AvalonDialog(
        isOpen = editor.isOpen,
        onDismissRequest = actions.onCloseSettings,
        title = stringResource(Res.string.ai_recommendations_settings_title),
        subtitle = stringResource(Res.string.ai_recommendations_settings_subtitle)
    ) {
        AiSettingsDialogBody(
            editor = editor,
            settingsState = settingsState,
            actions = actions
        )
    }
}

@Composable
private fun AiSettingsDialogBody(
    editor: AiSettingsEditorUiState,
    settingsState: AiSettingsStateDto?,
    actions: AiRecommendationsActions
) {
    val hasPersonalKey = settingsState?.hasPersonalKey == true && !editor.personalClearKey
    val isUsingSharedServerKey = settingsState?.hasAdminKey == true &&
        settingsState.adminShareWithUsers &&
        !hasPersonalKey

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (isUsingSharedServerKey) {
            SettingsHintBanner(stringResource(Res.string.ai_recommendations_using_server_key_banner))
        }
        if (settingsState?.isAdmin == true) {
            AvalonText(
                text = stringResource(Res.string.ai_recommendations_admin_moved_hint),
                style = AvalonTheme.typography.metadata,
                color = AvalonTheme.colors.textMuted
            )
        }
        ProviderSelector(provider = editor.personalProvider, onSelect = actions.onChangeProvider)
        ApiKeyBlock(
            provider = editor.personalProvider,
            keyInput = editor.personalApiKeyInput,
            hasExistingKey = hasPersonalKey,
            onChange = actions.onChangeApiKey,
            onClear = actions.onClearApiKey
        )
        if (editor.personalProvider == AiProviderType.VERTEX_AI) {
            ModelField(
                label = stringResource(Res.string.ai_recommendations_vertex_location_label),
                value = editor.personalVertexLocation,
                onValueChange = actions.onChangeVertexLocation
            )
        }
        ModelsRoutingBlock(editor.personalModels, actions.onChangeModels, actions.onResetDefaultModels)
        editor.testResultMessage?.let { TestStatusBanner(message = it, success = editor.testSuccess == true) }
        Spacer(modifier = Modifier.height(4.dp))
        AiSettingsFooterButtons(editor = editor, actions = actions)
    }
}

@Composable
private fun SettingsHintBanner(text: String) {
    val colors = AvalonTheme.colors
    AvalonSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = AvalonTheme.shapes.control,
        color = colors.bgElevated,
        border = BorderStroke(1.dp, colors.borderSubtle)
    ) {
        AvalonText(
            text = text,
            style = AvalonTheme.typography.bodyMedium,
            color = colors.textSecondary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )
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
