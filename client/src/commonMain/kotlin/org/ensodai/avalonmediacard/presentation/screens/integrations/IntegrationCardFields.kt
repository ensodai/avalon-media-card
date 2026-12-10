package org.ensodai.avalonmediacard.presentation.screens.integrations

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.integrations_check
import avalonmediacard.client.generated.resources.integrations_checking
import avalonmediacard.client.generated.resources.integrations_connected
import avalonmediacard.client.generated.resources.integrations_details
import avalonmediacard.client.generated.resources.integrations_error
import avalonmediacard.client.generated.resources.integrations_not_connected
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.EyeOff
import com.composables.icons.lucide.Lucide
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.SettingField
import org.ensodai.avalonmediacard.contract.slot.ValidationStatus
import org.ensodai.avalonmediacard.contract.slot.withParameter
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSwitch
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.AvalonTextField
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.core.LocalExecutingAction
import org.jetbrains.compose.resources.stringResource

private const val BADGE_BG_ALPHA = 0.15f
private const val BADGE_BORDER_ALPHA = 0.35f
private const val DISABLED_ALPHA = 0.5f
private const val FULL_ALPHA = 1f

private data class StatusBadgeStyle(
    val text: String,
    val containerColor: Color,
    val contentColor: Color,
    val borderColor: Color
)

@Composable
internal fun IntegrationStatusBadge(status: ValidationStatus) {
    val style = resolveStatusBadgeStyle(status)
    val shape = AvalonTheme.shapes.micro
    Box(
        modifier = Modifier
            .clip(shape)
            .background(style.containerColor)
            .border(AvalonTheme.elevation.borderWidth, style.borderColor, shape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        AvalonText(
            text = style.text,
            style = AvalonTheme.typography.microCaption.copy(fontWeight = FontWeight.SemiBold),
            color = style.contentColor
        )
    }
}

@Composable
private fun resolveStatusBadgeStyle(status: ValidationStatus): StatusBadgeStyle {
    val colors = AvalonTheme.colors
    return when (status) {
        ValidationStatus.Success -> StatusBadgeStyle(
            text = stringResource(Res.string.integrations_connected),
            containerColor = colors.statusLive.copy(alpha = BADGE_BG_ALPHA),
            contentColor = colors.statusLive,
            borderColor = colors.statusLive.copy(alpha = BADGE_BORDER_ALPHA)
        )
        ValidationStatus.Error -> StatusBadgeStyle(
            text = stringResource(Res.string.integrations_error),
            containerColor = colors.statusDanger.copy(alpha = BADGE_BG_ALPHA),
            contentColor = colors.statusDanger,
            borderColor = colors.statusDanger.copy(alpha = BADGE_BORDER_ALPHA)
        )
        ValidationStatus.Pending -> StatusBadgeStyle(
            text = stringResource(Res.string.integrations_checking),
            containerColor = colors.statusWarn.copy(alpha = BADGE_BG_ALPHA),
            contentColor = colors.statusWarn,
            borderColor = colors.statusWarn.copy(alpha = BADGE_BORDER_ALPHA)
        )
        ValidationStatus.None -> StatusBadgeStyle(
            text = stringResource(Res.string.integrations_not_connected),
            containerColor = colors.bgElevated,
            contentColor = colors.textMuted,
            borderColor = colors.borderSubtle
        )
    }
}

@Composable
internal fun IntegrationToggleRow(
    field: SettingField.Toggle,
    value: Boolean,
    onValueChange: (Boolean) -> Unit,
    onAction: (Action) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = field.label,
            style = AvalonTheme.typography.uiLabel,
            color = AvalonTheme.colors.textPrimary,
            modifier = Modifier.weight(1f).padding(end = 16.dp)
        )
        AvalonSwitch(
            checked = value,
            onCheckedChange = { newValue ->
                onValueChange(newValue)
                field.onChangeAction?.let { action ->
                    onAction(action.withParameter(field.key, newValue.toString()))
                }
            }
        )
    }
}

