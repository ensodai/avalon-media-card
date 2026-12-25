package org.ensodai.avalonmediacard.plugins.episodes

import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import org.ensodai.avalonmediacard.contract.model.SidebarItem
import org.ensodai.avalonmediacard.contract.model.SidebarItemType
import org.ensodai.avalonmediacard.contract.plugins.AvalonPlugin
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.ScreenSlots
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionPreparePlayer
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.contract.slot.LayoutNode
import org.ensodai.avalonmediacard.contract.slot.MarkNotificationsReadCommand
import org.ensodai.avalonmediacard.contract.slot.ScreenStreamEvent
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.contract.slot.SetStatusCommand
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.slot.SlotState
import org.ensodai.avalonmediacard.contract.slot.SlotUpdate
import org.ensodai.avalonmediacard.contract.slot.ToggleEpisodeWatchedCommand
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen

private const val EPISODES_FEED_NODE_ID = "episodes_feed_node"
private const val SIDEBAR_EPISODES_ORDER = 5

class EpisodesNotificationPlugin : AvalonPlugin {
    override val id: String = "org.ensodai.episodesnotification"
    override val name: String = "Episodes Notifications"
    override val version: String = "1.2.3"
    override val author: String = "Avalon Media Card"

    override fun provideSerializers(): SerializersModule = SerializersModule {
        polymorphic(Action::class) {
            subclass(MarkNotificationsReadCommand::class)
            subclass(SetStatusCommand::class)
            subclass(ToggleEpisodeWatchedCommand::class)
            subclass(ActionPreparePlayer::class)
        }
        polymorphic(ServerAction::class) {
            subclass(MarkNotificationsReadCommand::class)
            subclass(SetStatusCommand::class)
            subclass(ToggleEpisodeWatchedCommand::class)
        }
    }

    override fun onInitialize(context: PluginContext) {
        val feedBuilder = EpisodeFeedBuilder(context)
        context.actions.bind<MarkNotificationsReadCommand> { _, userId ->
            if (userId != null) {
                context.episodeNotifications.markAllAsRead(userId)
            }
            ActionResult.NoOp
        }
        registerSidebar(context)
        registerFeedScreen(context, feedBuilder)
    }

    private fun registerSidebar(context: PluginContext) {
        context.sidebars.onSidebar { userId ->
            if (userId == null) {
                return@onSidebar flow {
                    emit(listOf(createSidebarItem(context, itemsCount = null)))
                }
            }
            context.episodeNotifications.observeUnreadCount(userId)
                .map { unreadCount ->
                    listOf(createSidebarItem(context, itemsCount = unreadCount.takeIf { it > 0 }))
                }
                .distinctUntilChanged()
        }
    }

    private suspend fun createSidebarItem(context: PluginContext, itemsCount: Int?): SidebarItem =
        SidebarItem(
            itemId = "episodes_notifications",
            title = context.i18n.t("sidebar.episodes_notifications"),
            iconName = "bell",
            screen = Screen.EpisodesNotifications,
            type = SidebarItemType.MENU_ITEM,
            group = 0,
            order = SIDEBAR_EPISODES_ORDER,
            itemsCount = itemsCount
        )

    private fun registerFeedScreen(context: PluginContext, feedBuilder: EpisodeFeedBuilder) {
        val manifestLayout = listOf(LayoutNode(nodeId = EPISODES_FEED_NODE_ID, slotId = SlotId.EpisodesFeed))
        context.slots.declare<Screen.EpisodesNotifications>(
            slots = listOf(SlotId.EpisodesFeed),
            manifestLayout = { manifestLayout }
        )
        context.slots.onScreen<Screen.EpisodesNotifications> { _, userId ->
            if (userId == null) {
                val emptyFeed = SlotData.EpisodesFeed(
                    sections = emptyList(),
                    rollups = emptyList(),
                    totalUnreadCount = 0,
                    markAllReadAction = null
                )
                return@onScreen ScreenSlots(
                    layout = manifestLayout,
                    flow = flowOf(
                        ScreenStreamEvent.Update(
                            SlotUpdate(SlotId.EpisodesFeed, EPISODES_FEED_NODE_ID, SlotState.Content(emptyFeed))
                        )
                    )
                )
            }
            val feedFlow = merge(
                context.episodeNotifications.observeUnreadCount(userId),
                context.userMovies.observeUserMovies(userId)
            ).map {
                ScreenStreamEvent.Update(
                    SlotUpdate(SlotId.EpisodesFeed, EPISODES_FEED_NODE_ID, SlotState.Content(feedBuilder.build(userId)))
                )
            }
            ScreenSlots(layout = manifestLayout, flow = feedFlow)
        }
    }
}
