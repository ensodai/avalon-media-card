package org.ensodai.avalonmediacard.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.savedstate.serialization.SavedStateConfiguration
import org.ensodai.avalonmediacard.contract.model.SidebarItem
import org.ensodai.avalonmediacard.contract.model.UserRole
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.presentation.components.Sidebar
import org.ensodai.avalonmediacard.presentation.navigation.AvalonBackHandler
import org.ensodai.avalonmediacard.presentation.navigation.AvalonNavController
import org.ensodai.avalonmediacard.presentation.navigation.AvalonNavHost
import org.ensodai.avalonmediacard.presentation.navigation.LocalAvalonNavController
import org.ensodai.avalonmediacard.presentation.navigation.LocalNavigation
import org.ensodai.avalonmediacard.presentation.navigation.NavigationAvalon
import org.ensodai.avalonmediacard.presentation.navigation.ScreenKey
import org.ensodai.avalonmediacard.presentation.navigation.VisualStateManager
import org.ensodai.avalonmediacard.presentation.navigation.rememberAvalonNavController
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.navigationDomain
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvDrawer.TvDrawerNavigator

private const val ADMIN_TAB_ID = "admin"
private const val SETTINGS_TAB_ID = "settings"
private const val INTEGRATIONS_TAB_ID = "integrations"

@Suppress("LongParameterList")
@Composable
internal fun MainAppTabsContainer(
    activeTabState: MutableState<RootTab?>,
    currentSidebarItems: List<SidebarItem>,
    allSidebarItems: List<SidebarItem>,
    saveableStateHolder: SaveableStateHolder,
    configuration: SavedStateConfiguration,
    tabNavControllers: MutableMap<String, AvalonNavController<ScreenKey>>,
    canGoBackState: MutableState<Boolean>,
    activePopActionState: MutableState<(() -> Unit)?>,
    isSidebarExpandedState: MutableState<Boolean>,
    tvDrawerState: TvDrawerNavigator
) {
    val activeTabId = resolveActiveTabId(activeTabState.value)
    val initializedTabs = remember { mutableStateListOf<String>() }
    if (activeTabId.isNotEmpty() && !initializedTabs.contains(activeTabId)) {
        initializedTabs.add(activeTabId)
    }
    val validTabIds = remember(currentSidebarItems) {
        currentSidebarItems.map { it.itemId }.toSet() +
            setOf(ADMIN_TAB_ID, SETTINGS_TAB_ID, INTEGRATIONS_TAB_ID, WATCH_ROOMS_TAB_ID, AI_RECOMMENDATIONS_TAB_ID)
    }
    LaunchedEffect(validTabIds) { initializedTabs.retainAll(validTabIds) }

    initializedTabs.forEach { tabId ->
        key(tabId) {
            SingleTabHost(
                tabId, isTabActive = tabId == activeTabId, currentSidebarItems,
                allSidebarItems, saveableStateHolder, configuration, tabNavControllers,
                canGoBackState, activePopActionState, isSidebarExpandedState, tvDrawerState
            )
        }
    }
}

private fun resolveActiveTabId(tab: RootTab?): String = when (tab) {
    is RootTab.Admin -> ADMIN_TAB_ID
    is RootTab.Settings -> SETTINGS_TAB_ID
    is RootTab.Integrations -> INTEGRATIONS_TAB_ID
    is RootTab.WatchRooms -> WATCH_ROOMS_TAB_ID
    is RootTab.AiRecommendations -> AI_RECOMMENDATIONS_TAB_ID
    is RootTab.Plugin -> tab.item.itemId
    null -> ""
}

