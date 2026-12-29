package org.ensodai.avalonmediacard.plugins.mediadetails

import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.serialization.modules.PolymorphicModuleBuilder
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.i18n.PluginI18n
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.resolveTargetLanguage
import org.ensodai.avalonmediacard.contract.plugins.AvalonPlugin
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.ScreenSlots
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.contract.slot.CreateCustomListCommand
import org.ensodai.avalonmediacard.contract.slot.LayoutNode
import org.ensodai.avalonmediacard.contract.slot.MarkSeasonWatchedCommand
import org.ensodai.avalonmediacard.contract.slot.RateEpisodeCommand
import org.ensodai.avalonmediacard.contract.slot.ScreenStreamEvent
import org.ensodai.avalonmediacard.contract.slot.SelectSeasonCommand
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.contract.slot.SetRatingCommand
import org.ensodai.avalonmediacard.contract.slot.SetStatusCommand
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.slot.SlotUpdate
import org.ensodai.avalonmediacard.contract.slot.ToggleCollectionCommand
import org.ensodai.avalonmediacard.contract.slot.ToggleCustomListCommand
import org.ensodai.avalonmediacard.contract.slot.ToggleEpisodeWatchedCommand
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.GetMediaDetailsUseCase
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.GetRecommendationsUseCase
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.GetSeasonDetailsUseCase
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.GetSimilarUseCase
import org.ensodai.avalonmediacard.plugins.mediadetails.domain.MediaDetailsRepositoryImpl
import org.ensodai.avalonmediacard.plugins.mediadetails.presentation.MediaDetailsSlotFactory
import org.ensodai.avalonmediacard.plugins.mediadetails.presentation.MediaDetailsStateManager
import org.ensodai.avalonmediacard.plugins.mediadetails.useractions.RetryLoadMediaDetailsCommand
import org.ensodai.avalonmediacard.plugins.mediadetails.useractions.UserActionsSlotFactory
import org.ensodai.avalonmediacard.plugins.mediadetails.useractions.UserActionsStateManager

class MediaDetailsPlugin : AvalonPlugin {
    override val id: String = "org.ensodai.mediadetails"
    override val name: String = "Детали Медиа и Виджеты"
    override val version: String = "1.2.3"
    override val author: String = "Avalon Media Card"

    override fun provideSerializers(): SerializersModule = SerializersModule {
        polymorphic(Action::class) { registerActionSubclasses() }
        polymorphic(ServerAction::class) { registerServerActionSubclasses() }
    }

    override fun onInitialize(context: PluginContext) {
        val repository = MediaDetailsRepositoryImpl(context)
        val stateManager = MediaDetailsStateManager(
            scope = context.scope,
            getMediaDetailsUseCase = GetMediaDetailsUseCase(repository),
            getRecommendationsUseCase = GetRecommendationsUseCase(repository),
            getSimilarUseCase = GetSimilarUseCase(repository),
            getSeasonDetailsUseCase = GetSeasonDetailsUseCase(repository)
        )
        val slotFactory = MediaDetailsSlotFactory(id, stateManager, context.i18n, context.genreDictionary)
        val userActionsStateManager = UserActionsStateManager(
            scope = context.scope,
            userMovieProvider = context.userMovies,
            userCustomListProvider = context.userCustomLists,
            catalog = context.catalog
        )
        val userActionsSlotFactory = UserActionsSlotFactory(id, userActionsStateManager, context.i18n)

        registerScreens(context, slotFactory, userActionsSlotFactory)
        registerActions(context, stateManager, userActionsStateManager)
    }

    private fun registerScreens(
        context: PluginContext,
        slotFactory: MediaDetailsSlotFactory,
        userActionsSlotFactory: UserActionsSlotFactory
    ) {
        val movieDetailsSlots = listOf(
            SlotId.Header, SlotId.Description, SlotId.Cast, SlotId.Carousels,
            SlotId.CollectionButtons, SlotId.UserActions
        )
        val tvDetailsSlots = movieDetailsSlots + SlotId.TvSeasons

        context.slots.declare<Screen.MovieDetails>(movieDetailsSlots) { userId ->
            buildMediaManifestLayout(id, context.i18n, isTvShow = false, userId = userId)
        }
        context.slots.onScreen<Screen.MovieDetails> { screen, userId ->
            buildDetailScreenSlots(context, slotFactory, userActionsSlotFactory, screen.key, userId, isTvShow = false)
        }

        context.slots.declare<Screen.TvShowDetails>(tvDetailsSlots) { userId ->
            buildMediaManifestLayout(id, context.i18n, isTvShow = true, userId = userId)
        }
        context.slots.onScreen<Screen.TvShowDetails> { screen, userId ->
            buildDetailScreenSlots(context, slotFactory, userActionsSlotFactory, screen.key, userId, isTvShow = true)
        }

        context.slots.onScreen<Screen.MediaList> { screen, userId ->
            buildMediaListScreenSlots(id, context, slotFactory, screen, userId)
        }
    }

