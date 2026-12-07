package org.ensodai.avalonmediacard.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.*
import com.composables.icons.lucide.*
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.model.SidebarItem
import org.ensodai.avalonmediacard.contract.model.SidebarItemType
import org.ensodai.avalonmediacard.contract.model.UserRole
import org.ensodai.avalonmediacard.data.selectAndUploadPlugin
import org.ensodai.avalonmediacard.designsystem.components.AvalonDivider
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonPopupAnchorSide
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInputModality
import org.ensodai.avalonmediacard.designsystem.interaction.LocalAvalonInputModalityState
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.navigation.AvalonBackHandler
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AvalonDropdownMenu
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.AvalonDropdownMenuItem
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalContentFocusRequester
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.rememberSideAnchorPopupPositionProvider
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.AvalonTvDrawerItem
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.TvDrawerEffect
import org.jetbrains.compose.resources.stringResource

private val logger = AppLogging.logger("Sidebar")

@Composable
private fun isSidebarFocusHighlightEnabled(isTv: Boolean): Boolean {
    val modality = LocalAvalonInputModalityState.current.modality
    return isTv || modality == AvalonInputModality.Keyboard || modality == AvalonInputModality.TvDpad
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun Sidebar(
    modifier: Modifier = Modifier,
    sidebarItems: List<SidebarItem>,
    selectedItem: SidebarItem?,
    onSelected: (SidebarItem) -> Unit,
    uploadStatus: String,
    onUploadFinished: (success: Boolean, message: String) -> Unit,
    canGoBack: Boolean,
    onBack: () -> Unit,
    onLogout: (() -> Unit)? = null,
    onSettingsClick: (() -> Unit)? = null,
    onIntegrationsClick: (() -> Unit)? = null,
    onAdminClick: (() -> Unit)? = null,
    userRole: UserRole? = null,
    onExpandedChange: (Boolean) -> Unit = {},
) {
    val outlineColor = AvalonTheme.colors.borderSubtle
    var isProfileMenuExpanded by remember { mutableStateOf(false) }
    var isListsExpanded by remember { mutableStateOf(false) }
    val selectedItemFocusRequester = remember { FocusRequester() }

    val mainItems = remember(sidebarItems) {
        sidebarItems.filter { it.group == 0 && it.type != SidebarItemType.DIVIDER }
    }
    val primaryCollections = remember(sidebarItems) {
        sidebarItems.filter { it.group != 0 && !it.itemId.startsWith("custom_list_") && it.group < 2 && it.type != SidebarItemType.DIVIDER }
    }
    val customLists = remember(sidebarItems) {
        sidebarItems.filter { (it.group >= 2 || it.itemId.startsWith("custom_list_")) && it.type != SidebarItemType.DIVIDER }
    }

    LaunchedEffect(selectedItem?.itemId) {
        if (customLists.any { it.itemId == selectedItem?.itemId }) {
            isListsExpanded = true
        }
    }

    val deviceTarget = LocalDeviceTarget.current
    var hasFocus by remember { mutableStateOf(false) }
    var isHovered by remember { mutableStateOf(false) }
    val isExpanded = isHovered || (hasFocus && isSidebarFocusHighlightEnabled(deviceTarget.isTv))

    LaunchedEffect(isExpanded) {
        onExpandedChange(isExpanded)
    }

    val width by animateDpAsState(targetValue = if (isExpanded) 248.dp else 64.dp, label = "sidebarWidth")
    val contentAlpha by animateFloatAsState(targetValue = if (isExpanded) 1f else 0f, label = "contentAlpha")

    val focusManager = LocalFocusManager.current
    val contentFocusRequester = LocalContentFocusRequester.current
    AvalonBackHandler(enabled = isExpanded) {
        val moved = focusManager.moveFocus(FocusDirection.Right)
        if (!moved) {
            runCatching { contentFocusRequester.requestFocus() }
        }
        isHovered = false
    }

    Column(
        modifier = modifier
            .width(width)
            .fillMaxHeight()
            .background(AvalonTheme.colors.bgSidebar)
            .onFocusChanged {
                hasFocus = it.hasFocus
                if (it.hasFocus) {
                    logger.d { "[FOCUS_DEBUG] Sidebar GOT FOCUS! (isFocused=${it.isFocused})" }
                } else {
                    logger.d { "[FOCUS_DEBUG] Sidebar LOST FOCUS!" }
                }
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        when (event.type) {
                            PointerEventType.Enter -> isHovered = true
                            PointerEventType.Exit -> isHovered = false
                        }
                    }
                }
            }
            .drawBehind {
                val strokeWidth = 1.dp.toPx()
                drawLine(
                    color = outlineColor,
                    start = Offset(size.width - strokeWidth / 2, 0f),
                    end = Offset(size.width - strokeWidth / 2, size.height),
                    strokeWidth = strokeWidth
                )
            }
            .padding(horizontal = 8.dp, vertical = 12.dp)
    ) {
        // Scrollable Menu
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .focusRestorer(selectedItemFocusRequester),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item {
                Box {
                    SidebarActionItem(
                        title = stringResource(Res.string.nav_profile),
                        icon = Lucide.User,
                        isExpanded = isExpanded,
                        isFocusable = isExpanded || selectedItem == null,
                        onClick = { isProfileMenuExpanded = true }
                    )

                    val deviceTarget = LocalDeviceTarget.current

                    if (!deviceTarget.isTv) {
                        val positionProvider = rememberSideAnchorPopupPositionProvider(preferredSide = AvalonPopupAnchorSide.RIGHT)
                        AvalonDropdownMenu(
                            expanded = isProfileMenuExpanded,
                            onDismissRequest = { isProfileMenuExpanded = false },
                            popupPositionProvider = positionProvider,
                            width = 250.dp
                        ) {
                            AvalonDropdownMenuItem(
                                text = stringResource(Res.string.nav_settings),
                                icon = Lucide.Settings,
                                onClick = {
                                    isProfileMenuExpanded = false
                                    onSettingsClick?.invoke()
                                    focusManager.moveFocus(FocusDirection.Right)
                                }
                            )
                            AvalonDropdownMenuItem(
                                text = stringResource(Res.string.nav_external_integrations),
                                icon = Lucide.Wrench,
                                onClick = {
                                    isProfileMenuExpanded = false
                                    onIntegrationsClick?.invoke()
                                    focusManager.moveFocus(FocusDirection.Right)
                                }
                            )
                            if (userRole == org.ensodai.avalonmediacard.contract.model.UserRole.ADMIN) {
                                AvalonDropdownMenuItem(
                                    text = stringResource(Res.string.nav_admin_panel),
                                    icon = Lucide.Shield,
                                    onClick = {
                                        isProfileMenuExpanded = false
                                        onAdminClick?.invoke()
                                        focusManager.moveFocus(FocusDirection.Right)
                                    }
                                )
                            }
                            AvalonDropdownMenuItem(
                                text = stringResource(Res.string.nav_upload_plugin),
                                icon = Lucide.Plus,
                                onClick = {
                                    isProfileMenuExpanded = false
                                    selectAndUploadPlugin { success, message ->
                                        onUploadFinished(success, message)
                                    }
                                }
                            )
                            AvalonDropdownMenuItem(
                                text = stringResource(Res.string.nav_logout),
                                icon = Lucide.LogOut,
                                textColor = Color(0xFFDC2626),
                                iconColor = Color(0xFFDC2626),
                                onClick = {
                                    isProfileMenuExpanded = false
                                    onLogout?.invoke()
                                }
                            )
                        }
                    } else {
                        if (isProfileMenuExpanded) {
                            TvDrawerEffect(
                                title = stringResource(Res.string.nav_profile),
                                icon = Lucide.User,
                                onDismiss = { isProfileMenuExpanded = false }
                            ) {
                                LazyColumn(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(bottom = 24.dp)
                                ) {
                                    item {
                                        AvalonTvDrawerItem(
                                            title = stringResource(Res.string.nav_settings),
                                            icon = Lucide.Settings,
                                            onClick = {
                                                isProfileMenuExpanded = false
                                                onSettingsClick?.invoke()
                                                focusManager.moveFocus(FocusDirection.Right)
                                            }
                                        )
                                    }
                                    item {
                                        AvalonTvDrawerItem(
                                            title = stringResource(Res.string.nav_external_integrations),
                                            icon = Lucide.Wrench,
                                            onClick = {
                                                isProfileMenuExpanded = false
                                                onIntegrationsClick?.invoke()
                                                focusManager.moveFocus(FocusDirection.Right)
                                            }
                                        )
                                    }
                                    if (userRole == UserRole.ADMIN) {
                                        item {
                                            AvalonTvDrawerItem(
                                                title = stringResource(Res.string.nav_admin_panel),
                                                icon = Lucide.Shield,
                                                onClick = {
                                                    isProfileMenuExpanded = false
                                                    onAdminClick?.invoke()
                                                    focusManager.moveFocus(FocusDirection.Right)
                                                }
                                            )
                                        }
                                    }
                                    item {
                                        AvalonTvDrawerItem(
                                            title = stringResource(Res.string.nav_upload_plugin),
                                            icon = Lucide.Plus,
                                            onClick = {
                                                isProfileMenuExpanded = false
                                                selectAndUploadPlugin { success, message ->
                                                    onUploadFinished(success, message)
                                                }
                                            }
                                        )
                                    }
                                    if (onLogout != null) {
                                        item {
                                            AvalonTvDrawerItem(
                                                title = stringResource(Res.string.nav_logout),
                                                icon = Lucide.LogOut,
                                                onClick = {
                                                    isProfileMenuExpanded = false
                                                    onLogout.invoke()
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            
            item {
                Spacer(modifier = Modifier.height(8.dp))
            }

            items(mainItems, key = { it.itemId }) { item ->
                val isSelected = selectedItem?.itemId == item.itemId
                SidebarMenuItem(
                    item = item,
                    isSelected = isSelected,
                    onSelected = onSelected,
                    isMainGroup = true,
                    isExpanded = isExpanded,
                    modifier = if (isSelected) Modifier.focusRequester(selectedItemFocusRequester) else Modifier
                )
            }

            if (primaryCollections.isNotEmpty() || customLists.isNotEmpty()) {
                item {
                    AvalonDivider(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                        color = AvalonTheme.colors.borderSubtle
                    )
                }
            }

            if (primaryCollections.isNotEmpty()) {
                items(primaryCollections, key = { it.itemId }) { item ->
                    val isSelected = selectedItem?.itemId == item.itemId
                    SidebarMenuItem(
                        item = item,
                        isSelected = isSelected,
                        onSelected = onSelected,
                        isMainGroup = false,
                        isExpanded = isExpanded,
                        modifier = if (isSelected) Modifier.focusRequester(selectedItemFocusRequester) else Modifier
                    )
                }
            }

            if (customLists.isNotEmpty()) {
                item {
                    SidebarCustomListsToggle(
                        isListsExpanded = isListsExpanded,
                        count = customLists.size,
                        isSidebarExpanded = isExpanded,
                        onClick = { isListsExpanded = !isListsExpanded }
                    )
                }

                item {
                    AnimatedVisibility(
                        visible = isListsExpanded,
                        enter = expandVertically(animationSpec = tween(200)) + fadeIn(animationSpec = tween(150)),
                        exit = shrinkVertically(animationSpec = tween(200)) + fadeOut(animationSpec = tween(150))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            customLists.forEach { item ->
                                val isSelected = selectedItem?.itemId == item.itemId
                                SidebarMenuItem(
                                    item = item,
                                    isSelected = isSelected,
                                    onSelected = onSelected,
                                    isMainGroup = false,
                                    isExpanded = isExpanded,
                                    modifier = if (isSelected) Modifier.focusRequester(selectedItemFocusRequester) else Modifier
                                )
                            }
                        }
                    }
                }
            }
        }

        // Upload status
        if (uploadStatus.isNotEmpty()) {
            Column {
                Spacer(modifier = Modifier.height(8.dp))
                AvalonText(
                    text = uploadStatus,
                    fontSize = 12.sp,
                    color = if (uploadStatus.contains("Error", ignoreCase = true) || uploadStatus.contains("Ошибка", ignoreCase = true)) AvalonTheme.colors.statusDanger
                    else AvalonTheme.colors.accentPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp).alpha(contentAlpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

    }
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
        AvalonDivider(
            modifier = Modifier.padding(vertical = 4.dp),
            color = AvalonTheme.colors.borderSubtle
        )
        return
    }

    val icon = when (item.iconName) {
        "home" -> Lucide.House
        "movie" -> Lucide.Clapperboard
        "tv" -> Lucide.Tv
        "flame" -> Lucide.Flame
        "folder" -> Lucide.Folder
        "list" -> Lucide.List
        "plus" -> Lucide.Plus
        "settings" -> Lucide.Settings
        "heart" -> Lucide.Heart
        "eye" -> Lucide.Eye
        "star" -> Lucide.Star
        "user" -> Lucide.User
        "LibraryBooks" -> Lucide.Folder
        "search" -> Lucide.Search
        "bell" -> Lucide.Bell
        "users" -> Lucide.Users
        "stats", "chart" -> Lucide.ChartColumn
        else -> if (isMainGroup) Lucide.LayoutGrid else Lucide.List
    }

    val isTv = LocalDeviceTarget.current.isTv
    val isFocusHighlightEnabled = isSidebarFocusHighlightEnabled(isTv)
    val focusManager = LocalFocusManager.current
    val contentFocusRequester = LocalContentFocusRequester.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    var isFocused by remember { mutableStateOf(false) }

    val contentColor = when {
        isSelected -> AvalonTheme.colors.textPrimary
        isHovered || (isFocused && isFocusHighlightEnabled) -> AvalonTheme.colors.textPrimary
        else -> AvalonTheme.colors.textSecondary
    }

    val height = if (isMainGroup) 42.dp else 38.dp
    val iconSize = if (isMainGroup) 20.dp else 18.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    isSelected -> AvalonTheme.colors.bgElevated
                    isHovered -> AvalonTheme.colors.stateLayerHover
                    else -> Color.Transparent
                }
            )
            .then(
                if (isTv && isFocused) Modifier.border(2.dp, AvalonTheme.colors.borderFocus, RoundedCornerShape(8.dp))
                else Modifier
            )
            .hoverable(interactionSource)
            .pointerHoverIcon(PointerIcon.Hand)
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { 
                    onSelected(item)
                    val moved = focusManager.moveFocus(FocusDirection.Right)
                    if (!moved) {
                        runCatching { contentFocusRequester.requestFocus() }
                    }
                }
            )
    ) {
        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(3.dp)
                    .height(if (isMainGroup) 20.dp else 18.dp)
                    .clip(RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp))
                    .background(AvalonTheme.colors.accentPrimary)
            )
        }

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(48.dp)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                AvalonIcon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(iconSize),
                    tint = contentColor
                )
            }

            val textAlpha by animateFloatAsState(targetValue = if (isExpanded) 1f else 0f, label = "textAlpha")
            if (isExpanded || textAlpha > 0.01f) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp)
                        .alpha(textAlpha),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val displayTitle = getLocalizedSidebarTitle(item)
                    AvalonText(
                        text = displayTitle,
                        fontSize = if (isMainGroup) 15.sp else 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = contentColor,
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
            }
        }
    }
}