@Suppress("LongParameterList")
@Composable
private fun SingleTabHost(
    tabId: String,
    isTabActive: Boolean,
    currentSidebarItems: List<SidebarItem>,
    allSidebarItems: List<SidebarItem>,
    saveableStateHolder: SaveableStateHolder,
    configuration: SavedStateConfiguration,
    tabNavControllers: MutableMap<String, AvalonNavController<ScreenKey>>,
    canGoBackState: MutableState<Boolean>,
    activePopActionState: MutableState<(() -> Unit)?>,
    isSidebarExpandedState: MutableState<Boolean>,
    tvDrawerState: TvDrawerNavigator
) {
    val visualManager = remember { VisualStateManager<ScreenKey>() }
    saveableStateHolder.SaveableStateProvider(tabId) {
        val targetScreen = resolveInitialScreenForTab(tabId, currentSidebarItems)
        @Suppress("UNCHECKED_CAST")
        val backStack = rememberNavBackStack(configuration, ScreenKey(targetScreen)) as NavBackStack<ScreenKey>
        val navController = rememberAvalonNavController(backStack)
        val navigation = remember(navController) { NavigationAvalon(navController) }

        TabNavigationEffects(
            tabId, isTabActive, navController, tabNavControllers, canGoBackState, activePopActionState
        )
        CompositionLocalProvider(LocalAvalonNavController provides navController, LocalNavigation provides navigation) {
            val backEnabled = isTabActive && navController.canPop &&
                !isSidebarExpandedState.value && !tvDrawerState.isOpen
            AvalonBackHandler(enabled = backEnabled) { navController.pop() }
            if (isTabActive) {
                AvalonNavHost(controller = navController, manager = visualManager) { screenKey ->
                    ScreenInsetContainer(screen = screenKey.screen) {
                        MainAppScreenContent(screenKey.screen, tabId, currentSidebarItems, allSidebarItems)
                    }
                }
            }
        }
    }
}

@Composable
private fun TabNavigationEffects(
    tabId: String,
    isTabActive: Boolean,
    navController: AvalonNavController<ScreenKey>,
    tabNavControllers: MutableMap<String, AvalonNavController<ScreenKey>>,
    canGoBackState: MutableState<Boolean>,
    activePopActionState: MutableState<(() -> Unit)?>
) {
    DisposableEffect(tabId, navController) {
        tabNavControllers[tabId] = navController
        onDispose { tabNavControllers.remove(tabId) }
    }
    LaunchedEffect(navController.canPop, isTabActive) {
        if (isTabActive) canGoBackState.value = navController.canPop
    }
    LaunchedEffect(navController, isTabActive) {
        if (isTabActive) activePopActionState.value = { navController.pop() }
    }
}

@Composable
private fun ScreenInsetContainer(
    screen: Screen,
    content: @Composable () -> Unit
) {
    val isFullBleed = screen.isFullBleedScreen()
    val inset = if (isFullBleed) CONTENT_START_PADDING_DP.dp else 0.dp
    val containerModifier = if (isFullBleed) {
        Modifier.fillMaxSize()
    } else {
        Modifier.fillMaxSize().padding(start = CONTENT_START_PADDING_DP.dp)
    }
    CompositionLocalProvider(LocalSidebarInset provides inset) {
        Box(modifier = containerModifier) { content() }
    }
}

private fun Screen.isFullBleedScreen(): Boolean = when (this) {
    is Screen.Dashboard,
    is Screen.PluginHome,
    is Screen.Movies,
    is Screen.TvShows,
    is Screen.Trends,
    is Screen.MovieDetails,
    is Screen.TvShowDetails -> true
    is Screen.Settings,
    is Screen.Integrations,
    is Screen.MyCollection,
    is Screen.Stats,
    is Screen.Admin,
    is Screen.EpisodesNotifications,
    is Screen.WatchRooms,
    is Screen.AiRecommendations,
    is Screen.Search,
    is Screen.CustomList,
    is Screen.Person,
    is Screen.Dynamic,
    is Screen.MediaList,
    is Screen.UserMediaList -> false
}

