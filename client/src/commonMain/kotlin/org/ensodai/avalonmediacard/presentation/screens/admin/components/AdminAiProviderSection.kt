package org.ensodai.avalonmediacard.presentation.screens.admin.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_admin_section_desc
import avalonmediacard.client.generated.resources.ai_recommendations_admin_section_title
import avalonmediacard.client.generated.resources.ai_recommendations_admin_share_desc
import avalonmediacard.client.generated.resources.ai_recommendations_admin_share_title
import avalonmediacard.client.generated.resources.ai_recommendations_vertex_location_label
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Sparkles
import org.ensodai.avalonmediacard.contract.model.AiProviderType
import org.ensodai.avalonmediacard.presentation.screens.admin.AdminAiFormState
import org.ensodai.avalonmediacard.presentation.screens.admin.AdminAiSettingsViewModel
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.action.defaultModelsFor
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components.ApiKeyBlock
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components.ModelField
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components.ModelsRoutingBlock
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components.ProviderSelector
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun AdminAiProviderSection() {
    val viewModel = koinViewModel<AdminAiSettingsViewModel>()
    val form by viewModel.state.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.load()
    }

    AdminAiProviderCardBody(
        form = form,
        onUpdate = { transform -> viewModel.update(transform) },
        onTest = viewModel::testConnection,
        onSave = viewModel::saveSettings
    )
}

@Composable
private fun AdminAiProviderCardBody(
    form: AdminAiFormState,
    onUpdate: ((AdminAiFormState) -> AdminAiFormState) -> Unit,
    onTest: () -> Unit,
    onSave: () -> Unit
) {
    AdminIntegrationProviderCard(
        icon = Lucide.Sparkles,
        title = stringResource(Res.string.ai_recommendations_admin_section_title),
        description = stringResource(Res.string.ai_recommendations_admin_section_desc),
        isConfigured = form.hasExistingKey || form.keyInput.isNotBlank(),
        testResult = form.testResult,
        testSuccess = form.testSuccess,
        isTesting = form.isTesting,
        isSaving = form.isSaving,
        onTest = onTest,
        onSave = onSave
    ) {
        AdminAiProviderFields(form = form, onUpdate = onUpdate)
    }
}

@Composable
private fun AdminAiProviderFields(
    form: AdminAiFormState,
    onUpdate: ((AdminAiFormState) -> AdminAiFormState) -> Unit
) {
    ProviderSelector(
        provider = form.provider,
        onSelect = { provider ->
            onUpdate { it.copy(provider = provider, models = defaultModelsFor(provider), testResult = null) }
        }
    )
    ApiKeyBlock(
        provider = form.provider,
        keyInput = form.keyInput,
        hasExistingKey = form.hasExistingKey && !form.clearKey,
        onChange = { value -> onUpdate { it.copy(keyInput = value, clearKey = false) } },
        onClear = { onUpdate { it.copy(keyInput = "", clearKey = true) } }
    )
    if (form.provider == AiProviderType.VERTEX_AI) {
        ModelField(
            label = stringResource(Res.string.ai_recommendations_vertex_location_label),
            value = form.vertexLocation,
            onValueChange = { value -> onUpdate { it.copy(vertexLocation = value) } }
        )
    }
    AdminIntegrationSwitchRow(
        title = stringResource(Res.string.ai_recommendations_admin_share_title),
        description = stringResource(Res.string.ai_recommendations_admin_share_desc),
        checked = form.shareWithUsers,
        onCheckedChange = { checked -> onUpdate { it.copy(shareWithUsers = checked) } }
    )
    ModelsRoutingBlock(
        models = form.models,
        onChange = { models -> onUpdate { it.copy(models = models) } },
        onReset = { onUpdate { it.copy(models = defaultModelsFor(it.provider)) } }
    )
}
