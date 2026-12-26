package org.ensodai.avalonmediacard.presentation

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.contract.rpc.ActionRpcService
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionNavigate
import org.ensodai.avalonmediacard.contract.slot.ActionOpenUrl
import org.ensodai.avalonmediacard.contract.slot.ActionPlayVideo
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.core.openUrl
import org.ensodai.avalonmediacard.presentation.navigation.NavigationAvalon

private val logger = AppLogging.logger("AppActionHandler")

class AppActionHandler(
    private val actionRpcService: ActionRpcService,
    private val navigation: NavigationAvalon,
    private val scope: CoroutineScope,
    private val onStatusChange: (String) -> Unit
) {
    fun handleAction(action: Action) {
        when (action) {
            is ActionNavigate -> navigateToScreen(action.screen)
            is ActionPlayVideo -> onStatusChange("Playing video: ${action.title} -> ${action.url}")
            is ActionOpenUrl -> openUrl(action.url)
            is ServerAction -> executeServerAction(action)
        }
    }

    private fun navigateToScreen(screen: Screen) {
        if (!navigateCoreScreen(screen) && !navigateContentScreen(screen)) {
            navigateUtilityScreen(screen)
        }
    }

    private fun navigateCoreScreen(screen: Screen): Boolean = when (screen) {
        is Screen.Dashboard, is Screen.Movies, is Screen.TvShows, is Screen.Trends -> {
            navigation.navigateToDashboard()
            true
        }
        is Screen.PluginHome -> {
            navigation.navigateToPluginHome(screen.pluginId)
            true
        }
        is Screen.MovieDetails -> {
            navigation.navigateToDetails(screen.key)
            true
        }
        is Screen.TvShowDetails -> {
            navigation.navigateToDetails(screen.key)
            true
        }
        is Screen.Person,
        is Screen.Dynamic,
        is Screen.MediaList,
        is Screen.CustomList,
        is Screen.UserMediaList,
        Screen.MyCollection,
        is Screen.Integrations,
        is Screen.Search,
        is Screen.Admin,
        is Screen.Settings,
        Screen.EpisodesNotifications,
        Screen.Stats,
        Screen.WatchRooms,
        Screen.AiRecommendations -> false
    }

    private fun navigateContentScreen(screen: Screen): Boolean = when (screen) {
        is Screen.Person -> { navigation.navigateToPerson(screen.key, screen.personName); true }
        is Screen.Dynamic -> { navigation.navigateToDynamic(screen.screenId, screen.title, screen.params); true }
        is Screen.MediaList -> { navigation.navigateToMediaList(screen.key, screen.listType, screen.title); true }
        is Screen.CustomList -> { navigation.navigateToCustomList(screen.listId, screen.title); true }
        is Screen.UserMediaList -> { navigation.navigateTo(screen); true }
        Screen.MyCollection -> { navigation.navigateToMyCollection(); true }
        is Screen.Dashboard,
        is Screen.Movies,
        is Screen.TvShows,
        is Screen.Trends,
        is Screen.PluginHome,
        is Screen.MovieDetails,
        is Screen.TvShowDetails,
        is Screen.Integrations,
        is Screen.Search,
        is Screen.Admin,
        is Screen.Settings,
        Screen.EpisodesNotifications,
        Screen.Stats,
        Screen.WatchRooms,
        Screen.AiRecommendations -> false
    }

    private fun navigateUtilityScreen(screen: Screen) {
        when (screen) {
            is Screen.Integrations -> navigation.navigateToIntegrations()
            is Screen.Search -> navigation.navigateToSearch(screen.initialQuery)
            is Screen.Admin -> navigation.navigateToAdmin()
            is Screen.Settings -> navigation.navigateToSettings()
            Screen.EpisodesNotifications -> navigation.navigateToEpisodesNotifications()
            Screen.Stats -> navigation.navigateToStats()
            Screen.WatchRooms -> navigation.navigateTo(Screen.WatchRooms)
            Screen.AiRecommendations -> navigation.navigateTo(Screen.AiRecommendations)
            is Screen.Dashboard,
            is Screen.Movies,
            is Screen.TvShows,
            is Screen.Trends,
            is Screen.PluginHome,
            is Screen.MovieDetails,
            is Screen.TvShowDetails,
            is Screen.Person,
            is Screen.Dynamic,
            is Screen.MediaList,
            is Screen.CustomList,
            is Screen.UserMediaList,
            Screen.MyCollection -> Unit
        }
    }

    private fun executeServerAction(action: ServerAction) {
        scope.launch {
            try {
                actionRpcService.handleAction(action).let { }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onStatusChange("Execution error: ${e.message.orEmpty()}")
                logger.w(e) { "Failed to execute server action: $action" }
            }
        }
    }
}
