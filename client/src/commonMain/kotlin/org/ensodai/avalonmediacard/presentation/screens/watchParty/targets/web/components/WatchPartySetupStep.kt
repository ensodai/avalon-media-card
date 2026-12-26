package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.watch_party_btn_submit_create
import avalonmediacard.client.generated.resources.watch_party_control_mode_democratic
import avalonmediacard.client.generated.resources.watch_party_control_mode_host
import avalonmediacard.client.generated.resources.watch_party_control_mode_label
import avalonmediacard.client.generated.resources.watch_party_default_room_title
import avalonmediacard.client.generated.resources.watch_party_room_title_label
import avalonmediacard.client.generated.resources.watch_party_source_change
import avalonmediacard.client.generated.resources.watch_party_source_close_selector
import avalonmediacard.client.generated.resources.watch_party_source_label
import avalonmediacard.client.generated.resources.watch_party_source_select_hint
import avalonmediacard.client.generated.resources.watch_party_source_selected
import avalonmediacard.client.generated.resources.watch_party_source_test
import avalonmediacard.client.generated.resources.watch_party_source_verified
import avalonmediacard.client.generated.resources.watch_party_title_format
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Crown
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Users
import org.ensodai.avalonmediacard.contract.model.WatchRoomControlMode
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSegmentedControl
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.components.AvalonTextField
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.watchParty.action.WatchPartyActions
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.lobby.formatSourceProviderTitle
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyViewState
import org.jetbrains.compose.resources.stringResource

private const val PILL_BG_ALPHA = 0.2f
private const val PILL_BORDER_ALPHA = 0.5f

@Composable
fun WatchPartySetupStep(
    state: WatchPartyViewState,
    actions: WatchPartyActions,
    modifier: Modifier = Modifier
) {
    val defaultTitle = if (state.mediaTitle.isNotBlank()) {
        stringResource(Res.string.watch_party_title_format, state.mediaTitle)
    } else {
        stringResource(Res.string.watch_party_default_room_title)
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SetupRoomTitleField(
            value = state.roomTitleInput,
            placeholder = defaultTitle,
            onValueChange = actions.onRoomTitleChanged
        )
        SetupControlModeSelector(
            controlMode = state.controlMode,
            onControlModeChanged = actions.onControlModeChanged
        )
        SetupSourceSection(state = state, actions = actions)
        state.createError?.let { error ->
            AvalonText(
                text = error,
                style = AvalonTheme.typography.microCaption,
                color = AvalonTheme.colors.statusDanger
            )
        }
        AvalonButton(
            text = stringResource(Res.string.watch_party_btn_submit_create),
            variant = AvalonButtonVariant.Primary,
            size = AvalonButtonSize.Standard,
            enabled = state.selectedSourceId != null && !state.isCreatingRoom,
            isLoading = state.isCreatingRoom,
            modifier = Modifier.fillMaxWidth(),
            onClick = actions.onCreateRoom
        )
    }
}

@Composable
private fun SetupRoomTitleField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AvalonText(
            text = stringResource(Res.string.watch_party_room_title_label),
            style = AvalonTheme.typography.metadata,
            color = AvalonTheme.colors.textSecondary
        )
        AvalonTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SetupControlModeSelector(
    controlMode: WatchRoomControlMode,
    onControlModeChanged: (WatchRoomControlMode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AvalonText(
            text = stringResource(Res.string.watch_party_control_mode_label),
            style = AvalonTheme.typography.metadata,
            color = AvalonTheme.colors.textSecondary
        )
        AvalonSegmentedControl(
            items = listOf(WatchRoomControlMode.HOST_ONLY, WatchRoomControlMode.DEMOCRATIC),
            selectedItem = controlMode,
            onItemSelected = onControlModeChanged,
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = { mode ->
                AvalonIcon(
                    imageVector = if (mode == WatchRoomControlMode.HOST_ONLY) Lucide.Crown else Lucide.Users,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
            },
            itemLabel = { mode ->
                val labelRes = when (mode) {
                    WatchRoomControlMode.HOST_ONLY -> Res.string.watch_party_control_mode_host
                    WatchRoomControlMode.DEMOCRATIC -> Res.string.watch_party_control_mode_democratic
                }
                AvalonText(
                    text = stringResource(labelRes),
                    style = AvalonTheme.typography.metadata
                )
            }
        )
    }
}

@Composable
private fun SetupSourceSection(state: WatchPartyViewState, actions: WatchPartyActions) {
    val sectionShape = AvalonTheme.shapes.container
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(sectionShape)
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), sectionShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AvalonText(
            text = stringResource(Res.string.watch_party_source_label),
            style = AvalonTheme.typography.metadata,
            fontWeight = FontWeight.SemiBold,
            color = Color.White
        )
        if (state.selectedSourceId == null) {
            SetupEmptySourceRow(
                isSelectingSource = state.isSelectingSource,
                onToggleSelect = { actions.onToggleSelectSource(!state.isSelectingSource) }
            )
        } else {
            SetupSelectedSourceRow(state = state, actions = actions)
        }
    }
}

