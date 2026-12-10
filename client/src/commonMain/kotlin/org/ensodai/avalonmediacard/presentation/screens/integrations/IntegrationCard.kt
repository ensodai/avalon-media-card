package org.ensodai.avalonmediacard.presentation.screens.integrations

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.common_loading
import avalonmediacard.client.generated.resources.common_save
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionOpenUrl
import org.ensodai.avalonmediacard.contract.slot.SettingField
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.ValidationStatus
import org.ensodai.avalonmediacard.contract.slot.withParameter
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.ButtonDefaults
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.core.LocalExecutingAction
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.SlotErrorCard
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.jetbrains.compose.resources.stringResource

private const val BORDER_DEFAULT_ALPHA = 0.3f
private const val BORDER_ACTIVE_ALPHA = 0.8f
private const val CARD_BG_ALPHA = 0.2f
private const val HOVER_DESC_ALPHA = 0.9f
private const val HOVER_SCALE_TARGET = 1.01f

@Composable
fun IntegrationCard(
    state: SlotUiState<SlotData.SettingsGroup>,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    if (state.hasError && state.error != null) {
        SlotErrorCard(
            message = state.error,
            retryAction = state.retryAction,
            onAction = onAction,
            modifier = modifier
        )
        return
    }
    val data = state.data ?: SlotData.SettingsGroup(
        title = stringResource(Res.string.common_loading),
        description = stringResource(Res.string.common_loading),
        connectionStatus = ValidationStatus.None,
        fields = emptyList()
    )
    IntegrationCardInternal(component = data, onAction = onAction, modifier = modifier)
}

@Composable
private fun IntegrationCardInternal(
    component: SlotData.SettingsGroup,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(false) }
    var isHovered by remember { mutableStateOf(false) }
    val textStates = remember { mutableStateMapOf<String, String>() }
    val toggleStates = remember { mutableStateMapOf<String, Boolean>() }
    val backgroundColor = AvalonTheme.colors.surfaceVariant.copy(alpha = CARD_BG_ALPHA)
    val hoverModifier = rememberCardHoverModifier(isExpanded = isExpanded, onHoverChange = { isHovered = it })
    val hasExpandableContent = component.fields.isNotEmpty() || component.saveAction != null

    Column(
        modifier = modifier
            .then(hoverModifier)
            .animateContentSize()
            .background(backgroundColor, RoundedCornerShape(12.dp))
    ) {
        IntegrationCardHeader(
            component = component,
            isHovered = isHovered,
            onToggleExpand = { isExpanded = !isExpanded }
        )
        if (isExpanded && hasExpandableContent) {
            IntegrationCardBody(
                component = component,
                textStates = textStates,
                toggleStates = toggleStates,
                onAction = onAction,
                onCollapse = { isExpanded = false }
            )
        }
    }
}

@Composable
private fun rememberCardHoverModifier(
    isExpanded: Boolean,
    onHoverChange: (Boolean) -> Unit
): Modifier {
    val defaultBorderColor = AvalonTheme.colors.outlineVariant.copy(alpha = BORDER_DEFAULT_ALPHA)
    val activeBorderColor = Color.White.copy(alpha = BORDER_ACTIVE_ALPHA)
    val shape = RoundedCornerShape(12.dp)
    return if (isExpanded) {
        Modifier.border(1.dp, defaultBorderColor, shape)
    } else {
        Modifier.tvAndWebHoverEffect(
            scaleTarget = HOVER_SCALE_TARGET,
            activeBorderWidth = 1.dp,
            activeBorderColor = activeBorderColor,
            defaultBorderWidth = 1.dp,
            defaultBorderColor = defaultBorderColor,
            shape = shape,
            clickEnabled = false,
            focusEnabled = true,
            tiltEnabled = true,
            onStateChange = onHoverChange
        )
    }
}

