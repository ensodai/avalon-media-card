package org.ensodai.avalonmediacard.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.common_collapse
import avalonmediacard.client.generated.resources.common_expand
import avalonmediacard.client.generated.resources.episodes_notifications_title
import avalonmediacard.client.generated.resources.nav_home
import avalonmediacard.client.generated.resources.nav_movies
import avalonmediacard.client.generated.resources.nav_my_collection
import avalonmediacard.client.generated.resources.nav_search
import avalonmediacard.client.generated.resources.nav_stats
import avalonmediacard.client.generated.resources.nav_trends
import avalonmediacard.client.generated.resources.nav_tv_shows
import avalonmediacard.client.generated.resources.nav_watch_rooms
import com.composables.icons.lucide.Bell
import com.composables.icons.lucide.ChartColumn
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.Clapperboard
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.Flame
import com.composables.icons.lucide.Folder
import com.composables.icons.lucide.Heart
import com.composables.icons.lucide.House
import com.composables.icons.lucide.LayoutGrid
import com.composables.icons.lucide.List
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.Star
import com.composables.icons.lucide.Tv
import com.composables.icons.lucide.User
import com.composables.icons.lucide.Users
import org.ensodai.avalonmediacard.contract.model.SidebarItem
import org.ensodai.avalonmediacard.contract.model.SidebarItemType
import org.ensodai.avalonmediacard.designsystem.components.AvalonDivider
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInputModality
import org.ensodai.avalonmediacard.designsystem.interaction.LocalAvalonInputModalityState
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalContentFocusRequester
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val MIN_VISIBLE_ALPHA = 0.01f
private const val CHEVRON_EXPANDED_DEGREES = 180f

private val sidebarIconMap: Map<String, ImageVector> = mapOf(
    "home" to Lucide.House,
    "movie" to Lucide.Clapperboard,
    "tv" to Lucide.Tv,
    "flame" to Lucide.Flame,
    "folder" to Lucide.Folder,
    "list" to Lucide.List,
    "plus" to Lucide.Plus,
    "settings" to Lucide.Settings,
    "heart" to Lucide.Heart,
    "eye" to Lucide.Eye,
    "star" to Lucide.Star,
    "user" to Lucide.User,
    "LibraryBooks" to Lucide.Folder,
    "search" to Lucide.Search,
    "bell" to Lucide.Bell,
    "users" to Lucide.Users,
    "stats" to Lucide.ChartColumn,
    "chart" to Lucide.ChartColumn
)

private val sidebarTitleMap: Map<String, StringResource> = mapOf(
    "home" to Res.string.nav_home,
    "movies" to Res.string.nav_movies,
    "tv_shows" to Res.string.nav_tv_shows,
    "trends" to Res.string.nav_trends,
    "search" to Res.string.nav_search,
    "collection" to Res.string.nav_my_collection,
    "episodes_notifications" to Res.string.episodes_notifications_title,
    "watch_rooms" to Res.string.nav_watch_rooms,
    "stats" to Res.string.nav_stats
)

@Composable
internal fun isSidebarFocusHighlightEnabled(isTv: Boolean): Boolean {
    val modality = LocalAvalonInputModalityState.current.modality
    return isTv || modality == AvalonInputModality.Keyboard || modality == AvalonInputModality.TvDpad
}

@Composable
fun SidebarMenuItem(
    item: SidebarItem,
    isSelected: Boolean,
    onSelected: (SidebarItem) -> Unit,
    isMainGroup: Boolean,
    isExpanded: Boolean,
    modifier: Modifier = Modifier
) {
    if (item.type == SidebarItemType.DIVIDER) {
        AvalonDivider(modifier = Modifier.padding(vertical = 4.dp), color = AvalonTheme.colors.borderSubtle)
        return
    }

    val icon = sidebarIconMap[item.iconName] ?: if (isMainGroup) Lucide.LayoutGrid else Lucide.List
    val focusManager = LocalFocusManager.current
    val contentFocusRequester = LocalContentFocusRequester.current

    SidebarInteractiveRow(
        modifier = modifier,
        height = if (isMainGroup) 42.dp else 38.dp,
        isSelected = isSelected,
        isExpanded = isExpanded,
        defaultTint = AvalonTheme.colors.textSecondary,
        leadingIndicator = { SidebarSelectionIndicator(isSelected = isSelected, isMainGroup = isMainGroup) },
        icon = { tint ->
            val iconSize = if (isMainGroup) 20.dp else 18.dp
            AvalonIcon(imageVector = icon, contentDescription = null, modifier = Modifier.size(iconSize), tint = tint)
        },
        onClick = {
            onSelected(item)
            if (!focusManager.moveFocus(FocusDirection.Right)) contentFocusRequester.safeRequestFocus()
        }
    ) { tint ->
        SidebarMenuItemText(item = item, isSelected = isSelected, isMainGroup = isMainGroup, tint = tint)
    }
}

@Composable
private fun BoxScope.SidebarSelectionIndicator(isSelected: Boolean, isMainGroup: Boolean) {
    if (!isSelected) return
    Box(
        modifier = Modifier
            .align(Alignment.CenterStart)
            .width(3.dp)
            .height(if (isMainGroup) 20.dp else 18.dp)
            .clip(RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp))
            .background(AvalonTheme.colors.accentPrimary)
    )
}