@Composable
fun getLocalizedSidebarTitle(item: SidebarItem): String {
    return when (item.itemId) {
        "home" -> stringResource(Res.string.nav_home)
        "movies" -> stringResource(Res.string.nav_movies)
        "tv_shows" -> stringResource(Res.string.nav_tv_shows)
        "trends" -> stringResource(Res.string.nav_trends)
        "search" -> stringResource(Res.string.nav_search)
        "collection" -> stringResource(Res.string.nav_my_collection)
        "episodes_notifications" -> stringResource(Res.string.episodes_notifications_title)
        "watch_rooms" -> stringResource(Res.string.nav_watch_rooms)
        "stats" -> stringResource(Res.string.nav_stats)
        else -> item.title ?: ""
    }
}

@Composable
fun SidebarActionItem(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isExpanded: Boolean,
    isFocusable: Boolean,
    onClick: () -> Unit
) {
    val isTv = LocalDeviceTarget.current.isTv
    val isFocusHighlightEnabled = isSidebarFocusHighlightEnabled(isTv)
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    var isFocused by remember { mutableStateOf(false) }

    val contentColor = if (isHovered || (isFocused && isFocusHighlightEnabled)) AvalonTheme.colors.textPrimary else AvalonTheme.colors.textSecondary

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (isHovered) AvalonTheme.colors.stateLayerHover else Color.Transparent
            )
            .then(
                if (isTv && isFocused) Modifier.border(2.dp, AvalonTheme.colors.borderFocus, RoundedCornerShape(8.dp))
                else Modifier
            )
            .hoverable(interactionSource)
            .pointerHoverIcon(PointerIcon.Hand)
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = !isTv || isFocusable,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(48.dp)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                AvalonIcon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = contentColor
                )
            }

            val textAlpha by animateFloatAsState(targetValue = if (isExpanded) 1f else 0f, label = "profileTextAlpha")
            if (isExpanded || textAlpha > 0.01f) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp)
                        .alpha(textAlpha),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AvalonText(
                        text = title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun SidebarCustomListsToggle(
    isListsExpanded: Boolean,
    count: Int,
    isSidebarExpanded: Boolean,
    onClick: () -> Unit
) {
    val isTv = LocalDeviceTarget.current.isTv
    val isFocusHighlightEnabled = isSidebarFocusHighlightEnabled(isTv)
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    var isFocused by remember { mutableStateOf(false) }

    val chevronRotation by animateFloatAsState(
        targetValue = if (isListsExpanded) 180f else 0f,
        label = "chevronRotation"
    )

    val contentColor = if (isHovered || (isFocused && isFocusHighlightEnabled)) AvalonTheme.colors.textPrimary else AvalonTheme.colors.textMuted

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (isHovered) AvalonTheme.colors.stateLayerHover else Color.Transparent
            )
            .then(
                if (isTv && isFocused) Modifier.border(2.dp, AvalonTheme.colors.borderFocus, RoundedCornerShape(8.dp))
                else Modifier
            )
            .hoverable(interactionSource)
            .pointerHoverIcon(PointerIcon.Hand)
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(48.dp)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                AvalonIcon(
                    imageVector = Lucide.ChevronDown,
                    contentDescription = null,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(chevronRotation),
                    tint = contentColor
                )
            }

            val textAlpha by animateFloatAsState(
                targetValue = if (isSidebarExpanded) 1f else 0f,
                label = "toggleTextAlpha"
            )
            if (isSidebarExpanded || textAlpha > 0.01f) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp)
                        .alpha(textAlpha),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val label = if (isListsExpanded) {
                        stringResource(Res.string.common_collapse)
                    } else {
                        stringResource(Res.string.common_expand)
                    }
                    AvalonText(
                        text = if (count > 0) "$label ($count)" else label,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
