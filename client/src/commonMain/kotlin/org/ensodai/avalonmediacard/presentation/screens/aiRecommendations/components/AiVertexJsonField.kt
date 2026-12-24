package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_btn_delete_json
import avalonmediacard.client.generated.resources.ai_recommendations_service_account_json_label
import avalonmediacard.client.generated.resources.ai_recommendations_vertex_email_fmt
import avalonmediacard.client.generated.resources.ai_recommendations_vertex_hide_paste
import avalonmediacard.client.generated.resources.ai_recommendations_vertex_invalid_json
import avalonmediacard.client.generated.resources.ai_recommendations_vertex_key_placeholder
import avalonmediacard.client.generated.resources.ai_recommendations_vertex_paste_json
import avalonmediacard.client.generated.resources.ai_recommendations_vertex_project_fmt
import avalonmediacard.client.generated.resources.ai_recommendations_vertex_replace_json
import avalonmediacard.client.generated.resources.ai_recommendations_vertex_saved_badge
import avalonmediacard.client.generated.resources.ai_recommendations_vertex_upload_json
import avalonmediacard.client.generated.resources.ai_recommendations_vertex_valid_badge
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Upload
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.PickerResultLauncher
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.readBytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.AvalonTextField
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

private const val PASTE_FIELD_MAX_HEIGHT_DP = 140
private const val STATUS_DOT_DP = 6
private const val JSON_EXTENSION = "json"