@Composable
private fun IntegrationCardHeader(
    component: SlotData.SettingsGroup,
    isHovered: Boolean,
    onToggleExpand: () -> Unit
) {
    val titleColor by animateColorAsState(if (isHovered) Color.White else AvalonTheme.colors.onSurface)
    val descColor by animateColorAsState(
        if (isHovered) Color.White.copy(alpha = HOVER_DESC_ALPHA) else AvalonTheme.colors.onSurfaceVariant
    )
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggleExpand).padding(20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            AvalonText(text = component.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = titleColor)
            component.description?.let { desc ->
                Spacer(modifier = Modifier.height(4.dp))
                AvalonText(text = desc, fontSize = 14.sp, color = descColor)
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        IntegrationStatusBadge(status = component.connectionStatus)
    }
}

@Composable
private fun IntegrationCardBody(
    component: SlotData.SettingsGroup,
    textStates: SnapshotStateMap<String, String>,
    toggleStates: SnapshotStateMap<String, Boolean>,
    onAction: (Action) -> Unit,
    onCollapse: () -> Unit
) {
    val textFields = component.fields.filterIsInstance<SettingField.TextField>()
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        component.fields.forEach { field ->
            IntegrationFieldItem(field, textStates, toggleStates, textFields, onAction)
        }
        component.saveAction?.let { action ->
            Spacer(modifier = Modifier.height(8.dp))
            Box(modifier = Modifier.align(Alignment.End)) {
                IntegrationSaveButton(component, action, textStates, toggleStates, onAction, onCollapse)
            }
        }
    }
}

@Composable
private fun IntegrationFieldItem(
    field: SettingField,
    textStates: SnapshotStateMap<String, String>,
    toggleStates: SnapshotStateMap<String, Boolean>,
    allTextFields: List<SettingField.TextField>,
    onAction: (Action) -> Unit
) {
    when (field) {
        is SettingField.Toggle -> IntegrationToggleRow(
            field = field,
            value = toggleStates[field.key] ?: field.value,
            onValueChange = { toggleStates[field.key] = it },
            onAction = onAction
        )
        is SettingField.TextField -> IntegrationTextFieldRow(
            field = field,
            value = textStates[field.key] ?: field.value,
            onValueChange = { textStates[field.key] = it },
            onAction = onAction,
            allFields = allTextFields,
            textStates = textStates
        )
        is SettingField.Info -> IntegrationInfoRow(field = field, onAction = onAction)
    }
}

@Composable
private fun IntegrationSaveButton(
    component: SlotData.SettingsGroup,
    action: Action,
    textStates: Map<String, String>,
    toggleStates: Map<String, Boolean>,
    onAction: (Action) -> Unit,
    onCollapse: () -> Unit
) {
    val executingAction = LocalExecutingAction.current
    val isExecuting = executingAction != null && executingAction::class == action::class
    AvalonButton(
        onClick = {
            onAction(enrichSaveAction(action, component.fields, textStates, toggleStates))
            if (action !is ActionOpenUrl) onCollapse()
        },
        enabled = component.isSaveEnabled && !isExecuting,
        colors = ButtonDefaults.buttonColors(
            containerColor = AvalonTheme.colors.primary,
            contentColor = AvalonTheme.colors.onPrimary
        ),
        shape = RoundedCornerShape(8.dp)
    ) {
        if (isExecuting) {
            AvalonCircularProgressIndicator(
                color = AvalonTheme.colors.onPrimary,
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp
            )
        } else {
            AvalonText(
                text = component.saveActionLabel ?: stringResource(Res.string.common_save),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun enrichSaveAction(
    action: Action,
    fields: List<SettingField>,
    textStates: Map<String, String>,
    toggleStates: Map<String, Boolean>
): Action {
    var enriched = action
    fields.forEach { field ->
        when (field) {
            is SettingField.TextField ->
                enriched = enriched.withParameter(field.key, textStates[field.key] ?: field.value)
            is SettingField.Toggle ->
                enriched = enriched.withParameter(field.key, (toggleStates[field.key] ?: field.value).toString())
            is SettingField.Info -> Unit
        }
    }
    return enriched
}