    private suspend fun buildDetailScreenSlots(
        context: PluginContext,
        slotFactory: MediaDetailsSlotFactory,
        userActionsSlotFactory: UserActionsSlotFactory,
        key: MediaKey,
        userId: Uuid?,
        isTvShow: Boolean
    ): ScreenSlots {
        val promises = mutableMapOf<SlotId, Flow<SlotUpdate>>()
        val layout = mutableListOf<LayoutNode>()

        fun add(slotId: SlotId, nodeId: String, flow: Flow<SlotUpdate>, title: String? = null) {
            promises[slotId] = flow
            layout.add(LayoutNode(nodeId, slotId, title))
        }

        add(SlotId.Header, id, slotFactory.buildHeaderFlow(key, userId, context.userGlobalSettings))
        add(SlotId.Description, id, slotFactory.buildDescriptionFlow(key, userId, context.userGlobalSettings))
        add(
            SlotId.Cast,
            id,
            slotFactory.buildCastFlow(key, userId, context.userGlobalSettings),
            title = context.i18n.t("details.cast_title")
        )

        promises[SlotId.Carousels] = merge(
            slotFactory.buildRecommendationsFlow(key, userId, context.userGlobalSettings),
            slotFactory.buildSimilarFlow(key, userId, context.userGlobalSettings)
        )
        val similarKey = if (isTvShow) "details.similar_tv" else "details.similar_movies"
        layout.add(LayoutNode("${id}_recs", SlotId.Carousels, title = context.i18n.t("details.recommendations")))
        layout.add(LayoutNode("${id}_similar", SlotId.Carousels, title = context.i18n.t(similarKey)))

        if (isTvShow) {
            val seasonsFlow = slotFactory.buildTvSeasonsFlow(
                key,
                userId,
                context.userMovies,
                context.userGlobalSettings
            )
            add(SlotId.TvSeasons, "${id}_seasons", seasonsFlow)
        }
        if (userId != null) {
            add(SlotId.CollectionButtons, id, userActionsSlotFactory.buildCollectionButtonsFlow(key, userId))
            add(SlotId.UserActions, id, userActionsSlotFactory.buildUserActionsFlow(key, userId))
        }
        return ScreenSlots(
            layout = layout,
            flow = promises.values.merge().map { ScreenStreamEvent.Update(it) }
        )
    }

    private fun registerActions(
        context: PluginContext,
        stateManager: MediaDetailsStateManager,
        userActionsStateManager: UserActionsStateManager
    ) {
        registerMediaContentActions(context, stateManager)
        registerUserLibraryActions(context, userActionsStateManager)
    }

    private fun registerMediaContentActions(context: PluginContext, stateManager: MediaDetailsStateManager) {
        context.actions.bind<LoadMoreRecommendations> { cmd, userId ->
            stateManager.loadMoreRecommendations(cmd.key, cmd.page, language = resolvePluginLanguage(context, userId))
            ActionResult.NoOp
        }
        context.actions.bind<LoadMoreSimilar> { cmd, userId ->
            stateManager.loadMoreSimilar(cmd.key, cmd.page, language = resolvePluginLanguage(context, userId))
            ActionResult.NoOp
        }
        context.actions.bind<SelectSeasonCommand> { cmd, userId ->
            stateManager.loadSeasonDetails(cmd.key, cmd.seasonNumber, language = resolvePluginLanguage(context, userId))
            ActionResult.NoOp
        }
        context.actions.bind<RetryLoadMediaDetailsCommand> { cmd, userId ->
            stateManager.loadMediaDetailsInitial(
                cmd.key,
                force = true,
                language = resolvePluginLanguage(context, userId)
            )
            ActionResult.NoOp
        }
    }

    private fun registerUserLibraryActions(context: PluginContext, userActionsStateManager: UserActionsStateManager) {
        registerUserMediaActions(context, userActionsStateManager)
        registerUserEpisodeAndSeasonActions(context, userActionsStateManager)
    }

    private fun registerUserMediaActions(context: PluginContext, userActionsStateManager: UserActionsStateManager) {
        context.actions.bind<ToggleCollectionCommand> { cmd, userId ->
            if (userId != null) userActionsStateManager.toggleCollection(userId, cmd.key, cmd.inCollection)
            ActionResult.NoOp
        }
        context.actions.bind<SetRatingCommand> { cmd, userId ->
            if (userId != null) userActionsStateManager.setRating(userId, cmd.key, cmd.rating)
            ActionResult.NoOp
        }
        context.actions.bind<SetStatusCommand> { cmd, userId ->
            if (userId != null) userActionsStateManager.setStatus(userId, cmd.key, cmd.status)
            ActionResult.NoOp
        }
        context.actions.bind<ToggleCustomListCommand> { cmd, userId ->
            if (userId != null) userActionsStateManager.toggleCustomList(userId, cmd.key, cmd.listId)
            ActionResult.NoOp
        }
        context.actions.bind<CreateCustomListCommand> { cmd, userId ->
            if (userId != null) userActionsStateManager.createCustomList(userId, cmd.key, cmd.listName)
            ActionResult.NoOp
        }
    }

