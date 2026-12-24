package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_btn_pick_count_fmt
import avalonmediacard.client.generated.resources.ai_recommendations_btn_running
import avalonmediacard.client.generated.resources.ai_recommendations_note_dock_placeholder
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pencil
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.action.AiRecommendationsActions
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.viewState.AiRecommendationsUiState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.rememberSyncedTextFieldState
import org.jetbrains.compose.resources.stringResource

private const val DOCK_HEIGHT_DP = 64
private const val DIVIDER_HEIGHT_DP = 24

@Composable
internal fun AiBottomLaunchDock(
    state: AiRecommendationsUiState,
    hasEffectiveKey: Boolean,
    actions: AiRecommendationsActions,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val ctaText = if (state.isRunning) {
        stringResource(Res.string.ai_recommendations_btn_running)
    } else {
        stringResource(Res.string.ai_recommendations_btn_pick_count_fmt, state.selectedItems.size)
    }

    Box(modifier = modifier.fillMaxWidth().background(colors.bgOverlay)) {
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.borderOverlay).align(Alignment.TopCenter))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(DOCK_HEIGHT_DP.dp)
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InlineNoteInput(
                value = state.userNote,
                onValueChange = actions.onUserNoteChange,
                modifier = Modifier.weight(1f)
            )
            Box(modifier = Modifier.width(1.dp).height(DIVIDER_HEIGHT_DP.dp).background(colors.borderSubtle))
            AiTargetFormatPopupButton(
                selected = state.targetMediaType,
                includeRemakeOriginals = state.includeRemakeOriginals,
                onSelect = actions.onSelectTargetMediaType,
                onToggleIncludeRemakes = actions.onToggleIncludeRemakes
            )
            AvalonButton(
                text = ctaText,
                onClick = actions.onStartRun,
                variant = AvalonButtonVariant.Primary,
                enabled = hasEffectiveKey && state.selectedItems.isNotEmpty() && !state.isRunning,
                isLoading = state.isRunning,
                trailingIcon = { AvalonIcon(Lucide.ArrowRight, null, modifier = Modifier.size(15.dp)) }
            )
        }
    }
}

@Composable
private fun InlineNoteInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonIcon(Lucide.Pencil, null, modifier = Modifier.size(15.dp), tint = colors.textMuted)
        val textFieldState = rememberSyncedTextFieldState(value = value, onValueChange = onValueChange)
        BasicTextField(
            state = textFieldState,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = AvalonTheme.typography.bodyMedium.copy(color = colors.textPrimary),
            cursorBrush = SolidColor(colors.textPrimary),
            modifier = Modifier.fillMaxWidth(),
            decorator = TextFieldDecorator { innerTextField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (textFieldState.text.isEmpty()) {
                        AvalonText(
                            text = stringResource(Res.string.ai_recommendations_note_dock_placeholder),
                            style = AvalonTheme.typography.bodyMedium,
                            color = colors.textMuted,
                            maxLines = 1
                        )
                    }
                    innerTextField()
                }
            }
        )
    }
}
