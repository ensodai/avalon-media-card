package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.tv.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.watch_party_control_mode_democratic
import avalonmediacard.client.generated.resources.watch_party_control_mode_host
import avalonmediacard.client.generated.resources.watch_party_control_mode_label
import avalonmediacard.client.generated.resources.watch_party_source_change
import avalonmediacard.client.generated.resources.watch_party_source_label
import avalonmediacard.client.generated.resources.watch_party_source_select_hint
import avalonmediacard.client.generated.resources.watch_party_source_selected
import avalonmediacard.client.generated.resources.watch_party_source_test
import avalonmediacard.client.generated.resources.watch_party_source_verified
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.HardDrive
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.RefreshCw
import org.ensodai.avalonmediacard.contract.model.WatchRoomControlMode
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.ensodai.avalonmediacard.presentation.screens.watchParty.action.WatchPartyActions
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.lobby.formatSourceProviderTitle
import org.ensodai.avalonmediacard.presentation.screens.watchParty.viewState.WatchPartyViewState
import org.jetbrains.compose.resources.stringResource

private data class PillVisualStyle(
    val accentColor: Color,
    val bgColor: Color,
    val borderColor: Color,
    val contentColor: Color
)

@Composable
internal fun ControlModeSelector(
    controlMode: WatchRoomControlMode,
    onControlModeChanged: (WatchRoomControlMode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AvalonText(
            text = stringResource(Res.string.watch_party_control_mode_label),
            style = AvalonTheme.typography.metadata,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = 0.75f)
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ControlModeOptionTile(
                label = "👑 " + stringResource(Res.string.watch_party_control_mode_host),
                isSelected = controlMode == WatchRoomControlMode.HOST_ONLY,
                onClick = { onControlModeChanged(WatchRoomControlMode.HOST_ONLY) },
                modifier = Modifier.weight(1f)
            )
            ControlModeOptionTile(
                label = "🗳️ " + stringResource(Res.string.watch_party_control_mode_democratic),
                isSelected = controlMode == WatchRoomControlMode.DEMOCRATIC,
                onClick = { onControlModeChanged(WatchRoomControlMode.DEMOCRATIC) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ControlModeOptionTile(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = AvalonTheme.colors.accentWatchParty
    val tileShape = AvalonTheme.shapes.control
    val bgColor = if (isSelected) accentColor.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f)
    val borderColor = if (isSelected) accentColor else Color.White.copy(alpha = 0.12f)
    Box(
        modifier = modifier
            .height(52.dp)
            .tvAndWebHoverEffect(
                scaleTarget = 1.04f,
                shape = tileShape,
                activeBorderColor = accentColor,
                onClick = onClick
            )
            .clip(tileShape)
            .background(bgColor)
            .border(1.5.dp, borderColor, tileShape)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        AvalonText(
            text = label,
            style = AvalonTheme.typography.metadata,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = Color.White
        )
    }
}

@Composable
internal fun SourceSelectionSection(
    state: WatchPartyViewState,
    actions: WatchPartyActions,
    initialFocusRequester: FocusRequester
) {
    val sectionShape = AvalonTheme.shapes.container
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(sectionShape)
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), sectionShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AvalonText(
            text = stringResource(Res.string.watch_party_source_label),
            style = AvalonTheme.typography.metadata,
            fontWeight = FontWeight.SemiBold,
            color = Color.White
        )
        if (state.selectedSourceId == null) {
            SelectSourcePromptButton(initialFocusRequester) { actions.onToggleSelectSource(true) }
        } else {
            SelectedSourceCardContent(state, actions)
        }
    }
}

@Composable
private fun SelectSourcePromptButton(
    focusRequester: FocusRequester,
    onClick: () -> Unit
) {
    val accentColor = AvalonTheme.colors.accentWatchParty
    val buttonShape = AvalonTheme.shapes.control
    Row(
        modifier = Modifier
            .focusRequester(focusRequester)
            .fillMaxWidth()
            .height(52.dp)
            .tvAndWebHoverEffect(
                scaleTarget = 1.02f,
                shape = buttonShape,
                activeBorderColor = accentColor,
                onClick = onClick
            )
            .clip(buttonShape)
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.15f), buttonShape)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        AvalonIcon(Lucide.HardDrive, null, tint = accentColor, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(10.dp))
        AvalonText(
            text = stringResource(Res.string.watch_party_source_select_hint),
            style = AvalonTheme.typography.uiLabel,
            fontWeight = FontWeight.SemiBold,
            color = Color.White
        )
    }
}

@Composable
private fun SelectedSourceCardContent(state: WatchPartyViewState, actions: WatchPartyActions) {
    val accentColor = AvalonTheme.colors.accentWatchParty
    val changePillStyle = PillVisualStyle(
        accentColor = accentColor,
        bgColor = Color.White.copy(alpha = 0.1f),
        borderColor = Color.White.copy(alpha = 0.15f),
        contentColor = Color.White
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            AvalonText(
                text = state.selectedSourceName ?: stringResource(Res.string.watch_party_source_selected),
                style = AvalonTheme.typography.uiLabel,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            state.selectedSourceType?.let { sType ->
                AvalonText(
                    text = formatSourceProviderTitle(sType) ?: sType.uppercase(),
                    style = AvalonTheme.typography.microCaption,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SourceVerifyButton(state.isSourceVerified, actions.onTestSource, Modifier.weight(1f))
            SourceActionPill(
                label = stringResource(Res.string.watch_party_source_change),
                icon = Lucide.RefreshCw,
                style = changePillStyle,
                onClick = { actions.onToggleSelectSource(true) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SourceVerifyButton(
    isVerified: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (isVerified) AvalonTheme.colors.statusLive else AvalonTheme.colors.statusWarn
    val labelRes =
        if (isVerified) Res.string.watch_party_source_verified else Res.string.watch_party_source_test
    SourceActionPill(
        label = stringResource(labelRes),
        icon = if (isVerified) Lucide.Check else Lucide.Play,
        style = PillVisualStyle(
            accentColor = accent,
            bgColor = accent.copy(alpha = 0.2f),
            borderColor = accent.copy(alpha = 0.5f),
            contentColor = accent
        ),
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
private fun SourceActionPill(
    label: String,
    icon: ImageVector,
    style: PillVisualStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillShape = AvalonTheme.shapes.media
    Row(
        modifier = modifier
            .height(44.dp)
            .tvAndWebHoverEffect(
                scaleTarget = 1.03f,
                shape = pillShape,
                activeBorderColor = style.accentColor,
                onClick = onClick
            )
            .clip(pillShape)
            .background(style.bgColor)
            .border(1.dp, style.borderColor, pillShape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        AvalonIcon(icon, null, tint = style.contentColor, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        AvalonText(
            text = label,
            style = AvalonTheme.typography.metadata,
            fontWeight = FontWeight.SemiBold,
            color = style.contentColor
        )
    }
}
