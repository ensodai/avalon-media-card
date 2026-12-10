package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.web.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_rating_my
import avalonmediacard.client.generated.resources.details_rating_rate
import avalonmediacard.client.generated.resources.details_sources_select
import avalonmediacard.client.generated.resources.details_status_add
import avalonmediacard.client.generated.resources.settings_title
import avalonmediacard.client.generated.resources.watch_party_title
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.HardDrive
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.Star
import com.composables.icons.lucide.Users
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonIconButton
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AvalonDropdownMenu
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AvalonDropdownMenuItem
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.EpisodeRatingPopup
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.statusAndRatingSlot.DefaultStatusOptionList
import org.jetbrains.compose.resources.stringResource

private const val MENU_OFFSET_DP = 46

@Composable
internal fun WebSettingsMenuButton(
    onOpenWatchParty: (() -> Unit)?,
    onRequestOtherSource: (() -> Unit)?
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        AvalonIconButton(
            onClick = { expanded = !expanded },
            contentDescription = stringResource(Res.string.settings_title),
            variant = AvalonButtonVariant.Secondary,
            size = AvalonButtonSize.Standard
        ) {
            AvalonIcon(
                imageVector = Lucide.Settings,
                contentDescription = null,
                tint = if (expanded) AvalonTheme.colors.textPrimary else AvalonTheme.colors.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
        if (expanded) {
            WebSettingsDropdownMenu(
                onOpenWatchParty = onOpenWatchParty,
                onRequestOtherSource = onRequestOtherSource,
                onDismiss = { expanded = false }
            )
        }
    }
}

@Composable
private fun WebSettingsDropdownMenu(
    onOpenWatchParty: (() -> Unit)?,
    onRequestOtherSource: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val density = LocalDensity.current
    AvalonDropdownMenu(
        expanded = true,
        alignment = Alignment.TopStart,
        offset = IntOffset(0, with(density) { MENU_OFFSET_DP.dp.roundToPx() }),
        onDismissRequest = onDismiss
    ) {
        onOpenWatchParty?.let { openParty ->
            AvalonDropdownMenuItem(
                text = stringResource(Res.string.watch_party_title),
                icon = Lucide.Users,
                textColor = AvalonTheme.colors.textPrimary,
                iconColor = AvalonTheme.colors.accentPrimary,
                onClick = {
                    onDismiss()
                    openParty()
                }
            )
        }
        onRequestOtherSource?.let { selectSource ->
            AvalonDropdownMenuItem(
                text = stringResource(Res.string.details_sources_select),
                icon = Lucide.HardDrive,
                textColor = AvalonTheme.colors.textPrimary,
                iconColor = AvalonTheme.colors.accentPrimary,
                onClick = {
                    onDismiss()
                    selectSource()
                }
            )
        }
    }
}

@Composable
internal fun WebStatusDropdown(
    userActions: SlotData.UserActions,
    onAction: (Action) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val currentOption = DefaultStatusOptionList.find { it.status == userActions.currentStatus }
    val label = stringResource(currentOption?.labelRes ?: Res.string.details_status_add)
    val iconTint = if (currentOption != null) AvalonTheme.colors.accentPrimary else AvalonTheme.colors.textSecondary

    Box {
        AvalonButton(
            onClick = { expanded = true },
            text = label,
            leadingIcon = {
                AvalonIcon(Lucide.Eye, contentDescription = null, tint = iconTint, modifier = Modifier.size(15.dp))
            },
            trailingIcon = {
                AvalonIcon(
                    imageVector = Lucide.ChevronDown,
                    contentDescription = null,
                    tint = AvalonTheme.colors.textMuted,
                    modifier = Modifier.size(13.dp)
                )
            },
            variant = AvalonButtonVariant.Secondary,
            size = AvalonButtonSize.Standard
        )
        if (expanded) {
            StatusOptionsMenu(userActions = userActions, onAction = onAction, onDismiss = { expanded = false })
        }
    }
}

@Composable
private fun StatusOptionsMenu(
    userActions: SlotData.UserActions,
    onAction: (Action) -> Unit,
    onDismiss: () -> Unit
) {
    val density = LocalDensity.current
    val colors = AvalonTheme.colors
    AvalonDropdownMenu(
        expanded = true,
        alignment = Alignment.TopStart,
        offset = IntOffset(0, with(density) { MENU_OFFSET_DP.dp.roundToPx() }),
        onDismissRequest = onDismiss
    ) {
        DefaultStatusOptionList.forEach { option ->
            val isSelected = userActions.currentStatus == option.status
            val tint = if (isSelected) colors.accentPrimary else colors.textPrimary
            AvalonDropdownMenuItem(
                text = stringResource(option.labelRes),
                icon = if (isSelected) Lucide.Check else null,
                textColor = tint,
                iconColor = tint,
                onClick = {
                    val newStatus = if (isSelected) MediaStatus.NONE else option.status
                    userActions.statusOptions[newStatus]?.let(onAction)
                    onDismiss()
                }
            )
        }
    }
}

@Composable
internal fun WebRatingDropdown(
    userActions: SlotData.UserActions,
    onAction: (Action) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val currentRating = userActions.currentRating?.takeIf { it > 0 }
    val label = if (currentRating != null) {
        stringResource(Res.string.details_rating_my, currentRating)
    } else {
        stringResource(Res.string.details_rating_rate)
    }
    val iconTint = if (currentRating != null) AvalonTheme.colors.accentGold else AvalonTheme.colors.textMuted

    Box {
        AvalonButton(
            onClick = { expanded = true },
            text = label,
            leadingIcon = {
                AvalonIcon(Lucide.Star, contentDescription = null, tint = iconTint, modifier = Modifier.size(15.dp))
            },
            trailingIcon = {
                AvalonIcon(
                    imageVector = Lucide.ChevronDown,
                    contentDescription = null,
                    tint = AvalonTheme.colors.textMuted,
                    modifier = Modifier.size(13.dp)
                )
            },
            variant = AvalonButtonVariant.Secondary,
            size = AvalonButtonSize.Standard
        )
        if (expanded) {
            WebRatingPopup(userActions = userActions, onAction = onAction, onDismiss = { expanded = false })
        }
    }
}

@Composable
private fun WebRatingPopup(
    userActions: SlotData.UserActions,
    onAction: (Action) -> Unit,
    onDismiss: () -> Unit
) {
    val density = LocalDensity.current
    EpisodeRatingPopup(
        currentRating = userActions.currentRating?.takeIf { it > 0 },
        maxRating = userActions.maxRating,
        alignment = Alignment.TopStart,
        offset = IntOffset(0, with(density) { MENU_OFFSET_DP.dp.roundToPx() }),
        onDismiss = onDismiss,
        onRate = { rating ->
            userActions.ratingOptions[rating]?.let(onAction)
            onDismiss()
        }
    )
}
