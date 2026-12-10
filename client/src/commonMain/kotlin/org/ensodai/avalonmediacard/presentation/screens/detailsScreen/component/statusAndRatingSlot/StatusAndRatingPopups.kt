package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.statusAndRatingSlot

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_status_my
import avalonmediacard.client.generated.resources.details_status_remove
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AvalonDropdownMenu
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AvalonDropdownMenuItem
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.EpisodeRatingPopup
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.TvEpisodeRatingPopup
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.AvalonTvDrawerItem
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.TvDrawerEffect
import org.jetbrains.compose.resources.stringResource

private const val DROPDOWN_HOVER_SCALE = 1.04f

@Composable
internal fun ActionTriggerButtonRow(
    icon: ImageVector,
    label: String,
    iconTint: Color,
    isLoading: Boolean,
    focusRequester: FocusRequester,
    onClick: () -> Unit
) {
    val isTvTarget = LocalDeviceTarget.current.isTv
    Row(
        modifier = Modifier
            .focusRequester(focusRequester)
            .shimmerPlaceholder(isLoading, AvalonTheme.shapes.control)
            .tvAndWebHoverEffect(
                scaleTarget = DROPDOWN_HOVER_SCALE,
                shape = AvalonTheme.shapes.control,
                clickEnabled = !isLoading,
                onClick = onClick
            )
            .padding(vertical = 8.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonIcon(
            icon,
            contentDescription = null,
            tint = if (isLoading) Color.Transparent else iconTint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        AvalonText(
            text = label,
            color = if (isLoading) Color.Transparent else AvalonTheme.colors.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
        if (!isTvTarget) {
            Spacer(modifier = Modifier.width(4.dp))
            AvalonIcon(
                Lucide.ChevronDown,
                contentDescription = null,
                tint = if (isLoading) Color.Transparent else AvalonTheme.colors.textMuted,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
internal fun StatusSelectionMenuOverlay(
    component: SlotData.UserActions,
    focusRequester: FocusRequester,
    onAction: (Action) -> Unit,
    onDismiss: () -> Unit
) {
    if (LocalDeviceTarget.current.isTv) {
        StatusTvDrawer(component, focusRequester, onAction, onDismiss)
    } else {
        StatusWebDropdown(component, onAction, onDismiss)
    }
}

@Composable
private fun StatusTvDrawer(
    component: SlotData.UserActions,
    focusRequester: FocusRequester,
    onAction: (Action) -> Unit,
    onDismiss: () -> Unit
) {
    TvDrawerEffect(
        title = stringResource(Res.string.details_status_my),
        icon = Lucide.Eye,
        callerFocusRequester = focusRequester,
        onDismiss = onDismiss
    ) {
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                AvalonTvDrawerItem(
                    title = stringResource(Res.string.details_status_remove),
                    icon = Lucide.X,
                    isSelected = component.currentStatus == MediaStatus.NONE,
                    onClick = {
                        component.statusOptions[MediaStatus.NONE]?.let(onAction)
                        onDismiss()
                    }
                )
            }
            items(DefaultStatusOptionList) { option ->
                AvalonTvDrawerItem(
                    title = stringResource(option.labelRes),
                    isSelected = component.currentStatus == option.status,
                    onClick = {
                        component.statusOptions[option.status]?.let(onAction)
                        onDismiss()
                    }
                )
            }
        }
    }
}

@Composable
private fun StatusWebDropdown(
    component: SlotData.UserActions,
    onAction: (Action) -> Unit,
    onDismiss: () -> Unit
) {
    val density = LocalDensity.current
    AvalonDropdownMenu(
        expanded = true,
        alignment = Alignment.TopStart,
        offset = IntOffset(0, with(density) { 40.dp.roundToPx() }),
        onDismissRequest = onDismiss
    ) {
        DefaultStatusOptionList.forEach { option ->
            val isSelected = component.currentStatus == option.status
            val itemColor = if (isSelected) {
                AvalonTheme.colors.accentPrimary
            } else {
                AvalonTheme.colors.textPrimary
            }
            AvalonDropdownMenuItem(
                text = stringResource(option.labelRes),
                icon = if (isSelected) Lucide.Check else null,
                textColor = itemColor,
                iconColor = itemColor,
                onClick = {
                    val newStatus = if (isSelected) MediaStatus.NONE else option.status
                    component.statusOptions[newStatus]?.let(onAction)
                    onDismiss()
                }
            )
        }
    }
}

@Composable
internal fun RatingSelectionMenuOverlay(
    component: SlotData.UserActions,
    focusRequester: FocusRequester,
    onAction: (Action) -> Unit,
    onDismiss: () -> Unit
) {
    val onRate: (Int) -> Unit = { rating ->
        component.ratingOptions[rating]?.let(onAction)
        onDismiss()
    }
    if (LocalDeviceTarget.current.isTv) {
        TvEpisodeRatingPopup(
            currentRating = component.currentRating,
            maxRating = component.maxRating,
            callerFocusRequester = focusRequester,
            onDismiss = onDismiss,
            onRate = onRate
        )
    } else {
        val density = LocalDensity.current
        EpisodeRatingPopup(
            currentRating = component.currentRating,
            maxRating = component.maxRating,
            alignment = Alignment.TopStart,
            offset = IntOffset(0, with(density) { 40.dp.roundToPx() }),
            onDismiss = onDismiss,
            onRate = onRate
        )
    }
}
