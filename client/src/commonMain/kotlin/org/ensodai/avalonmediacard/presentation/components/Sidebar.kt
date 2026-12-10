package org.ensodai.avalonmediacard.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.model.SidebarItem
import org.ensodai.avalonmediacard.contract.model.SidebarItemType
import org.ensodai.avalonmediacard.contract.model.UserRole
import org.ensodai.avalonmediacard.designsystem.components.AvalonDivider
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.safeRequestFocus
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.navigation.AvalonBackHandler
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalContentFocusRequester
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget

private val logger = AppLogging.logger("Sidebar")
private const val CUSTOM_LIST_PREFIX = "custom_list_"
private const val CUSTOM_LIST_GROUP = 2
private const val EXPAND_ANIMATION_MS = 200
private const val FADE_ANIMATION_MS = 150

private data class PartitionedSidebarItems(
    val mainItems: List<SidebarItem>,
    val primaryCollections: List<SidebarItem>,
    val customLists: List<SidebarItem>
)

private fun partitionSidebarItems(sidebarItems: List<SidebarItem>): PartitionedSidebarItems {
    val visibleItems = sidebarItems.filter { it.type != SidebarItemType.DIVIDER }
    val customPredicate: (SidebarItem) -> Boolean = {
        it.group >= CUSTOM_LIST_GROUP || it.itemId.startsWith(CUSTOM_LIST_PREFIX)
    }
    return PartitionedSidebarItems(
        mainItems = visibleItems.filter { it.group == 0 },
        primaryCollections = visibleItems.filter { it.group != 0 && !customPredicate(it) },
        customLists = visibleItems.filter(customPredicate)
    )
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
    var isProfileMenuExpanded by remember { mutableStateOf(false) }
    var isListsExpanded by remember { mutableStateOf(false) }
    val selectedItemFocusRequester = remember { FocusRequester() }
    val partitioned = remember(sidebarItems) { partitionSidebarItems(sidebarItems) }

    LaunchedEffect(selectedItem?.itemId, partitioned.customLists) {
        if (partitioned.customLists.any { it.itemId == selectedItem?.itemId }) isListsExpanded = true
    }

    val isTv = LocalDeviceTarget.current.isTv
    var hasFocus by remember { mutableStateOf(false) }
    var isHovered by remember { mutableStateOf(false) }
    val isExpanded = isHovered || (hasFocus && isSidebarFocusHighlightEnabled(isTv))
    LaunchedEffect(isExpanded) { onExpandedChange(isExpanded) }

    val width by animateDpAsState(targetValue = if (isExpanded) 248.dp else 64.dp, label = "sidebarWidth")
    val contentAlpha by animateFloatAsState(targetValue = if (isExpanded) 1f else 0f, label = "contentAlpha")
    val focusManager = LocalFocusManager.current
    val contentFocusRequester = LocalContentFocusRequester.current

    AvalonBackHandler(enabled = isExpanded) {
        if (!focusManager.moveFocus(FocusDirection.Right)) contentFocusRequester.safeRequestFocus()
        isHovered = false
    }

    SidebarSurfaceColumn(
        modifier = modifier.width(width),
        onFocusChange = { focused ->
            hasFocus = focused
            val stateLabel = if (focused) "GOT FOCUS" else "LOST FOCUS"
            logger.d { "[FOCUS_DEBUG] Sidebar $stateLabel!" }
        },
        onHoverChange = { isHovered = it }
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().focusRestorer(selectedItemFocusRequester),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item {
                SidebarProfileSection(
                    isExpanded = isExpanded,
                    isFocusable = isExpanded || selectedItem == null,
                    isMenuExpanded = isProfileMenuExpanded,
                    onMenuExpandedChange = { isProfileMenuExpanded = it },
                    userRole = userRole,
                    focusManager = focusManager,
                    onSettingsClick = onSettingsClick,
                    onIntegrationsClick = onIntegrationsClick,
                    onAdminClick = onAdminClick,
                    onUploadFinished = onUploadFinished,
                    onLogout = onLogout
                )
            }
            item { Spacer(modifier = Modifier.height(8.dp)) }
            sidebarNavigationSections(
                partitioned = partitioned,
                selectedItem = selectedItem,
                isExpanded = isExpanded,
                isListsExpanded = isListsExpanded,
                selectedItemFocusRequester = selectedItemFocusRequester,
                onToggleLists = { isListsExpanded = !isListsExpanded },
                onSelected = onSelected
            )
        }
        if (uploadStatus.isNotEmpty()) {
            SidebarUploadStatusBanner(uploadStatus = uploadStatus, contentAlpha = contentAlpha)
        }
    }
}

