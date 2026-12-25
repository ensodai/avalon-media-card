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
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.focus.FocusManager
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
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.integrations_error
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
import org.jetbrains.compose.resources.stringResource

private val logger = AppLogging.logger("Sidebar")
private const val CUSTOM_LIST_PREFIX = "custom_list_"
private const val CUSTOM_LIST_GROUP = 2
private const val EXPAND_ANIMATION_MS = 200
private const val FADE_ANIMATION_MS = 150
private const val EXPANDED_SURFACE_ALPHA = 0.94f
private const val EXPANDED_WIDTH_DP = 248
private const val COLLAPSED_WIDTH_DP = 64
private const val ITEM_SPACING_DP = 4
private const val PROFILE_BOTTOM_SPACER_DP = 8
private const val SIDEBAR_PADDING_H_DP = 8
private const val SIDEBAR_PADDING_V_DP = 12
private const val DIVIDER_PADDING_H_DP = 4
private const val DIVIDER_PADDING_V_DP = 6
private const val STATUS_PADDING_H_DP = 12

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

@Suppress("LongParameterList", "UnusedParameter")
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
    val partitioned = remember(sidebarItems) { partitionSidebarItems(sidebarItems) }
    val isTv = LocalDeviceTarget.current.isTv
    var hasFocus by remember { mutableStateOf(false) }
    var isHovered by remember { mutableStateOf(false) }
    val isExpanded = isHovered || (hasFocus && isSidebarFocusHighlightEnabled(isTv))
    val width by animateDpAsState(
        targetValue = if (isExpanded) EXPANDED_WIDTH_DP.dp else COLLAPSED_WIDTH_DP.dp,
        label = "sidebarWidth"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0f,
        label = "contentAlpha"
    )
    val focusManager = LocalFocusManager.current

    SidebarExpansionEffects(isExpanded = isExpanded, onExpandedChange = onExpandedChange) {
        isHovered = false
    }

    SidebarSurfaceColumn(
        modifier = modifier.width(width),
        isExpanded = isExpanded,
        onFocusChange = { focused ->
            hasFocus = focused
            logger.d { "[FOCUS_DEBUG] Sidebar ${if (focused) "GOT FOCUS" else "LOST FOCUS"}!" }
        },
        onHoverChange = { isHovered = it }
    ) {
        SidebarBodyContent(
            partitioned, selectedItem, isExpanded, uploadStatus, contentAlpha, userRole, focusManager,
            onSelected, onSettingsClick, onIntegrationsClick, onAdminClick, onUploadFinished, onLogout
        )
    }
}

@Composable
private fun SidebarExpansionEffects(
    isExpanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onCollapseHover: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val contentFocusRequester = LocalContentFocusRequester.current
    LaunchedEffect(isExpanded) { onExpandedChange(isExpanded) }
    AvalonBackHandler(enabled = isExpanded) {
        if (!focusManager.moveFocus(FocusDirection.Right)) { contentFocusRequester.safeRequestFocus().let { } }
        onCollapseHover()
    }
}

@Suppress("LongParameterList")
@Composable
private fun ColumnScope.SidebarBodyContent(
    partitioned: PartitionedSidebarItems,
    selectedItem: SidebarItem?,
    isExpanded: Boolean,
    uploadStatus: String,
    contentAlpha: Float,
    userRole: UserRole?,
    focusManager: FocusManager,
    onSelected: (SidebarItem) -> Unit,
    onSettingsClick: (() -> Unit)?,
    onIntegrationsClick: (() -> Unit)?,
    onAdminClick: (() -> Unit)?,
    onUploadFinished: (success: Boolean, message: String) -> Unit,
    onLogout: (() -> Unit)?
) {
    var isProfileMenuExpanded by remember { mutableStateOf(false) }
    var isListsExpanded by remember { mutableStateOf(false) }
    val isTv = LocalDeviceTarget.current.isTv
    val selectedItemFocusRequester = remember { FocusRequester() }
    val tvFocusRestorerModifier = if (isTv) Modifier.focusRestorer(selectedItemFocusRequester) else Modifier

    LaunchedEffect(selectedItem?.itemId, partitioned.customLists) {
        if (partitioned.customLists.any { it.itemId == selectedItem?.itemId }) isListsExpanded = true
    }

    LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth().then(tvFocusRestorerModifier),
        verticalArrangement = Arrangement.spacedBy(ITEM_SPACING_DP.dp)
    ) {
        item {
            SidebarProfileSection(
                isExpanded, isFocusable = isExpanded || selectedItem == null, isProfileMenuExpanded,
                onMenuExpandedChange = { isProfileMenuExpanded = it }, userRole, focusManager,
                onSettingsClick, onIntegrationsClick, onAdminClick, onUploadFinished, onLogout
            )
        }
        item { Spacer(modifier = Modifier.height(PROFILE_BOTTOM_SPACER_DP.dp)) }
        sidebarNavigationSections(
            partitioned,
            selectedItem,
            isExpanded,
            isListsExpanded,
            if (isTv) selectedItemFocusRequester else null,
            onToggleLists = { isListsExpanded = !isListsExpanded },
            onSelected = onSelected
        )
    }
    if (uploadStatus.isNotEmpty()) {
        SidebarUploadStatusBanner(uploadStatus = uploadStatus, contentAlpha = contentAlpha)
    }
}

