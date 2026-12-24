package org.ensodai.avalonmediacard.rpc

import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withContext
import org.ensodai.avalonmediacard.contract.model.SidebarItem
import org.ensodai.avalonmediacard.contract.model.SidebarItemType
import org.ensodai.avalonmediacard.contract.model.WidgetSettingsData
import org.ensodai.avalonmediacard.contract.rpc.SduiRpcService
import org.ensodai.avalonmediacard.contract.slot.GlobalManifest
import org.ensodai.avalonmediacard.contract.slot.ScreenStreamEvent
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.database.WidgetSettings
import org.ensodai.avalonmediacard.feature.watchparty.application.WatchRoomSessionManager
import org.ensodai.avalonmediacard.feature.watchparty.application.streamUserRooms
import org.ensodai.avalonmediacard.plugin.PluginManager
import org.ensodai.avalonmediacard.plugin.buildGlobalManifest
import org.ensodai.avalonmediacard.plugin.getScreenSlots
import org.ensodai.avalonmediacard.plugin.getSidebarFlows
import org.ensodai.avalonmediacard.repository.UserClickstreamRepository
import org.ensodai.avalonmediacard.repository.UserSettingsRepository
import org.ensodai.avalonmediacard.repository.WidgetSettingsRepository
import org.ensodai.avalonmediacard.security.RpcSessionContext
import org.koin.core.annotation.Factory
import org.koin.core.annotation.InjectedParam
import org.slf4j.LoggerFactory

private const val WATCH_ROOMS_SIDEBAR_ORDER = 100
private const val STATS_SIDEBAR_ORDER = 110

