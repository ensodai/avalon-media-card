package org.ensodai.avalonmediacard.presentation

import androidx.compose.runtime.Composable
import org.ensodai.avalonmediacard.contract.model.SidebarItem
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.presentation.components.getLocalizedSidebarTitle
import org.ensodai.avalonmediacard.presentation.screens.admin.AdminScreen
import org.ensodai.avalonmediacard.presentation.screens.customListScreen.CustomListScreen
import org.ensodai.avalonmediacard.presentation.screens.dashboardScreen.DashboardScreen
import org.ensodai.avalonmediacard.presentation.screens.detailsScreen.DetailsScreen
import org.ensodai.avalonmediacard.presentation.screens.dynamic.DynamicScreen
import org.ensodai.avalonmediacard.presentation.screens.episodesNotificationsScreen.EpisodesNotificationsScreen
import org.ensodai.avalonmediacard.presentation.screens.integrations.IntegrationsScreen
import org.ensodai.avalonmediacard.presentation.screens.mediaScreen.MediaListScreen
import org.ensodai.avalonmediacard.presentation.screens.moviesScreen.MoviesScreen
import org.ensodai.avalonmediacard.presentation.screens.myCollectionScreen.MyCollectionScreen
import org.ensodai.avalonmediacard.presentation.screens.person.PersonScreen
import org.ensodai.avalonmediacard.presentation.screens.search.SearchScreen
import org.ensodai.avalonmediacard.presentation.screens.settings.SettingsScreen
import org.ensodai.avalonmediacard.presentation.screens.statsScreen.StatsScreen
import org.ensodai.avalonmediacard.presentation.screens.trendsScreen.TrendsScreen
import org.ensodai.avalonmediacard.presentation.screens.tvShowsScreen.TvShowsScreen
import org.ensodai.avalonmediacard.presentation.screens.userMediaListScreen.UserMediaListScreen
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.AiRecommendationsScreen
import org.ensodai.avalonmediacard.presentation.screens.watchRooms.WatchRoomsScreen

@Composable
internal fun MainAppScreenContent(
    screen: Screen,
    tabId: String,
    currentSidebarItems: List<SidebarItem>,
    allSidebarItems: List<SidebarItem>
) {
    val tabItem = currentSidebarItems.find { it.itemId == tabId }
    val tabTitle = tabItem?.let { getLocalizedSidebarTitle(it) }.orEmpty()
    val tabCount = tabItem?.itemsCount

    MainAppCatalogScreen(screen, tabTitle)
    MainAppDetailsOrCollectionScreen(screen, tabCount)
    MainAppSecondaryScreenContent(screen, tabCount, allSidebarItems)
}

@Composable
private fun MainAppCatalogScreen(screen: Screen, tabTitle: String) {
    when (screen) {
        is Screen.Dashboard, is Screen.PluginHome -> DashboardScreen(screen = screen, title = tabTitle)
        is Screen.Movies -> MoviesScreen(screen = screen)
        is Screen.TvShows -> TvShowsScreen(screen = screen)
        is Screen.Trends -> TrendsScreen(screen = screen)
        is Screen.Search -> SearchScreen(screen = screen)
        is Screen.MediaList -> MediaListScreen(screen = screen)
        is Screen.MovieDetails,
        is Screen.TvShowDetails,
        is Screen.MyCollection,
        is Screen.EpisodesNotifications,
        is Screen.Person,
        is Screen.Dynamic,
        is Screen.UserMediaList,
        is Screen.CustomList,
        is Screen.Settings,
        is Screen.Integrations,
        is Screen.Admin,
        is Screen.WatchRooms,
        is Screen.AiRecommendations,
        is Screen.Stats -> Unit
    }
}

@Composable
private fun MainAppDetailsOrCollectionScreen(screen: Screen, tabCount: Int?) {
    when (screen) {
        is Screen.MovieDetails -> DetailsScreen(mediaKey = screen.key)
        is Screen.TvShowDetails -> DetailsScreen(mediaKey = screen.key)
        is Screen.MyCollection -> MyCollectionScreen(expectedItemsCount = tabCount)
        is Screen.EpisodesNotifications -> EpisodesNotificationsScreen(expectedItemsCount = tabCount)
        is Screen.Person -> PersonScreen(screen = screen)
        is Screen.Dynamic -> DynamicScreen(screen = screen)
        is Screen.Dashboard,
        is Screen.PluginHome,
        is Screen.Movies,
        is Screen.TvShows,
        is Screen.Trends,
        is Screen.Search,
        is Screen.MediaList,
        is Screen.UserMediaList,
        is Screen.CustomList,
        is Screen.Settings,
        is Screen.Integrations,
        is Screen.Admin,
        is Screen.WatchRooms,
        is Screen.AiRecommendations,
        is Screen.Stats -> Unit
    }
}

@Composable
private fun MainAppSecondaryScreenContent(
    screen: Screen,
    tabCount: Int?,
    allSidebarItems: List<SidebarItem>
) {
    when (screen) {
        is Screen.UserMediaList -> UserMediaListScreen(screen = screen)
        is Screen.CustomList -> CustomListDestination(screen, tabCount, allSidebarItems)
        is Screen.Settings -> SettingsScreen()
        is Screen.Integrations -> IntegrationsScreen()
        is Screen.Admin -> AdminScreen()
        is Screen.WatchRooms -> {
            val expectedCount =
                allSidebarItems.find { it.itemId == WATCH_ROOMS_TAB_ID }?.itemsCount
            WatchRoomsScreen(expectedItemsCount = expectedCount)
        }
        is Screen.AiRecommendations -> AiRecommendationsScreen()
        is Screen.Stats -> StatsScreen()
        is Screen.Dashboard,
        is Screen.PluginHome,
        is Screen.Movies,
        is Screen.TvShows,
        is Screen.Trends,
        is Screen.Search,
        is Screen.MediaList,
        is Screen.MovieDetails,
        is Screen.TvShowDetails,
        is Screen.MyCollection,
        is Screen.EpisodesNotifications,
        is Screen.Person,
        is Screen.Dynamic -> Unit
    }
}

@Composable
private fun CustomListDestination(
    screen: Screen.CustomList,
    tabCount: Int?,
    allSidebarItems: List<SidebarItem>
) {
    val liveListItem = allSidebarItems.find { it.itemId == "custom_list_${screen.listId}" }
    CustomListScreen(
        screen = screen,
        liveTitle = liveListItem?.title ?: screen.title,
        liveIconName = liveListItem?.iconName,
        expectedItemsCount = liveListItem?.itemsCount ?: tabCount
    )
}