@Composable
internal fun IntegrationTextFieldRow(
    field: SettingField.TextField,
    value: String,
    onValueChange: (String) -> Unit,
    onAction: (Action) -> Unit,
    allFields: List<SettingField.TextField> = emptyList(),
    textStates: Map<String, String> = emptyMap()
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        AvalonText(
            text = field.label,
            style = AvalonTheme.typography.uiLabel.copy(fontWeight = FontWeight.Medium),
            color = AvalonTheme.colors.textPrimary,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IntegrationFieldInput(field, value, onValueChange, Modifier.weight(1f))
            field.validateAction?.let { action ->
                Spacer(modifier = Modifier.width(12.dp))
                IntegrationValidateButton(
                    action = action,
                    enabled = field.isEnabled && value.isNotEmpty(),
                    allFields = allFields,
                    textStates = textStates,
                    onAction = onAction
                )
            }
        }
        IntegrationValidationMessage(status = field.validationStatus, message = field.validationMessage)
    }
}

@Composable
private fun IntegrationFieldInput(
    field: SettingField.TextField,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var isPasswordVisible by remember { mutableStateOf(false) }
    val isMasked = field.isSensitive && !isPasswordVisible
    val transformation = if (isMasked) PasswordVisualTransformation() else VisualTransformation.None
    val trailingIcon: (@Composable () -> Unit)? = if (field.isSensitive) {
        { SecretVisibilityToggle(isVisible = isPasswordVisible, onToggle = { isPasswordVisible = !isPasswordVisible }) }
    } else {
        null
    }
    AvalonTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.alpha(if (field.isEnabled) FULL_ALPHA else DISABLED_ALPHA),
        placeholder = field.placeholder.orEmpty(),
        trailingIcon = trailingIcon,
        enabled = field.isEnabled,
        isError = field.validationStatus == ValidationStatus.Error,
        visualTransformation = transformation
    )
}

@Composable
private fun SecretVisibilityToggle(
    isVisible: Boolean,
    onToggle: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(AvalonTheme.shapes.circle)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggle
            )
            .pointerHoverIcon(PointerIcon.Hand),
        contentAlignment = Alignment.Center
    ) {
        AvalonIcon(
            imageVector = if (isVisible) Lucide.EyeOff else Lucide.Eye,
            contentDescription = null,
            tint = AvalonTheme.colors.textSecondary,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun IntegrationValidateButton(
    action: Action,
    enabled: Boolean,
    allFields: List<SettingField.TextField>,
    textStates: Map<String, String>,
    onAction: (Action) -> Unit
) {
    val executingAction = LocalExecutingAction.current
    val isExecuting = executingAction != null && executingAction::class == action::class
    AvalonButton(
        text = stringResource(Res.string.integrations_check),
        onClick = {
            var enrichedAction = action
            allFields.forEach { field ->
                enrichedAction = enrichedAction.withParameter(field.key, textStates[field.key] ?: field.value)
            }
            onAction(enrichedAction)
        },
        variant = AvalonButtonVariant.Secondary,
        size = AvalonButtonSize.Standard,
        enabled = enabled && !isExecuting,
        isLoading = isExecuting
    )
}

@Composable
private fun IntegrationValidationMessage(status: ValidationStatus, message: String?) {
    if (status == ValidationStatus.None || message.isNullOrEmpty()) return
    val colors = AvalonTheme.colors
    val color = when (status) {
        ValidationStatus.Success -> colors.statusLive
        ValidationStatus.Error -> colors.statusDanger
        ValidationStatus.Pending -> colors.statusWarn
        ValidationStatus.None -> colors.textMuted
    }
    AvalonText(
        text = message,
        style = AvalonTheme.typography.microCaption,
        color = color,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
internal fun IntegrationInfoRow(
    field: SettingField.Info,
    onAction: (Action) -> Unit
) {
    val colors = AvalonTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        AvalonText(
            text = field.label,
            style = AvalonTheme.typography.metadata.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        AvalonText(
            text = field.description,
            style = AvalonTheme.typography.metadata,
            color = colors.textSecondary
        )
        field.action?.let { action ->
            Spacer(modifier = Modifier.height(6.dp))
            AvalonText(
                text = field.actionLabel ?: stringResource(Res.string.integrations_details),
                style = AvalonTheme.typography.metadata.copy(fontWeight = FontWeight.Bold),
                color = colors.accentPrimary,
                modifier = Modifier.clickable { onAction(action) }
            )
        }
    }
}
