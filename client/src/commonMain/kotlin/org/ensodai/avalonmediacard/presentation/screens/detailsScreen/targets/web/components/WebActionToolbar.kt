package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.targets.web.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_btn_watch_online
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Play
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ButtonItem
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
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.initialFocus
import org.jetbrains.compose.resources.stringResource

private const val TOOLBAR_FADE_MS = 300

@Composable
fun WebActionToolbar(
    modifier: Modifier = Modifier,
    playButtons: SlotData.ButtonGroup?,
    collectionButtons: SlotData.ButtonGroup?,
    userActions: SlotData.UserActions?,
    isLoading: Boolean = false,
    onAction: (Action) -> Unit,
    primaryFocusRequester: FocusRequester? = null,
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
                primaryFocusRequester = primaryFocusRequester,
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
    primaryFocusRequester: FocusRequester?,
    onRequestOtherSource: (() -> Unit)?,
    onOpenWatchParty: (() -> Unit)?
) {
    val buttons = collectionButtons?.buttons.orEmpty()
    val customListBtn = buttons.find { it.customLists != null || it.createListActionTemplate != null }
    val favoriteBtn = buttons.find { it.customLists == null && it.createListActionTemplate == null }
    val hasSecondarySection = userActions != null || onOpenWatchParty != null || onRequestOtherSource != null

    Row(
        modifier = Modifier.focusGroup(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PrimaryWatchButton(
            primaryBtn = playButtons?.buttons?.firstOrNull(),
            focusRequester = primaryFocusRequester,
            onAction = onAction
        )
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
    primaryBtn: ButtonItem?,
    focusRequester: FocusRequester?,
    onAction: (Action) -> Unit
) {
    val playLabel = primaryBtn?.label?.takeIf { it.isNotBlank() } ?: stringResource(Res.string.details_btn_watch_online)
    AvalonButton(
        text = playLabel,
        onClick = { primaryBtn?.action?.let(onAction) },
        modifier = Modifier.initialFocus(focusRequester),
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
    button: ButtonItem,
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