@Composable
internal fun VertexServiceAccountBlock(
    keyInput: String,
    hasExistingKey: Boolean,
    onChange: (String) -> Unit,
    onClear: () -> Unit
) {
    val status = remember(keyInput) { parseVertexServiceAccountJson(keyInput) }
    var showPasteField by remember { mutableStateOf(false) }
    val picker = rememberVertexJsonPicker { loaded ->
        onChange(loaded)
        showPasteField = false
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        VertexHeaderRow(hasExistingKey = hasExistingKey, onClear = onClear)
        VertexStatusContent(
            status = status,
            hasExistingKey = hasExistingKey,
            showPasteField = showPasteField,
            onUpload = { picker.launch() },
            onTogglePaste = { showPasteField = it },
            onChange = onChange
        )
        if (showPasteField || status is VertexJsonStatus.Invalid) {
            AvalonTextField(
                value = keyInput,
                onValueChange = onChange,
                modifier = Modifier.fillMaxWidth().heightIn(max = PASTE_FIELD_MAX_HEIGHT_DP.dp),
                placeholder = stringResource(Res.string.ai_recommendations_vertex_key_placeholder),
                singleLine = false
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun VertexStatusContent(
    status: VertexJsonStatus,
    hasExistingKey: Boolean,
    showPasteField: Boolean,
    onUpload: () -> Unit,
    onTogglePaste: (Boolean) -> Unit,
    onChange: (String) -> Unit
) {
    when (status) {
        is VertexJsonStatus.Valid -> VertexValidCard(
            status = status,
            onReplace = onUpload,
            onClear = { onChange("") }
        )
        is VertexJsonStatus.Empty -> {
            if (hasExistingKey && !showPasteField) VertexSavedCard(onReplace = onUpload)
            VertexActionButtonsRow(showPasteField, onUpload) { onTogglePaste(!showPasteField) }
        }
        is VertexJsonStatus.Invalid -> {
            VertexActionButtonsRow(true, onUpload) { onTogglePaste(false); onChange("") }
            AvalonText(
                text = stringResource(Res.string.ai_recommendations_vertex_invalid_json),
                style = AvalonTheme.typography.metadata,
                color = AvalonTheme.colors.statusDanger
            )
        }
    }
}

@Composable
private fun rememberVertexJsonPicker(onLoaded: (String) -> Unit): PickerResultLauncher {
    val scope = rememberCoroutineScope()
    return rememberFilePickerLauncher(type = FileKitType.File(extensions = listOf(JSON_EXTENSION))) { file ->
        file?.let { selected ->
            scope.launch {
                try {
                    onLoaded(selected.readBytes().decodeToString())
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    onLoaded("")
                }
            }
        }
    }
}

@Composable
private fun VertexHeaderRow(hasExistingKey: Boolean, onClear: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = stringResource(Res.string.ai_recommendations_service_account_json_label),
            style = AvalonTheme.typography.uiLabel,
            color = AvalonTheme.colors.textSecondary
        )
        if (hasExistingKey) {
            AvalonButton(
                text = stringResource(Res.string.ai_recommendations_btn_delete_json),
                onClick = onClear,
                variant = AvalonButtonVariant.Ghost,
                size = AvalonButtonSize.Compact
            )
        }
    }
}

@Composable
private fun VertexActionButtonsRow(
    showPasteField: Boolean,
    onUpload: () -> Unit,
    onTogglePaste: () -> Unit
) {
    val pasteLabelRes = if (showPasteField) {
        Res.string.ai_recommendations_vertex_hide_paste
    } else {
        Res.string.ai_recommendations_vertex_paste_json
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        AvalonButton(
            text = stringResource(Res.string.ai_recommendations_vertex_upload_json),
            onClick = onUpload,
            leadingIcon = { AvalonIcon(Lucide.Upload, contentDescription = null, modifier = Modifier.size(14.dp)) },
            variant = AvalonButtonVariant.Secondary,
            size = AvalonButtonSize.Compact
        )
        AvalonButton(
            text = stringResource(pasteLabelRes),
            onClick = onTogglePaste,
            variant = AvalonButtonVariant.Ghost,
            size = AvalonButtonSize.Compact
        )
    }
}

@Composable
private fun VertexValidCard(
    status: VertexJsonStatus.Valid,
    onReplace: () -> Unit,
    onClear: () -> Unit
) {
    val colors = AvalonTheme.colors
    AvalonSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = AvalonTheme.shapes.control,
        color = colors.bgElevated,
        border = BorderStroke(1.dp, colors.statusLive)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                StatusDotLabel(stringResource(Res.string.ai_recommendations_vertex_valid_badge))
                val project = stringResource(Res.string.ai_recommendations_vertex_project_fmt, status.projectId)
                val email = stringResource(Res.string.ai_recommendations_vertex_email_fmt, status.maskedEmail)
                AvalonText(text = project, style = AvalonTheme.typography.metadata, color = colors.textPrimary)
                AvalonText(text = email, style = AvalonTheme.typography.metadata, color = colors.textSecondary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                AvalonButton(
                    text = stringResource(Res.string.ai_recommendations_vertex_replace_json),
                    onClick = onReplace, variant = AvalonButtonVariant.Ghost, size = AvalonButtonSize.Compact
                )
                AvalonButton(
                    text = stringResource(Res.string.ai_recommendations_btn_delete_json),
                    onClick = onClear, variant = AvalonButtonVariant.Ghost, size = AvalonButtonSize.Compact
                )
            }
        }
    }
}

@Composable
private fun VertexSavedCard(onReplace: () -> Unit) {
    val colors = AvalonTheme.colors
    AvalonSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = AvalonTheme.shapes.control,
        color = colors.bgElevated,
        border = BorderStroke(1.dp, colors.borderSubtle)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusDotLabel(stringResource(Res.string.ai_recommendations_vertex_saved_badge))
            AvalonButton(
                text = stringResource(Res.string.ai_recommendations_vertex_replace_json),
                onClick = onReplace,
                variant = AvalonButtonVariant.Ghost,
                size = AvalonButtonSize.Compact
            )
        }
    }
}

@Composable
private fun StatusDotLabel(label: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(STATUS_DOT_DP.dp)
                .clip(AvalonTheme.shapes.circle)
                .background(AvalonTheme.colors.statusLive)
        )
        AvalonText(text = label, style = AvalonTheme.typography.uiLabel, color = AvalonTheme.colors.textPrimary)
    }
}
