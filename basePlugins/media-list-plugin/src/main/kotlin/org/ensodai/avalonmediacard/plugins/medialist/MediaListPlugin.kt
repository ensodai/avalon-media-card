package org.ensodai.avalonmediacard.plugins.medialist

import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.SidebarItem
import org.ensodai.avalonmediacard.contract.model.resolveTargetLanguage
import org.ensodai.avalonmediacard.contract.model.withUserSettings
import org.ensodai.avalonmediacard.contract.plugins.AvalonPlugin
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.ScreenSlots
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.contract.slot.LayoutNode
import org.ensodai.avalonmediacard.contract.slot.MovieCarouselItem
import org.ensodai.avalonmediacard.contract.slot.ScreenStreamEvent
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.slot.SlotState
import org.ensodai.avalonmediacard.contract.slot.SlotUpdate
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen

class MediaListPlugin : AvalonPlugin {
    override val id: String = "org.ensodai.medialist"
    override val name: String = "Списки Медиа"
    override val version: String = "1.2.2"
    override val author: String = "Avalon Media Card"

    override fun provideSerializers(): SerializersModule = SerializersModule {
        polymorphic(Action::class) {
            subclass(LoadMoreMediaList::class)
        }
        polymorphic(ServerAction::class) {
            subclass(LoadMoreMediaList::class)
        }
    }

    override fun onInitialize(context: PluginContext) {
        context.actions.bind<LoadMoreMediaList> { _, _ ->
            ActionResult.NoOp
        }
        registerSidebar(context)
        registerCollectionScreen(context)
        registerCustomListScreen(context)
        registerUserMediaListScreen(context)
    }

    private fun registerSidebar(context: PluginContext) {
        context.sidebars.onSidebar { userId ->
            if (userId == null) return@onSidebar flowOf(emptyList())

            val customListsFlow = context.userCustomLists.observeUserLists(userId)
            val collectionCountFlow = context.userMovies.observeUserMovies(userId)
                .map { items -> items.count { it.inCollection } }
                .distinctUntilChanged()

            combine(customListsFlow, collectionCountFlow) { lists, collectionCount ->
                val collectionItem = SidebarItem(
                    itemId = "collection",
                    title = context.i18n.t("sidebar.collection"),
                    iconName = "heart",
                    screen = Screen.MyCollection,
                    group = 1,
                    order = 0,
                    itemsCount = collectionCount
                )

                val customListItems = lists.mapIndexed { index, customList ->
                    SidebarItem(
                        itemId = "custom_list_${customList.id}",
                        title = customList.name,
                        iconName = "list",
                        screen = Screen.CustomList(
                            listId = customList.id,
                            title = customList.name
                        ),
                        group = 2,
                        order = index,
                        itemsCount = customList.itemCount
                    )
                }
                listOf(collectionItem) + customListItems
            }
        }
    }

    private fun registerCollectionScreen(context: PluginContext) {
        context.slots.declare<Screen.MyCollection>(listOf(SlotId.MediaGrid)) {
            listOf(LayoutNode(id, SlotId.MediaGrid))
        }
        context.slots.onScreen<Screen.MyCollection> { _, userId ->
            if (userId == null) return@onScreen ScreenSlots(emptyList(), emptyFlow())

            val keysFlow = context.userMovies.observeUserMovies(userId)
                .map { items -> items.filter { it.inCollection } }
                .distinctUntilChanged { old, new -> old.map { it.mediaId } == new.map { it.mediaId } }
                .map { collectionItems ->
                    collectionItems.map { item ->
                        val entityType = if (item.mediaType == MediaType.MOVIE) {
                            EntityType.MOVIE
                        } else {
                            EntityType.TV
                        }
                        MediaKey(
                            provider = MediaProvider.Tmdb,
                            type = entityType,
                            id = item.mediaId
                        )
                    }
                }
            buildMediaGridSlots(context, userId, "collection", keysFlow)
        }
    }

    private fun registerCustomListScreen(context: PluginContext) {
        context.slots.declare<Screen.CustomList>(listOf(SlotId.MediaGrid)) {
            listOf(LayoutNode(id, SlotId.MediaGrid))
        }
        context.slots.onScreen<Screen.CustomList> { screen, userId ->
            if (userId == null) return@onScreen ScreenSlots(emptyList(), emptyFlow())

            val listId = screen.listId
            val keysFlow = context.userCustomLists.observeListItems(listId).distinctUntilChanged()
            buildMediaGridSlots(context, userId, "custom_list_$listId", keysFlow)
        }
    }

    private fun registerUserMediaListScreen(context: PluginContext) {
        context.slots.declare<Screen.UserMediaList>(listOf(SlotId.MediaGrid)) {
            listOf(LayoutNode(id, SlotId.MediaGrid))
        }
        context.slots.onScreen<Screen.UserMediaList> { screen, userId ->
            if (userId == null) return@onScreen ScreenSlots(emptyList(), emptyFlow())

            val keysFlow = context.userMovies.observeUserMediaKeys(userId, screen.filter)
                .distinctUntilChanged()
            buildMediaGridSlots(context, userId, "user_media_list", keysFlow)
        }
    }

    private fun buildMediaGridSlots(
        context: PluginContext,
        userId: Uuid,
        gridId: String,
        keysFlow: Flow<List<MediaKey>>
    ): ScreenSlots {
        val flow = keysFlow
            .map { keys ->
                val gridItems = resolveGridItems(context, userId, keys)
                SlotUpdate(
                    slotId = SlotId.MediaGrid,
                    nodeId = id,
                    state = SlotState.Content(SlotData.Grid(id = gridId, items = gridItems))
                )
            }
            .onStart {
                emit(SlotUpdate(slotId = SlotId.MediaGrid, nodeId = id, state = SlotState.Loading()))
            }
        return ScreenSlots(
            layout = listOf(LayoutNode(id, SlotId.MediaGrid)),
            flow = flow.map { ScreenStreamEvent.Update(it) }
        )
    }

    private suspend fun resolveGridItems(
        context: PluginContext,
        userId: Uuid,
        keys: List<MediaKey>
    ): List<MovieCarouselItem> {
        val userSettings = suspendRunCatching {
            context.userGlobalSettings.getUserSettings(userId)
        }.getOrNull()
        val detailsMap = context.catalog.getMediaDetailsBatch(
            keys = keys,
            requireSeasons = false,
            requireVideos = false,
            language = userSettings.resolveTargetLanguage()
        )
        return keys.mapNotNull { key ->
            val details = detailsMap[key] ?: return@mapNotNull null
            val customized = details.withUserSettings(userSettings)
            MovieCarouselItem(
                key = key,
                title = customized.title,
                posterUrl = customized.posterUrl
            )
        }
    }
}