@Composable
private fun RowScope.SidebarMenuItemText(
    item: SidebarItem,
    isSelected: Boolean,
    isMainGroup: Boolean,
    tint: Color
) {
    AvalonText(
        text = getLocalizedSidebarTitle(item),
        fontSize = if (isMainGroup) 15.sp else 13.sp,
        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
        color = tint,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f, fill = false)
    )
    val count = item.itemsCount
    if (count != null && count > 0) {
        Spacer(modifier = Modifier.width(6.dp))
        AvalonText(
            text = count.toString(),
            fontSize = 12.sp,
            fontWeight = FontWeight.Normal,
            color = AvalonTheme.colors.textMuted
        )
    }
}

@Composable
fun getLocalizedSidebarTitle(item: SidebarItem): String {
    val res = sidebarTitleMap[item.itemId]
    return if (res != null) stringResource(res) else item.title.orEmpty()
}

@Composable
fun SidebarActionItem(
    title: String,
    icon: ImageVector,
    isExpanded: Boolean,
    isFocusable: Boolean,
    onClick: () -> Unit
) {
    val isTv = LocalDeviceTarget.current.isTv
    SidebarInteractiveRow(
        height = 42.dp,
        isSelected = false,
        isExpanded = isExpanded,
        defaultTint = AvalonTheme.colors.textSecondary,
        enabled = !isTv || isFocusable,
        icon = { tint ->
            AvalonIcon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = tint)
        },
        onClick = onClick
    ) { tint ->
        AvalonText(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SidebarCustomListsToggle(
    isListsExpanded: Boolean,
    count: Int,
    isSidebarExpanded: Boolean,
    onClick: () -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (isListsExpanded) CHEVRON_EXPANDED_DEGREES else 0f,
        label = "chevronRotation"
    )
    val label = stringResource(if (isListsExpanded) Res.string.common_collapse else Res.string.common_expand)

    SidebarInteractiveRow(
        height = 36.dp,
        isSelected = false,
        isExpanded = isSidebarExpanded,
        defaultTint = AvalonTheme.colors.textMuted,
        icon = { tint ->
            AvalonIcon(
                imageVector = Lucide.ChevronDown,
                contentDescription = null,
                modifier = Modifier.size(18.dp).rotate(chevronRotation),
                tint = tint
            )
        },
        onClick = onClick
    ) { tint ->
        AvalonText(
            text = if (count > 0) "$label ($count)" else label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SidebarInteractiveRow(
    height: Dp,
    isSelected: Boolean,
    isExpanded: Boolean,
    defaultTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIndicator: @Composable BoxScope.() -> Unit = {},
    icon: @Composable (Color) -> Unit,
    trailingContent: @Composable RowScope.(Color) -> Unit
) {
    val isTv = LocalDeviceTarget.current.isTv
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    var isFocused by remember { mutableStateOf(false) }

    val highlightActive = isSelected || isHovered || (isFocused && isSidebarFocusHighlightEnabled(isTv))
    val contentColor = if (highlightActive) AvalonTheme.colors.textPrimary else defaultTint

    Box(
        modifier = sidebarRowBoxModifier(
            modifier = modifier,
            height = height,
            isSelected = isSelected,
            isHovered = isHovered,
            isTvFocused = isTv && isFocused,
            interactionSource = interactionSource,
            enabled = enabled,
            onFocusChanged = { isFocused = it },
            onClick = onClick
        )
    ) {
        leadingIndicator()
        SidebarInteractiveRowContent(
            isExpanded = isExpanded,
            contentColor = contentColor,
            icon = icon,
            trailingContent = trailingContent
        )
    }
}

@Composable
private fun sidebarRowBoxModifier(
    modifier: Modifier,
    height: Dp,
    isSelected: Boolean,
    isHovered: Boolean,
    isTvFocused: Boolean,
    interactionSource: MutableInteractionSource,
    enabled: Boolean,
    onFocusChanged: (Boolean) -> Unit,
    onClick: () -> Unit
): Modifier {
    val itemShape = AvalonTheme.shapes.control
    val bgColor = when {
        isSelected -> AvalonTheme.colors.bgElevated
        isHovered -> AvalonTheme.colors.stateLayerHover
        else -> Color.Transparent
    }
    val focusBorder = if (isTvFocused) Modifier.border(2.dp, AvalonTheme.colors.borderFocus, itemShape) else Modifier

    return modifier
        .fillMaxWidth()
        .height(height)
        .clip(itemShape)
        .background(bgColor)
        .then(focusBorder)
        .hoverable(interactionSource)
        .pointerHoverIcon(PointerIcon.Hand)
        .onFocusChanged { onFocusChanged(it.isFocused) }
        .clickable(interactionSource = interactionSource, indication = null, enabled = enabled, onClick = onClick)
}

@Composable
private fun SidebarInteractiveRowContent(
    isExpanded: Boolean,
    contentColor: Color,
    icon: @Composable (Color) -> Unit,
    trailingContent: @Composable RowScope.(Color) -> Unit
) {
    Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.width(48.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
            icon(contentColor)
        }
        val textAlpha by animateFloatAsState(targetValue = if (isExpanded) 1f else 0f, label = "sidebarTextAlpha")
        if (isExpanded || textAlpha > MIN_VISIBLE_ALPHA) {
            Row(
                modifier = Modifier.weight(1f).padding(end = 10.dp).alpha(textAlpha),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                trailingContent(contentColor)
            }
        }
    }
}