@Composable
private fun SidebarSurfaceColumn(
    modifier: Modifier,
    onFocusChange: (Boolean) -> Unit,
    onHoverChange: (Boolean) -> Unit,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    val outlineColor = AvalonTheme.colors.borderSubtle
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(AvalonTheme.colors.bgSidebar)
            .onFocusChanged { onFocusChange(it.hasFocus) }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        when (awaitPointerEvent().type) {
                            PointerEventType.Enter -> onHoverChange(true)
                            PointerEventType.Exit -> onHoverChange(false)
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
            .padding(horizontal = 8.dp, vertical = 12.dp),
        content = content
    )
}

private fun LazyListScope.sidebarNavigationSections(
    partitioned: PartitionedSidebarItems,
    selectedItem: SidebarItem?,
    isExpanded: Boolean,
    isListsExpanded: Boolean,
    selectedItemFocusRequester: FocusRequester,
    onToggleLists: () -> Unit,
    onSelected: (SidebarItem) -> Unit
) {
    sidebarItemsGroup(
        itemsList = partitioned.mainItems,
        selectedItem = selectedItem,
        isMainGroup = true,
        isExpanded = isExpanded,
        selectedItemFocusRequester = selectedItemFocusRequester,
        onSelected = onSelected
    )

    if (partitioned.primaryCollections.isNotEmpty() || partitioned.customLists.isNotEmpty()) {
        item { AvalonDivider(Modifier.padding(horizontal = 4.dp, vertical = 6.dp), AvalonTheme.colors.borderSubtle) }
    }

    sidebarItemsGroup(
        partitioned.primaryCollections,
        selectedItem,
        isMainGroup = false,
        isExpanded,
        selectedItemFocusRequester,
        onSelected
    )

    if (partitioned.customLists.isNotEmpty()) {
        item {
            SidebarCustomListsToggle(isListsExpanded, partitioned.customLists.size, isExpanded, onClick = onToggleLists)
        }
        item {
            CustomListsDrawer(
                visible = isListsExpanded,
                customLists = partitioned.customLists,
                selectedItem = selectedItem,
                isExpanded = isExpanded,
                selectedItemFocusRequester = selectedItemFocusRequester,
                onSelected = onSelected
            )
        }
    }
}

private fun LazyListScope.sidebarItemsGroup(
    itemsList: List<SidebarItem>,
    selectedItem: SidebarItem?,
    isMainGroup: Boolean,
    isExpanded: Boolean,
    selectedItemFocusRequester: FocusRequester,
    onSelected: (SidebarItem) -> Unit
) {
    items(itemsList, key = { it.itemId }) { item ->
        val isSelected = selectedItem?.itemId == item.itemId
        SidebarMenuItem(
            item = item,
            isSelected = isSelected,
            onSelected = onSelected,
            isMainGroup = isMainGroup,
            isExpanded = isExpanded,
            modifier = if (isSelected) Modifier.focusRequester(selectedItemFocusRequester) else Modifier
        )
    }
}

@Composable
private fun CustomListsDrawer(
    visible: Boolean,
    customLists: List<SidebarItem>,
    selectedItem: SidebarItem?,
    isExpanded: Boolean,
    selectedItemFocusRequester: FocusRequester,
    onSelected: (SidebarItem) -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(EXPAND_ANIMATION_MS)) + fadeIn(tween(FADE_ANIMATION_MS)),
        exit = shrinkVertically(tween(EXPAND_ANIMATION_MS)) + fadeOut(tween(FADE_ANIMATION_MS))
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

@Composable
private fun SidebarUploadStatusBanner(
    uploadStatus: String,
    contentAlpha: Float
) {
    val isError = uploadStatus.contains("Error", ignoreCase = true) ||
        uploadStatus.contains("Ошибка", ignoreCase = true)
    Column {
        Spacer(modifier = Modifier.height(8.dp))
        AvalonText(
            text = uploadStatus,
            fontSize = 12.sp,
            color = if (isError) AvalonTheme.colors.statusDanger else AvalonTheme.colors.accentPrimary,
            modifier = Modifier.padding(horizontal = 12.dp).alpha(contentAlpha),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