@OptIn(ExperimentalCoroutinesApi::class)
@Factory
class SduiRpcServiceImpl(
    @InjectedParam private val session: RpcSessionContext,
    private val pluginManager: PluginManager,
    private val widgetSettingsRepository: WidgetSettingsRepository,
    @Suppress("UNUSED_PARAMETER") userClickstreamRepository: UserClickstreamRepository,
    private val userSettingsRepository: UserSettingsRepository,
    private val watchRoomSessionManager: WatchRoomSessionManager
) : SduiRpcService {

    private val logger = LoggerFactory.getLogger(SduiRpcServiceImpl::class.java)

    private suspend fun getUserLocale(userId: Uuid?): String {
        if (userId == null) return "ru"
        return userSettingsRepository.getUserLocale(userId).takeIf { it != "auto" && it.isNotBlank() } ?: "ru"
    }

    override fun streamSidebar(): Flow<List<SidebarItem>> = channelFlow {
        val userId = session.awaitUserId()
        val userLocale = getUserLocale(userId)
        withContext(session.pluginCoroutineContext(userLocale, userId)) {
            val watchRoomsFlow = buildWatchRoomsSidebarFlow(userId)
            val statsFlow = buildStatsSidebarFlow()

            pluginManager.pluginUpdates.flatMapLatest {
                val flows = pluginManager.getSidebarFlows(userId) + watchRoomsFlow + statsFlow
                if (flows.isEmpty()) {
                    flowOf(emptyList())
                } else {
                    combine(flows) { itemLists -> mergeSidebarGroups(itemLists) }
                }
            }.collect { items -> send(items) }
        }
    }

    private fun buildWatchRoomsSidebarFlow(userId: Uuid): Flow<List<SidebarItem>> =
        watchRoomSessionManager.streamUserRooms(userId).map { rooms ->
            listOf(
                SidebarItem(
                    itemId = "watch_rooms",
                    title = null,
                    iconName = "users",
                    screen = Screen.WatchRooms,
                    group = 0,
                    order = WATCH_ROOMS_SIDEBAR_ORDER,
                    itemsCount = rooms.size
                )
            )
        }

    private fun buildStatsSidebarFlow(): Flow<List<SidebarItem>> = flowOf(
        listOf(
            SidebarItem(
                itemId = "stats",
                title = null,
                iconName = "chart",
                screen = Screen.Stats,
                group = 0,
                order = STATS_SIDEBAR_ORDER
            )
        )
    )

    private fun mergeSidebarGroups(itemLists: Array<List<SidebarItem>>): List<SidebarItem> {
        val allItems = itemLists.flatMap { it }
            .sortedWith(compareBy<SidebarItem> { it.group }.thenBy { it.order })
        val result = mutableListOf<SidebarItem>()
        var currentGroup: Int? = null

        for (item in allItems) {
            if (currentGroup != null && currentGroup != item.group) {
                result.add(
                    SidebarItem(
                        itemId = "divider_${currentGroup}_to_${item.group}",
                        type = SidebarItemType.DIVIDER
                    )
                )
            }
            result.add(item)
            currentGroup = item.group
        }
        return result
    }

    override suspend fun getGlobalManifest(): GlobalManifest {
        val userId = session.awaitUserId()
        val userLocale = getUserLocale(userId)
        return withContext(session.pluginCoroutineContext(userLocale, userId)) {
            pluginManager.buildGlobalManifest(userId)
        }
    }

    override fun streamScreen(screen: Screen): Flow<ScreenStreamEvent> = channelFlow {
        val userId = session.awaitUserId()
        val userLocale = getUserLocale(userId)
        withContext(session.pluginCoroutineContext(userLocale, userId)) {
            val allScreenSlots = pluginManager.getScreenSlots(screen, userId)
            logger.debug(
                "SduiRpcService streamScreen: screen={}, class={}, allScreenSlots={}",
                screen,
                screen::class,
                allScreenSlots.size
            )

            val mergedLayout = allScreenSlots.flatMap { it.layout }
            if (mergedLayout.isNotEmpty()) {
                send(ScreenStreamEvent.Layout(mergedLayout))
            }

            val screenKey = resolveScreenKey(screen)

            val dynamicUpdatesFlow: Flow<ScreenStreamEvent> = if (screenKey != null) {
                pluginManager.slotUpdates
                    .filter { it.userId == userId && it.key == screenKey }
                    .map { ScreenStreamEvent.Update(it.update) }
            } else {
                emptyFlow()
            }

            val allFlows = allScreenSlots.map { slot ->
                slot.flow.catch { e -> logger.error("Screen slot flow failed: {}", e.message, e) }
            } + listOf(dynamicUpdatesFlow)

            if (allFlows.isNotEmpty()) {
                allFlows.merge().collect { event -> send(event) }
            }
        }
    }

    override suspend fun getWidgetSettings(): List<WidgetSettingsData> =
        widgetSettingsRepository.getAllSettings().map {
            WidgetSettingsData(
                widgetId = it.pluginId,
                isVisible = it.isVisible,
                orderIndex = it.orderIndex,
                widthSpan = it.widthSpan
            )
        }

    override suspend fun saveWidgetLayout(settings: List<WidgetSettingsData>): Boolean {
        return try {
            val dbSettings = settings.map {
                WidgetSettings(
                    id = Uuid.random(),
                    pluginId = it.widgetId,
                    isVisible = it.isVisible,
                    orderIndex = it.orderIndex,
                    widthSpan = it.widthSpan
                )
            }
            widgetSettingsRepository.saveAllSettings(dbSettings)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.error("Failed to save widget layout: {}", e.message, e)
            false
        }
    }
}

private fun resolveScreenKey(screen: Screen) = when (screen) {
    is Screen.MovieDetails -> screen.key
    is Screen.TvShowDetails -> screen.key
    is Screen.Person -> screen.key
    Screen.Dashboard,
    Screen.Movies,
    Screen.TvShows,
    Screen.Trends,
    Screen.Settings,
    Screen.Integrations,
    Screen.MyCollection,
    Screen.Stats,
    Screen.Admin,
    Screen.EpisodesNotifications,
    Screen.WatchRooms,
    Screen.AiRecommendations,
    is Screen.Search,
    is Screen.CustomList,
    is Screen.PluginHome,
    is Screen.Dynamic,
    is Screen.MediaList,
    is Screen.UserMediaList -> null
}
