package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.web.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_btn_watch_online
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
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.Star
import com.composables.icons.lucide.Users
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.IconType
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonIconButton
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.IconManager
import org.ensodai.avalonmediacard.presentation.components.shimmerPlaceholder
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AvalonDropdownMenu
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AvalonDropdownMenuItem
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.EpisodeRatingPopup
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.statusAndRatingSlot.DefaultStatusOptionList
import org.jetbrains.compose.resources.stringResource

private const val TOOLBAR_FADE_MS = 300
private const val MENU_OFFSET_DP = 46

@Composable
fun WebActionToolbar(
    modifier: Modifier = Modifier,
    playButtons: SlotData.ButtonGroup?,
    collectionButtons: SlotData.ButtonGroup?,
    userActions: SlotData.UserActions?,
    isLoading: Boolean = false,
    onAction: (Action) -> Unit,
    onRequestOtherSource: (() -> Unit)? = null,
    onOpenWatchParty: (() -> Unit)? = null
) {
    Crossfade(
        targetState = isLoading,
        animationSpec = tween(TOOLBAR_FADE_MS, easing = FastOutSlowInEasing),
        modifier = modifier
    ) { loading ->
        if (loading) {
            WebActionToolbarSkeleton(showSettingsSlot = onOpenWatchParty != null)
        } else {
            WebActionToolbarRow(
                playButtons = playButtons,
                collectionButtons = collectionButtons,
                userActions = userActions,
                onAction = onAction,
                onRequestOtherSource = onRequestOtherSource,
                onOpenWatchParty = onOpenWatchParty
            )
        }
    }
}

@Composable
private fun WebActionToolbarSkeleton(showSettingsSlot: Boolean) {
    val shape = AvalonTheme.shapes.control
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.width(160.dp).height(44.dp).shimmerPlaceholder(true, shape))
        Box(Modifier.width(110.dp).height(40.dp).shimmerPlaceholder(true, shape))
        Box(Modifier.size(40.dp).shimmerPlaceholder(true, shape))
        Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(20.dp).background(AvalonTheme.colors.borderSubtle))
        Box(Modifier.width(110.dp).height(40.dp).shimmerPlaceholder(true, shape))
        Box(Modifier.width(90.dp).height(40.dp).shimmerPlaceholder(true, shape))
        if (showSettingsSlot) {
            Box(Modifier.size(40.dp).shimmerPlaceholder(true, shape))
        }
    }
}

@Composable
private fun WebActionToolbarRow(
    playButtons: SlotData.ButtonGroup?,
    collectionButtons: SlotData.ButtonGroup?,
    userActions: SlotData.UserActions?,
    onAction: (Action) -> Unit,
    onRequestOtherSource: (() -> Unit)?,
    onOpenWatchParty: (() -> Unit)?
) {
    val buttons = collectionButtons?.buttons.orEmpty()
    val customListBtn = buttons.find { it.customLists != null || it.createListActionTemplate != null }
    val favoriteBtn = buttons.find { it.customLists == null && it.createListActionTemplate == null }
    val hasSecondarySection = userActions != null || onOpenWatchParty != null || onRequestOtherSource != null

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PrimaryWatchButton(primaryBtn = playButtons?.buttons?.firstOrNull(), onAction = onAction)
        customListBtn?.let { WebCustomListButton(button = it, onAction = onAction) }
        favoriteBtn?.let { FavoriteToolbarButton(button = it, onAction = onAction) }
        if (hasSecondarySection) {
            Box(
                Modifier
                    .padding(horizontal = 4.dp)
                    .width(1.dp)
                    .height(20.dp)
                    .background(AvalonTheme.colors.borderSubtle)
            )
            WebToolbarSecondaryActions(userActions, onAction, onOpenWatchParty, onRequestOtherSource)
        }
    }
}

@Composable
private fun PrimaryWatchButton(
    primaryBtn: org.ensodai.avalonmediacard.contract.slot.ButtonItem?,
    onAction: (Action) -> Unit
) {
    val playLabel = primaryBtn?.label?.takeIf { it.isNotBlank() } ?: stringResource(Res.string.details_btn_watch_online)
    AvalonButton(
        text = playLabel,
        onClick = { primaryBtn?.action?.let(onAction) },
        variant = AvalonButtonVariant.Primary,
        size = AvalonButtonSize.Hero,
        leadingIcon = { AvalonIcon(Lucide.Play, contentDescription = null, modifier = Modifier.size(18.dp)) }
    )
}

@Composable
private fun WebToolbarSecondaryActions(
    userActions: SlotData.UserActions?,
    onAction: (Action) -> Unit,
    onOpenWatchParty: (() -> Unit)?,
    onRequestOtherSource: (() -> Unit)?
) {
    if (userActions != null) {
        WebStatusDropdown(userActions = userActions, onAction = onAction)
        WebRatingDropdown(userActions = userActions, onAction = onAction)
    }
    if (onOpenWatchParty != null || onRequestOtherSource != null) {
        WebSettingsMenuButton(onOpenWatchParty = onOpenWatchParty, onRequestOtherSource = onRequestOtherSource)
    }
}

@Composable
private fun FavoriteToolbarButton(
    button: org.ensodai.avalonmediacard.contract.slot.ButtonItem,
    onAction: (Action) -> Unit
) {
    val isFavorite = button.icon == IconType.HEART_FILLED
    val tint = if (isFavorite) AvalonTheme.colors.statusDanger else AvalonTheme.colors.textPrimary
    AvalonIconButton(
        onClick = { button.action?.let(onAction) },
        contentDescription = "Favorite",
        variant = AvalonButtonVariant.Secondary,
        size = AvalonButtonSize.Standard
    ) {
        AvalonIcon(
            imageVector = IconManager.getIcon(button.icon),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun WebSettingsMenuButton(
    onOpenWatchParty: (() -> Unit)?,
    onRequestOtherSource: (() -> Unit)?
) {
    var expanded by remember { mutableStateOf(false) }
    val density = LocalDensity.current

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
            AvalonDropdownMenu(
                expanded = true,
                alignment = Alignment.TopStart,
                offset = IntOffset(0, with(density) { MENU_OFFSET_DP.dp.roundToPx() }),
                onDismissRequest = { expanded = false }
            ) {
                onOpenWatchParty?.let { openParty ->
                    AvalonDropdownMenuItem(
                        text = stringResource(Res.string.watch_party_title),
                        icon = Lucide.Users,
                        textColor = AvalonTheme.colors.textPrimary,
                        iconColor = AvalonTheme.colors.accentPrimary,
                        onClick = { expanded = false; openParty() }
                    )
                }
                onRequestOtherSource?.let { selectSource ->
                    AvalonDropdownMenuItem(
                        text = stringResource(Res.string.details_sources_select),
                        icon = Lucide.HardDrive,
                        textColor = AvalonTheme.colors.textPrimary,
                        iconColor = AvalonTheme.colors.accentPrimary,
                        onClick = { expanded = false; selectSource() }
                    )
                }
            }
        }
    }
}

@Composable
private fun WebStatusDropdown(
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
private fun WebRatingDropdown(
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
            val density = LocalDensity.current
            EpisodeRatingPopup(
                currentRating = currentRating,
                maxRating = userActions.maxRating,
                alignment = Alignment.TopStart,
                offset = IntOffset(0, with(density) { MENU_OFFSET_DP.dp.roundToPx() }),
                onDismiss = { expanded = false },
                onRate = { rating ->
                    userActions.ratingOptions[rating]?.let(onAction)
                    expanded = false
                }
            )
        }
    }
}