@Composable
private fun SetupEmptySourceRow(isSelectingSource: Boolean, onToggleSelect: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        AvalonText(
            text = stringResource(Res.string.watch_party_source_select_hint),
            style = AvalonTheme.typography.microCaption,
            color = Color.White.copy(alpha = 0.5f)
        )
        val buttonRes = if (isSelectingSource) {
            Res.string.watch_party_source_close_selector
        } else {
            Res.string.watch_party_source_select_hint
        }
        AvalonButton(
            text = stringResource(buttonRes),
            variant = AvalonButtonVariant.Primary,
            size = AvalonButtonSize.Compact,
            onClick = onToggleSelect
        )
    }
}

@Composable
private fun SetupSelectedSourceRow(state: WatchPartyViewState, actions: WatchPartyActions) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        SetupSelectedSourceMeta(state = state, modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.width(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SetupVerifySourcePill(isVerified = state.isSourceVerified, onClick = actions.onTestSource)
            val toggleVariant = if (state.isSelectingSource) {
                AvalonButtonVariant.Primary
            } else {
                AvalonButtonVariant.Secondary
            }
            val toggleRes = if (state.isSelectingSource) {
                Res.string.watch_party_source_close_selector
            } else {
                Res.string.watch_party_source_change
            }
            AvalonButton(
                text = stringResource(toggleRes),
                variant = toggleVariant,
                size = AvalonButtonSize.Compact,
                onClick = { actions.onToggleSelectSource(!state.isSelectingSource) }
            )
        }
    }
}

@Composable
private fun SetupSelectedSourceMeta(state: WatchPartyViewState, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        AvalonText(
            text = state.selectedSourceName ?: stringResource(Res.string.watch_party_source_selected),
            style = AvalonTheme.typography.metadata,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        state.selectedSourceType?.let { sType ->
            AvalonText(
                text = formatSourceProviderTitle(sType) ?: sType.uppercase(),
                style = AvalonTheme.typography.monoTech,
                fontWeight = FontWeight.SemiBold,
                color = AvalonTheme.colors.textSecondary
            )
        }
    }
}

@Composable
private fun SetupVerifySourcePill(isVerified: Boolean, onClick: () -> Unit) {
    val pillColor = if (isVerified) AvalonTheme.colors.statusLive else AvalonTheme.colors.statusWarn
    val pillShape = AvalonTheme.shapes.segmentThumb
    Row(
        modifier = Modifier
            .height(34.dp)
            .avalonInteractive(role = AvalonInteractiveRole.Control, shape = pillShape, onClick = onClick)
            .clip(pillShape)
            .background(pillColor.copy(alpha = PILL_BG_ALPHA))
            .border(1.dp, pillColor.copy(alpha = PILL_BORDER_ALPHA), pillShape)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        VerifySourcePillContent(isVerified = isVerified, pillColor = pillColor)
    }
}

@Composable
private fun VerifySourcePillContent(isVerified: Boolean, pillColor: Color) {
    val labelRes = if (isVerified) Res.string.watch_party_source_verified else Res.string.watch_party_source_test
    val icon = if (isVerified) Lucide.Check else Lucide.Play
    val iconSize = if (isVerified) 14.dp else 13.dp
    val weight = if (isVerified) FontWeight.SemiBold else FontWeight.Medium
    AvalonIcon(imageVector = icon, contentDescription = null, tint = pillColor, modifier = Modifier.size(iconSize))
    AvalonText(
        text = stringResource(labelRes),
        style = AvalonTheme.typography.microCaption,
        fontWeight = weight,
        color = pillColor
    )
}

