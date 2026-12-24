package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.statusAndRatingSlot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_rating_my
import avalonmediacard.client.generated.resources.details_rating_rate
import avalonmediacard.client.generated.resources.details_status_add
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Star
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

@Composable
fun StatusAndRatingSlotContent(
    component: SlotData.UserActions,
    isLoading: Boolean = false,
    onAction: (Action) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusDropdownButton(component, isLoading, onAction)
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(16.dp)
                .background(if (isLoading) Color.Transparent else AvalonTheme.colors.borderSubtle)
        )
        RatingDropdownButton(component, isLoading, onAction)
    }
}

@Composable
fun StatusDropdownButton(
    component: SlotData.UserActions,
    isLoading: Boolean,
    onAction: (Action) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val buttonFocusRequester = remember { FocusRequester() }
    val currentStatusOption = DefaultStatusOptionList.find { it.status == component.currentStatus }
    val label = if (currentStatusOption != null) {
        stringResource(currentStatusOption.labelRes)
    } else {
        stringResource(Res.string.details_status_add)
    }
    val iconTint = if (currentStatusOption != null) {
        AvalonTheme.colors.accentPrimary
    } else {
        AvalonTheme.colors.textSecondary
    }

    Box {
        ActionTriggerButtonRow(
            icon = Lucide.Eye,
            label = label,
            iconTint = iconTint,
            isLoading = isLoading,
            focusRequester = buttonFocusRequester,
            onClick = { expanded = true }
        )
        if (expanded) {
            StatusSelectionMenuOverlay(
                component = component,
                focusRequester = buttonFocusRequester,
                onAction = onAction,
                onDismiss = {
                    expanded = false
                    buttonFocusRequester.safeRequestFocus().let { }
                }
            )
        }
    }
}

@Composable
fun RatingDropdownButton(
    component: SlotData.UserActions,
    isLoading: Boolean,
    onAction: (Action) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val buttonFocusRequester = remember { FocusRequester() }
    val currentRating = component.currentRating
    val label = if (currentRating != null) {
        stringResource(Res.string.details_rating_my, currentRating)
    } else {
        stringResource(Res.string.details_rating_rate)
    }
    val iconTint = if (currentRating != null) {
        AvalonTheme.colors.accentGold
    } else {
        AvalonTheme.colors.textSecondary
    }

    Box {
        ActionTriggerButtonRow(
            icon = Lucide.Star,
            label = label,
            iconTint = iconTint,
            isLoading = isLoading,
            focusRequester = buttonFocusRequester,
            onClick = { expanded = true }
        )
        if (expanded) {
            RatingSelectionMenuOverlay(
                component = component,
                focusRequester = buttonFocusRequester,
                onAction = onAction,
                onDismiss = {
                    expanded = false
                    buttonFocusRequester.safeRequestFocus().let { }
                }
            )
        }
    }
}
