package org.ensodai.avalonmediacard.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.savedstate.serialization.SavedStateConfiguration
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.plugins_empty_desc
import avalonmediacard.client.generated.resources.plugins_empty_title
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.model.SidebarItem
import org.ensodai.avalonmediacard.contract.model.SidebarItemType
import org.ensodai.avalonmediacard.contract.model.UserRole
import org.ensodai.avalonmediacard.contract.rpc.ActionRpcService
import org.ensodai.avalonmediacard.contract.rpc.AuthRpcService
import org.ensodai.avalonmediacard.contract.rpc.SduiRpcService
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.data.TokenStorage
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.domain.repository.WatchPartyRepository
import org.ensodai.avalonmediacard.presentation.navigation.AvalonNavController
import org.ensodai.avalonmediacard.presentation.navigation.ScreenKey
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalContentFocusRequester
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalRootOverlay
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.TvFocusManagerProvider
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.focusDomain
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.AvalonTvRightDrawerHost
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.LocalTvDrawerState
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.TvDrawerNavigator
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

internal const val WATCH_ROOMS_TAB_ID = "watch_rooms"
internal const val AI_RECOMMENDATIONS_TAB_ID = "ai_recommendations"
private const val FALLBACK_WATCH_ROOMS_ORDER = 100
private const val FALLBACK_AI_REC_ORDER = 95
private const val CONTENT_START_PADDING_DP = 88
private const val CONTENT_TOP_PADDING_DP = 8
private const val CONTENT_END_PADDING_DP = 24
private const val EMPTY_TITLE_SIZE_SP = 20
private const val EMPTY_DESC_SIZE_SP = 14
private const val EMPTY_SPACER_HEIGHT_DP = 8
private val logger = AppLogging.logger("MainAppContent")

@Suppress("LongParameterList")
@Composable
fun MainAppContent(
    sidebarItems: List<SidebarItem>,
    tokenStorage: TokenStorage,
    sduiRpcService: SduiRpcService,
    actionRpcService: ActionRpcService,
    dialogManager: DialogManager,
    configuration: SavedStateConfiguration,
    uploadStatus: String,
    onUploadStatusChange: (String) -> Unit,
    userRole: UserRole? = null,
    scope: CoroutineScope
) {
    val activeTabState = remember { mutableStateOf<RootTab?>(null) }
    val rootOverlayState = remember { mutableStateOf<(@Composable () -> Unit)?>(null) }
    LaunchedEffect(sidebarItems) {
        if (activeTabState.value == null && sidebarItems.isNotEmpty()) {
            activeTabState.value = RootTab.Plugin(sidebarItems.first())
        }
    }

    val authRpcService = koinInject<AuthRpcService>()
    val watchPartyRepository = koinInject<WatchPartyRepository>()
    val userRooms by watchPartyRepository.userRoomsFlow.collectAsState()
    val userRoomsCount = userRooms.size.takeIf { it > 0 }
    LaunchedEffect(Unit) { refreshIntegrationsStatus(authRpcService) }

    val currentSidebarItems by rememberUpdatedState(sidebarItems)
    val allSidebarItems by remember(currentSidebarItems, userRoomsCount) {
        derivedStateOf { buildAllSidebarItems(currentSidebarItems, userRoomsCount) }
    }

    MainAppProviders(rootOverlayState = rootOverlayState) { tvDrawerState, contentFocusRequester ->
        MainAppShellLayout(
            activeTabState = activeTabState,
            currentSidebarItems = currentSidebarItems,
            allSidebarItems = allSidebarItems,
            configuration = configuration,
            tvDrawerState = tvDrawerState,
            contentFocusRequester = contentFocusRequester,
            uploadStatus = uploadStatus,
            onUploadStatusChange = onUploadStatusChange,
            userRole = userRole,
            onLogout = { scope.launch { tokenStorage.clearToken() } }
        )
        rootOverlayState.value?.invoke()
    }
}

@Composable
private fun MainAppProviders(
    rootOverlayState: MutableState<(@Composable () -> Unit)?>,
    content: @Composable (TvDrawerNavigator, FocusRequester) -> Unit
) {
    val tvDrawerState = remember { TvDrawerNavigator() }
    val contentFocusRequester = remember { FocusRequester() }
    CompositionLocalProvider(
        LocalTvDrawerState provides tvDrawerState,
        LocalRootOverlay provides rootOverlayState,
        LocalContentFocusRequester provides contentFocusRequester
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            TvFocusManagerProvider {
                AvalonTvRightDrawerHost(state = tvDrawerState) {
                    content(tvDrawerState, contentFocusRequester)
                }
            }
        }
    }
}

private suspend fun refreshIntegrationsStatus(authRpcService: AuthRpcService) {
    try {
        val _ = authRpcService.getIntegrationsStatus()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logger.w(e) { "Failed to fetch integrations status on startup" }
    }
}

private fun buildAllSidebarItems(
    items: List<SidebarItem>,
    userRoomsCount: Int?
): List<SidebarItem> {
    if (items.isEmpty()) return emptyList()
    val withRooms = if (items.any { it.itemId == WATCH_ROOMS_TAB_ID }) {
        applyWatchRoomsBadgeCount(items, userRoomsCount)
    } else {
        insertFallbackWatchRoomsItem(items, userRoomsCount)
    }
    return if (withRooms.any { it.itemId == AI_RECOMMENDATIONS_TAB_ID }) {
        withRooms
    } else {
        insertFallbackAiRecommendationsItem(withRooms)
    }
}