@Composable
private fun SidebarSurfaceColumn(
    modifier: Modifier,
    isExpanded: Boolean,
    onFocusChange: (Boolean) -> Unit,
    onHoverChange: (Boolean) -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val surfaceAlpha by animateFloatAsState(
        targetValue = if (isExpanded) EXPANDED_SURFACE_ALPHA else 0f,
        animationSpec = tween(FADE_ANIMATION_MS),
        label = "sidebarSurfaceAlpha"
    )
    val borderAlpha by animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0f,
        animationSpec = tween(FADE_ANIMATION_MS),
        label = "sidebarBorderAlpha"
    )
    val outlineColor = AvalonTheme.colors.borderSubtle.copy(alpha = borderAlpha)
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(AvalonTheme.colors.bgSidebar.copy(alpha = surfaceAlpha))
            .onFocusChanged { onFocusChange(it.hasFocus) }
            .sidebarHoverPointer(onHoverChange)
            .sidebarRightDivider(outlineColor = outlineColor, visible = borderAlpha > 0f)
            .padding(horizontal = SIDEBAR_PADDING_H_DP.dp, vertical = SIDEBAR_PADDING_V_DP.dp),
        content = content
    )
}

private fun Modifier.sidebarHoverPointer(onHoverChange: (Boolean) -> Unit): Modifier =
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                when (awaitPointerEvent().type) {
                    PointerEventType.Enter -> onHoverChange(true)
                    PointerEventType.Exit -> onHoverChange(false)
                }
            }
        }
    }

private fun Modifier.sidebarRightDivider(outlineColor: androidx.compose.ui.graphics.Color, visible: Boolean): Modifier =
    drawBehind {
        if (!visible) return@drawBehind
        val strokeWidth = 1.dp.toPx()
        drawLine(
            color = outlineColor,
            start = Offset(size.width - strokeWidth / 2, 0f),
            end = Offset(size.width - strokeWidth / 2, size.height),
            strokeWidth = strokeWidth
        )
    }

@Suppress("LongParameterList")
private fun LazyListScope.sidebarNavigationSections(
    partitioned: PartitionedSidebarItems,
    selectedItem: SidebarItem?,
    isExpanded: Boolean,
    isListsExpanded: Boolean,
    selectedItemFocusRequester: FocusRequester?,
    onToggleLists: () -> Unit,
    onSelected: (SidebarItem) -> Unit
) {
    sidebarItemsGroup(
        partitioned.mainItems, selectedItem, isMainGroup = true, isExpanded, selectedItemFocusRequester, onSelected
    )
    if (partitioned.primaryCollections.isNotEmpty() || partitioned.customLists.isNotEmpty()) {
        item {
            AvalonDivider(
                Modifier.padding(horizontal = DIVIDER_PADDING_H_DP.dp, vertical = DIVIDER_PADDING_V_DP.dp),
                AvalonTheme.colors.borderSubtle
            )
        }
    }
    sidebarItemsGroup(
        partitioned.primaryCollections, selectedItem, isMainGroup = false, isExpanded,
        selectedItemFocusRequester, onSelected
    )
    if (partitioned.customLists.isNotEmpty()) {
        item {
            SidebarCustomListsToggle(isListsExpanded, partitioned.customLists.size, isExpanded, onClick = onToggleLists)
        }
        item {
            CustomListsDrawer(
                isListsExpanded, partitioned.customLists, selectedItem, isExpanded,
                selectedItemFocusRequester, onSelected
            )
        }
    }
}

@Suppress("LongParameterList")
private fun LazyListScope.sidebarItemsGroup(
    itemsList: List<SidebarItem>,
    selectedItem: SidebarItem?,
    isMainGroup: Boolean,
    isExpanded: Boolean,
    selectedItemFocusRequester: FocusRequester?,
    onSelected: (SidebarItem) -> Unit
) {
    items(itemsList, key = { it.itemId }) { item ->
        val isSelected = selectedItem?.itemId == item.itemId
        val itemFocusModifier = if (isSelected && selectedItemFocusRequester != null) {
            Modifier.focusRequester(selectedItemFocusRequester)
        } else {
            Modifier
        }
        SidebarMenuItem(
            item = item,
            isSelected = isSelected,
            onSelected = onSelected,
            isMainGroup = isMainGroup,
            isExpanded = isExpanded,
            modifier = itemFocusModifier
        )
    }
}

@Composable
private fun CustomListsDrawer(
    visible: Boolean,
    customLists: List<SidebarItem>,
    selectedItem: SidebarItem?,
    isExpanded: Boolean,
    selectedItemFocusRequester: FocusRequester?,
    onSelected: (SidebarItem) -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(EXPAND_ANIMATION_MS)) + fadeIn(tween(FADE_ANIMATION_MS)),
        exit = shrinkVertically(tween(EXPAND_ANIMATION_MS)) + fadeOut(tween(FADE_ANIMATION_MS))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(ITEM_SPACING_DP.dp)
        ) {
            customLists.forEach { item ->
                val isSelected = selectedItem?.itemId == item.itemId
                val itemFocusModifier = if (isSelected && selectedItemFocusRequester != null) {
                    Modifier.focusRequester(selectedItemFocusRequester)
                } else {
                    Modifier
                }
                SidebarMenuItem(
                    item = item,
                    isSelected = isSelected,
                    onSelected = onSelected,
                    isMainGroup = false,
                    isExpanded = isExpanded,
                    modifier = itemFocusModifier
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
    val localizedError = stringResource(Res.string.integrations_error)
    val isError = uploadStatus.contains("Error", ignoreCase = true) ||
        uploadStatus.contains(localizedError, ignoreCase = true)
    Column {
        Spacer(modifier = Modifier.height(PROFILE_BOTTOM_SPACER_DP.dp))
        AvalonText(
            text = uploadStatus,
            style = AvalonTheme.typography.microCaption,
            color = if (isError) AvalonTheme.colors.statusDanger else AvalonTheme.colors.accentPrimary,
            modifier = Modifier.padding(horizontal = STATUS_PADDING_H_DP.dp).alpha(contentAlpha),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