    private fun registerUserEpisodeAndSeasonActions(
        context: PluginContext,
        userActionsStateManager: UserActionsStateManager
    ) {
        context.actions.bind<MarkSeasonWatchedCommand> { cmd, userId ->
            if (userId != null) {
                userActionsStateManager.markSeasonWatched(userId, cmd.key, cmd.seasonNumber, cmd.isWatched)
            }
            ActionResult.NoOp
        }
        context.actions.bind<ToggleEpisodeWatchedCommand> { cmd, userId ->
            if (userId != null) {
                userActionsStateManager.toggleEpisodeWatched(
                    userId, cmd.key, cmd.seasonNumber, cmd.episodeNumber, cmd.isWatched
                )
            }
            ActionResult.NoOp
        }
        context.actions.bind<RateEpisodeCommand> { cmd, userId ->
            if (userId != null) {
                userActionsStateManager.rateEpisode(userId, cmd.key, cmd.seasonNumber, cmd.episodeNumber, cmd.rating)
            }
            ActionResult.NoOp
        }
    }
}

private fun PolymorphicModuleBuilder<Action>.registerActionSubclasses() {
    subclass(ToggleCollectionCommand::class)
    subclass(SetRatingCommand::class)
    subclass(SetStatusCommand::class)
    subclass(ToggleCustomListCommand::class)
    subclass(CreateCustomListCommand::class)
    subclass(LoadMoreRecommendations::class)
    subclass(LoadMoreSimilar::class)
    subclass(SelectSeasonCommand::class)
    subclass(MarkSeasonWatchedCommand::class)
    subclass(ToggleEpisodeWatchedCommand::class)
    subclass(RateEpisodeCommand::class)
    subclass(RetryLoadMediaDetailsCommand::class)
}

private fun PolymorphicModuleBuilder<ServerAction>.registerServerActionSubclasses() {
    subclass(ToggleCollectionCommand::class)
    subclass(SetRatingCommand::class)
    subclass(SetStatusCommand::class)
    subclass(ToggleCustomListCommand::class)
    subclass(CreateCustomListCommand::class)
    subclass(LoadMoreRecommendations::class)
    subclass(LoadMoreSimilar::class)
    subclass(SelectSeasonCommand::class)
    subclass(MarkSeasonWatchedCommand::class)
    subclass(ToggleEpisodeWatchedCommand::class)
    subclass(RateEpisodeCommand::class)
    subclass(RetryLoadMediaDetailsCommand::class)
}

private suspend fun buildMediaManifestLayout(
    pluginId: String,
    i18n: PluginI18n,
    isTvShow: Boolean,
    userId: Uuid?
): List<LayoutNode> = buildList {
    add(LayoutNode(pluginId, SlotId.Header))
    add(LayoutNode(pluginId, SlotId.Description))
    add(LayoutNode(pluginId, SlotId.Cast, title = i18n.t("details.cast_title")))
    add(LayoutNode("${pluginId}_recs", SlotId.Carousels, title = i18n.t("details.recommendations")))
    val similarKey = if (isTvShow) "details.similar_tv" else "details.similar_movies"
    add(LayoutNode("${pluginId}_similar", SlotId.Carousels, title = i18n.t(similarKey)))
    if (isTvShow) add(LayoutNode("${pluginId}_seasons", SlotId.TvSeasons))
    if (userId != null) {
        add(LayoutNode(pluginId, SlotId.CollectionButtons))
        add(LayoutNode(pluginId, SlotId.UserActions))
    }
}

private suspend fun resolvePluginLanguage(context: PluginContext, userId: Uuid?): String {
    val userSettings = userId?.let { id ->
        suspendRunCatching { context.userGlobalSettings.getUserSettings(id) }.getOrNull()
    }
    return userSettings.resolveTargetLanguage()
}

private fun buildMediaListScreenSlots(
    pluginId: String,
    context: PluginContext,
    slotFactory: MediaDetailsSlotFactory,
    screen: Screen.MediaList,
    userId: Uuid?
): ScreenSlots {
    val promises = mutableMapOf<SlotId, Flow<SlotUpdate>>()
    val layout = mutableListOf<LayoutNode>()
    when (screen.listType) {
        "recommendations" -> {
            promises[SlotId.MediaGrid] =
                slotFactory.buildRecommendationsGridFlow(screen.key, userId, context.userGlobalSettings)
            layout.add(LayoutNode("${pluginId}_recs_grid", SlotId.MediaGrid))
        }
        "similar" -> {
            promises[SlotId.MediaGrid] =
                slotFactory.buildSimilarGridFlow(screen.key, userId, context.userGlobalSettings)
            layout.add(LayoutNode("${pluginId}_similar_grid", SlotId.MediaGrid))
        }
    }
    return ScreenSlots(
        layout = layout,
        flow = promises.values.merge().map { ScreenStreamEvent.Update(it) }
    )
}