private fun insertFallbackAiRecommendationsItem(items: List<SidebarItem>): List<SidebarItem> {
    val fallback = SidebarItem(
        itemId = AI_RECOMMENDATIONS_TAB_ID,
        title = "ИИ-подбор",
        iconName = "compass",
        screen = Screen.AiRecommendations,
        group = 0,
        order = FALLBACK_AI_REC_ORDER,
        itemsCount = null
    )
    val dividerIndex = items.indexOfFirst { it.type == SidebarItemType.DIVIDER }
    return if (dividerIndex >= 0) {
        items.toMutableList().apply { add(dividerIndex, fallback) }
    } else {
        items + fallback
    }
}

private fun applyWatchRoomsBadgeCount(
    items: List<SidebarItem>,
    userRoomsCount: Int?
): List<SidebarItem> = if (userRoomsCount == null) {
    items
} else {
    items.map { item ->
        if (item.itemId == WATCH_ROOMS_TAB_ID && item.itemsCount == null) {
            item.copy(itemsCount = userRoomsCount)
        } else {
            item
        }
    }
}

private fun insertFallbackWatchRoomsItem(
    items: List<SidebarItem>,
    userRoomsCount: Int?
): List<SidebarItem> {
    val fallback = SidebarItem(
        itemId = WATCH_ROOMS_TAB_ID,
        title = null,
        iconName = "users",
        screen = Screen.WatchRooms,
        group = 0,
        order = FALLBACK_WATCH_ROOMS_ORDER,
        itemsCount = userRoomsCount
    )
    val dividerIndex = items.indexOfFirst { it.type == SidebarItemType.DIVIDER }
    return if (dividerIndex >= 0) {
        items.toMutableList().apply { add(dividerIndex, fallback) }
    } else {
        items + fallback
    }
}

@Suppress("LongParameterList")
@Composable
private fun MainAppShellLayout(
    activeTabState: MutableState<RootTab?>,
    currentSidebarItems: List<SidebarItem>,
    allSidebarItems: List<SidebarItem>,
    configuration: SavedStateConfiguration,
    tvDrawerState: TvDrawerNavigator,
    contentFocusRequester: FocusRequester,
    uploadStatus: String,
    onUploadStatusChange: (String) -> Unit,
    userRole: UserRole?,
    onLogout: () -> Unit
) {
    val saveableStateHolder = rememberSaveableStateHolder()
    val canGoBackState = remember { mutableStateOf(false) }
    val activePopActionState = remember { mutableStateOf<(() -> Unit)?>(null) }
    val isSidebarExpandedState = remember { mutableStateOf(false) }
    val tabNavControllers = remember { mutableMapOf<String, AvalonNavController<ScreenKey>>() }
    val sidebarFocusRequester = remember { FocusRequester() }

    Box(modifier = Modifier.fillMaxSize().background(AvalonTheme.colors.bgCanvas)) {
        MainAppContentArea(
            activeTabState, currentSidebarItems, allSidebarItems, saveableStateHolder,
            configuration, tabNavControllers, canGoBackState, activePopActionState,
            isSidebarExpandedState, tvDrawerState, contentFocusRequester
        )
        MainAppSidebar(
            activeTabState, allSidebarItems, tabNavControllers, sidebarFocusRequester,
            contentFocusRequester, uploadStatus, onUploadStatusChange,
            canGoBack = canGoBackState.value,
            onBack = { activePopActionState.value?.invoke() },
            onLogout = onLogout,
            userRole = userRole,
            onExpandedChange = { isSidebarExpandedState.value = it }
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun MainAppContentArea(
    activeTabState: MutableState<RootTab?>,
    currentSidebarItems: List<SidebarItem>,
    allSidebarItems: List<SidebarItem>,
    saveableStateHolder: SaveableStateHolder,
    configuration: SavedStateConfiguration,
    tabNavControllers: MutableMap<String, AvalonNavController<ScreenKey>>,
    canGoBackState: MutableState<Boolean>,
    activePopActionState: MutableState<(() -> Unit)?>,
    isSidebarExpandedState: MutableState<Boolean>,
    tvDrawerState: TvDrawerNavigator,
    contentFocusRequester: FocusRequester
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = CONTENT_START_PADDING_DP.dp,
                top = CONTENT_TOP_PADDING_DP.dp,
                end = CONTENT_END_PADDING_DP.dp
            )
            .focusDomain(domainRequester = contentFocusRequester),
        contentAlignment = Alignment.TopStart
    ) {
        val isSystemScreen = activeTabState.value.isSystemTab()
        if (currentSidebarItems.isEmpty() && !isSystemScreen) {
            EmptyPluginsPlaceholder()
        } else {
            MainAppTabsContainer(
                activeTabState, currentSidebarItems, allSidebarItems, saveableStateHolder,
                configuration, tabNavControllers, canGoBackState, activePopActionState,
                isSidebarExpandedState, tvDrawerState
            )
        }
    }
}

private fun RootTab?.isSystemTab(): Boolean =
    this is RootTab.Settings ||
        this is RootTab.Integrations ||
        this is RootTab.Admin ||
        this is RootTab.WatchRooms ||
        this is RootTab.AiRecommendations

@Composable
private fun EmptyPluginsPlaceholder() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AvalonText(
                text = stringResource(Res.string.plugins_empty_title),
                fontSize = EMPTY_TITLE_SIZE_SP.sp,
                color = AvalonTheme.colors.textPrimary
            )
            Spacer(modifier = Modifier.height(EMPTY_SPACER_HEIGHT_DP.dp))
            AvalonText(
                text = stringResource(Res.string.plugins_empty_desc),
                fontSize = EMPTY_DESC_SIZE_SP.sp,
                color = AvalonTheme.colors.textSecondary
            )
        }
    }
}
