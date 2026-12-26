package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.presentation.utils.plainTextClipEntry
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_advanced_models_summary_fmt
import avalonmediacard.client.generated.resources.ai_recommendations_advanced_models_toggle
import avalonmediacard.client.generated.resources.ai_recommendations_api_key_label
import avalonmediacard.client.generated.resources.ai_recommendations_api_key_placeholder
import avalonmediacard.client.generated.resources.ai_recommendations_api_key_saved_hint
import avalonmediacard.client.generated.resources.ai_recommendations_btn_delete_json
import avalonmediacard.client.generated.resources.ai_recommendations_btn_delete_key
import avalonmediacard.client.generated.resources.ai_recommendations_btn_reset_defaults
import avalonmediacard.client.generated.resources.ai_recommendations_copy_error
import avalonmediacard.client.generated.resources.ai_recommendations_model_balanced_label
import avalonmediacard.client.generated.resources.ai_recommendations_model_critic_label
import avalonmediacard.client.generated.resources.ai_recommendations_model_deep_label
import avalonmediacard.client.generated.resources.ai_recommendations_model_fast_label
import avalonmediacard.client.generated.resources.ai_recommendations_models_by_role_title
import avalonmediacard.client.generated.resources.ai_recommendations_provider_label
import avalonmediacard.client.generated.resources.ai_recommendations_service_account_json_label
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.ChevronUp
import com.composables.icons.lucide.Copy
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.contract.model.AiModelRoutingDto
import org.ensodai.avalonmediacard.contract.model.AiProviderType
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonIconButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonSegmentedControl
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.AvalonTextField
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.toLabelRes
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ProviderSelector(
    provider: AiProviderType,
    onSelect: (AiProviderType) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AvalonText(
            text = stringResource(Res.string.ai_recommendations_provider_label),
            style = AvalonTheme.typography.uiLabel,
            color = AvalonTheme.colors.textSecondary
        )
        AvalonSegmentedControl(
            items = AiProviderType.entries,
            selectedItem = provider,
            onItemSelected = onSelect,
            itemLabel = { item ->
                val color = if (item == provider) AvalonTheme.colors.textPrimary else AvalonTheme.colors.textSecondary
                AvalonText(
                    text = stringResource(item.toLabelRes()),
                    style = AvalonTheme.typography.uiLabel,
                    color = color
                )
            }
        )
    }
}

@Composable
internal fun ApiKeyBlock(
    provider: AiProviderType,
    keyInput: String,
    hasExistingKey: Boolean,
    onChange: (String) -> Unit,
    onClear: () -> Unit
) {
    if (provider == AiProviderType.VERTEX_AI) {
        VertexServiceAccountBlock(
            keyInput = keyInput,
            hasExistingKey = hasExistingKey,
            onChange = onChange,
            onClear = onClear
        )
        return
    }
    val placeholderRes = if (hasExistingKey) {
        Res.string.ai_recommendations_api_key_saved_hint
    } else {
        Res.string.ai_recommendations_api_key_placeholder
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ApiKeyHeaderRow(isVertex = false, hasExistingKey = hasExistingKey, onClear = onClear)
        AvalonTextField(
            value = keyInput,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = stringResource(placeholderRes),
            singleLine = true,
            isPassword = true
        )
    }
}

@Composable
private fun ApiKeyHeaderRow(
    isVertex: Boolean,
    hasExistingKey: Boolean,
    onClear: () -> Unit
) {
    val titleRes = if (isVertex) {
        Res.string.ai_recommendations_service_account_json_label
    } else {
        Res.string.ai_recommendations_api_key_label
    }
    val clearRes = if (isVertex) {
        Res.string.ai_recommendations_btn_delete_json
    } else {
        Res.string.ai_recommendations_btn_delete_key
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = stringResource(titleRes),
            style = AvalonTheme.typography.uiLabel,
            color = AvalonTheme.colors.textSecondary
        )
        if (hasExistingKey) {
            AvalonButton(
                text = stringResource(clearRes),
                onClick = onClear,
                variant = AvalonButtonVariant.Ghost,
                size = AvalonButtonSize.Compact
            )
        }
    }
}