private fun resolveInitialScreenForTab(
    tabId: String,
    currentSidebarItems: List<SidebarItem>
): Screen = when (tabId) {
    ADMIN_TAB_ID -> Screen.Admin
    SETTINGS_TAB_ID -> Screen.Settings
    INTEGRATIONS_TAB_ID -> Screen.Integrations
    WATCH_ROOMS_TAB_ID -> Screen.WatchRooms
    AI_RECOMMENDATIONS_TAB_ID -> Screen.AiRecommendations
    else -> currentSidebarItems.find { it.itemId == tabId }?.screen ?: Screen.Dashboard
}

@Suppress("LongParameterList")
@Composable
internal fun MainAppSidebar(
    activeTabState: MutableState<RootTab?>,
    allSidebarItems: List<SidebarItem>,
    tabNavControllers: MutableMap<String, AvalonNavController<ScreenKey>>,
    sidebarFocusRequester: FocusRequester,
    contentFocusRequester: FocusRequester,
    uploadStatus: String,
    onUploadStatusChange: (String) -> Unit,
    canGoBack: Boolean,
    onBack: () -> Unit,
    onLogout: () -> Unit,
    userRole: UserRole?,
    onExpandedChange: (Boolean) -> Unit
) {
    val currentSelectedItem = when (val tab = activeTabState.value) {
        is RootTab.Plugin -> tab.item
        is RootTab.WatchRooms -> allSidebarItems.find { it.itemId == WATCH_ROOMS_TAB_ID }
        is RootTab.AiRecommendations -> allSidebarItems.find { it.itemId == AI_RECOMMENDATIONS_TAB_ID }
        RootTab.Admin,
        RootTab.Settings,
        RootTab.Integrations,
        null -> null
    }
    Sidebar(
        modifier = Modifier.navigationDomain(sidebarFocusRequester, contentFocusRequester),
        sidebarItems = allSidebarItems,
        selectedItem = currentSelectedItem,
        onSelected = { selectSidebarItem(it, activeTabState, tabNavControllers) },
        uploadStatus = uploadStatus,
        onUploadFinished = { _, message -> onUploadStatusChange(message) },
        canGoBack = canGoBack,
        onBack = onBack,
        onLogout = onLogout,
        onSettingsClick = { switchOrPopTab(RootTab.Settings, SETTINGS_TAB_ID, activeTabState, tabNavControllers) },
        onIntegrationsClick = {
            switchOrPopTab(RootTab.Integrations, INTEGRATIONS_TAB_ID, activeTabState, tabNavControllers)
        },
        onAdminClick = { switchOrPopTab(RootTab.Admin, ADMIN_TAB_ID, activeTabState, tabNavControllers) },
        userRole = userRole,
        onExpandedChange = onExpandedChange
    )
}

private fun selectSidebarItem(
    item: SidebarItem,
    activeTabState: MutableState<RootTab?>,
    tabNavControllers: Map<String, AvalonNavController<ScreenKey>>
) {
    if (item.itemId == WATCH_ROOMS_TAB_ID) {
        switchOrPopTab(RootTab.WatchRooms, WATCH_ROOMS_TAB_ID, activeTabState, tabNavControllers)
        return
    }
    if (item.itemId == AI_RECOMMENDATIONS_TAB_ID) {
        switchOrPopTab(RootTab.AiRecommendations, AI_RECOMMENDATIONS_TAB_ID, activeTabState, tabNavControllers)
        return
    }
    val currentTab = activeTabState.value
    if (currentTab is RootTab.Plugin && currentTab.item.itemId == item.itemId) {
        tabNavControllers[item.itemId]?.popToRoot()
    } else {
        activeTabState.value = RootTab.Plugin(item)
    }
}

private fun switchOrPopTab(
    targetTab: RootTab,
    tabId: String,
    activeTabState: MutableState<RootTab?>,
    tabNavControllers: Map<String, AvalonNavController<ScreenKey>>
) {
    if (activeTabState.value == targetTab) {
        tabNavControllers[tabId]?.popToRoot()
    } else {
        activeTabState.value = targetTab
    }
}
