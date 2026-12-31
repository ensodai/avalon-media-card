package org.ensodai.avalonmediacard.plugins.homefeed

import kotlinx.coroutines.flow.flow
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import org.ensodai.avalonmediacard.contract.plugins.AvalonPlugin
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.contract.slot.LayoutNode
import org.ensodai.avalonmediacard.contract.slot.SearchQueryCommand
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.plugins.homefeed.domain.ActiveSectionLookup
import org.ensodai.avalonmediacard.plugins.homefeed.domain.DynamicFeedStateManager
import org.ensodai.avalonmediacard.plugins.homefeed.domain.FeedSectionState
import org.ensodai.avalonmediacard.plugins.homefeed.domain.SectionId
import org.ensodai.avalonmediacard.plugins.homefeed.domain.SectionOwner
import org.ensodai.avalonmediacard.plugins.homefeed.domain.resolveDisplaySettings
import org.ensodai.avalonmediacard.plugins.homefeed.presentation.HomeFeedSlotFactory
import org.ensodai.avalonmediacard.plugins.homefeed.presentation.SEARCH_RESULTS_NODE_ID
import org.ensodai.avalonmediacard.plugins.homefeed.presentation.SearchSlotFactory
import org.ensodai.avalonmediacard.plugins.homefeed.presentation.buildHomeSidebarItems

class HomeFeedPlugin : AvalonPlugin {
    override val id: String = "org.ensodai.homefeed"
    override val name: String = "Главный экран и Оркестрация"
    override val version: String = "2.2.2"
    override val author: String = "Avalon Media Card"

    override fun provideSerializers(): SerializersModule = SerializersModule {
        polymorphic(Action::class) {
            subclass(LoadMoreDynamicSection::class)
            subclass(RetryLoadDynamicSection::class)
            subclass(LoadMoreSearchPageCommand::class)
        }
        polymorphic(ServerAction::class) {
            subclass(LoadMoreDynamicSection::class)
            subclass(RetryLoadDynamicSection::class)
            subclass(LoadMoreSearchPageCommand::class)
        }
    }

    override fun onInitialize(context: PluginContext) {
        val stateManager = DynamicFeedStateManager(context)
        val tabSlotFactory = HomeFeedSlotFactory(context, stateManager)
        val searchSlotFactory = SearchSlotFactory(context)

        context.sidebars.onSidebar { _ -> flow { emit(buildHomeSidebarItems(context)) } }

        registerTabScreens(context, tabSlotFactory)
        registerSearchScreen(context, searchSlotFactory)
        registerActions(context, stateManager, searchSlotFactory)
    }

    private fun registerTabScreens(context: PluginContext, tabSlotFactory: HomeFeedSlotFactory) {
        val dashboardSlots = listOf(
            SlotId.HeroBanner,
            SlotId.CarouselBackdrops,
            SlotId.Exploration,
            SlotId.Carousels,
            SlotId.Banner
        )
        val feedSlots = listOf(SlotId.HeroBanner, SlotId.Carousels, SlotId.Banner)

        context.slots.declare<Screen.Dashboard>(
            slots = dashboardSlots,
            manifestLayout = { userId -> tabSlotFactory.buildManifestLayout(userId, "dashboard") }
        )
        context.slots.onScreen<Screen.Dashboard> { _, userId -> tabSlotFactory.buildTabSlots(userId, "dashboard") }

        context.slots.declare<Screen.Movies>(
            slots = feedSlots,
            manifestLayout = { userId -> tabSlotFactory.buildManifestLayout(userId, "movies") }
        )
        context.slots.onScreen<Screen.Movies> { _, userId -> tabSlotFactory.buildTabSlots(userId, "movies") }

        context.slots.declare<Screen.TvShows>(
            slots = feedSlots,
            manifestLayout = { userId -> tabSlotFactory.buildManifestLayout(userId, "tv_shows") }
        )
        context.slots.onScreen<Screen.TvShows> { _, userId -> tabSlotFactory.buildTabSlots(userId, "tv_shows") }

        context.slots.declare<Screen.Trends>(
            slots = feedSlots,
            manifestLayout = { userId -> tabSlotFactory.buildManifestLayout(userId, "trends") }
        )
        context.slots.onScreen<Screen.Trends> { _, userId -> tabSlotFactory.buildTabSlots(userId, "trends") }
    }

    private fun registerSearchScreen(context: PluginContext, searchSlotFactory: SearchSlotFactory) {
        context.slots.declare<Screen.Search>(
            slots = listOf(SlotId.SearchResults),
            manifestLayout = { listOf(LayoutNode(SEARCH_RESULTS_NODE_ID, SlotId.SearchResults)) }
        )
        context.slots.onScreen<Screen.Search> { screen, userId ->
            searchSlotFactory.buildSearchSlots(screen, userId)
        }
    }

    private fun registerActions(
        context: PluginContext,
        stateManager: DynamicFeedStateManager,
        searchSlotFactory: SearchSlotFactory
    ) {
        context.actions.bind<SearchQueryCommand> { cmd, userId ->
            searchSlotFactory.updateQuery(userId, cmd.query)
            ActionResult.NoOp
        }

        context.actions.bind<LoadMoreSearchPageCommand> { _, userId ->
            searchSlotFactory.loadNextPage(userId)
            ActionResult.NoOp
        }

        context.actions.bind<LoadMoreDynamicSection> { cmd, userId ->
            if (userId != null) {
                val targetLang = context.resolveDisplaySettings(userId).targetLanguage
                val owner = SectionOwner.Authenticated(userId)
                val lookup = stateManager.findActiveSection(SectionId(cmd.sectionId), owner, targetLang)
                if (lookup is ActiveSectionLookup.Found) {
                    stateManager.loadDynamicSectionPage(lookup.section, cmd.page, owner, targetLang)
                }
            }
            ActionResult.NoOp
        }

        context.actions.bind<RetryLoadDynamicSection> { cmd, userId ->
            if (userId != null) {
                val targetLang = context.resolveDisplaySettings(userId).targetLanguage
                val owner = SectionOwner.Authenticated(userId)
                val sectionId = SectionId(cmd.sectionId)
                val lookup = stateManager.findActiveSection(sectionId, owner, targetLang)
                if (lookup is ActiveSectionLookup.Found) {
                    val stateFlow = stateManager.getDynamicSectionState(sectionId, owner, targetLang)
                    stateFlow.value = FeedSectionState.Loading
                    stateManager.loadDynamicSectionInitial(lookup.section, owner, targetLang)
                }
            }
            ActionResult.NoOp
        }
    }
}