@Composable
internal fun ModelsRoutingBlock(
    models: AiModelRoutingDto,
    onChange: (AiModelRoutingDto) -> Unit,
    onReset: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
        AdvancedModelsToggleHeader(models = models, expanded = expanded, onToggle = { expanded = !expanded })
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            ModelsRoutingExpandedFields(
                models = models,
                onChange = onChange,
                onReset = onReset,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun AdvancedModelsToggleHeader(
    models: AiModelRoutingDto,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val colors = AvalonTheme.colors
    AvalonSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = AvalonTheme.shapes.control,
        color = colors.bgElevated,
        border = BorderStroke(1.dp, colors.borderSubtle),
        onClick = onToggle,
        role = AvalonInteractiveRole.Control
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                AvalonText(
                    text = stringResource(Res.string.ai_recommendations_advanced_models_toggle),
                    style = AvalonTheme.typography.uiLabel,
                    color = colors.textPrimary
                )
                val summary = stringResource(
                    Res.string.ai_recommendations_advanced_models_summary_fmt,
                    models.fastModel, models.balancedModel
                )
                AvalonText(text = summary, style = AvalonTheme.typography.metadata, color = colors.textSecondary)
            }
            AvalonIcon(
                imageVector = if (expanded) Lucide.ChevronUp else Lucide.ChevronDown,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun ModelsRoutingExpandedFields(
    models: AiModelRoutingDto,
    onChange: (AiModelRoutingDto) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvalonText(
                text = stringResource(Res.string.ai_recommendations_models_by_role_title),
                style = AvalonTheme.typography.uiLabel,
                color = AvalonTheme.colors.textSecondary
            )
            AvalonButton(
                text = stringResource(Res.string.ai_recommendations_btn_reset_defaults),
                onClick = onReset,
                variant = AvalonButtonVariant.Ghost,
                size = AvalonButtonSize.Compact
            )
        }
        ModelField(stringResource(Res.string.ai_recommendations_model_fast_label), models.fastModel) {
            onChange(models.copy(fastModel = it))
        }
        ModelField(stringResource(Res.string.ai_recommendations_model_balanced_label), models.balancedModel) {
            onChange(models.copy(balancedModel = it))
        }
        ModelField(stringResource(Res.string.ai_recommendations_model_deep_label), models.deepModel) {
            onChange(models.copy(deepModel = it))
        }
        ModelField(stringResource(Res.string.ai_recommendations_model_critic_label), models.criticModel) {
            onChange(models.copy(criticModel = it))
        }
    }
}

@Composable
internal fun ModelField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AvalonText(text = label, style = AvalonTheme.typography.metadata, color = AvalonTheme.colors.textSecondary)
        AvalonTextField(value = value, onValueChange = onValueChange, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
internal fun TestStatusBanner(message: String, success: Boolean) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AvalonTheme.shapes.control)
            .background(colors.bgElevated)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val dotColor = if (success) colors.statusLive else colors.statusDanger
        Box(modifier = Modifier.size(6.dp).clip(AvalonTheme.shapes.circle).background(dotColor))
        SelectionContainer(modifier = Modifier.weight(1f)) {
            AvalonText(text = message, style = AvalonTheme.typography.bodyMedium, color = colors.textPrimary)
        }
        if (!success) {
            CopyErrorButton(message = message)
        }
    }
}

@Composable
private fun CopyErrorButton(message: String) {
    val colors = AvalonTheme.colors
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember(message) { mutableStateOf(false) }
    AvalonIconButton(
        onClick = {
            scope.launch {
                clipboard.setClipEntry(plainTextClipEntry(message))
                copied = true
            }
        },
        contentDescription = stringResource(Res.string.ai_recommendations_copy_error),
        variant = AvalonButtonVariant.Ghost,
        size = AvalonButtonSize.Compact
    ) {
        val icon = if (copied) Lucide.Check else Lucide.Copy
        val tint = if (copied) colors.statusLive else colors.textSecondary
        AvalonIcon(imageVector = icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = tint)
    }
}
