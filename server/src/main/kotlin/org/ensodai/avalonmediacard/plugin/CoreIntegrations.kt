package org.ensodai.avalonmediacard.plugin

import io.ktor.client.HttpClient
import kotlin.time.Clock
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import org.ensodai.avalonmediacard.contract.model.MediaCatalog
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.model.UserMovieItem
import org.ensodai.avalonmediacard.contract.model.UserSettingsDto
import org.ensodai.avalonmediacard.contract.plugins.AffinityVectorStore
import org.ensodai.avalonmediacard.contract.plugins.DefaultPluginLogger
import org.ensodai.avalonmediacard.contract.plugins.GenreDictionaryProvider
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.PluginSettings
import org.ensodai.avalonmediacard.contract.plugins.ScreenSlots
import org.ensodai.avalonmediacard.contract.plugins.SlotUpdater
import org.ensodai.avalonmediacard.contract.plugins.SourceMappingProvider
import org.ensodai.avalonmediacard.contract.plugins.StreamRegistry
import org.ensodai.avalonmediacard.contract.plugins.TelemetryProvider
import org.ensodai.avalonmediacard.contract.plugins.UserCustomListProvider
import org.ensodai.avalonmediacard.contract.plugins.UserEpisodeProvider
import org.ensodai.avalonmediacard.contract.plugins.UserGlobalSettingsProvider
import org.ensodai.avalonmediacard.contract.plugins.UserMediaBindingProvider
import org.ensodai.avalonmediacard.contract.plugins.UserMovieProvider
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ActionNavigate
import org.ensodai.avalonmediacard.contract.slot.ActionOpenSources
import org.ensodai.avalonmediacard.contract.slot.ActionOpenUrl
import org.ensodai.avalonmediacard.contract.slot.ActionPlayVideo
import org.ensodai.avalonmediacard.contract.slot.ActionPreparePlayer
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.contract.slot.LayoutNode
import org.ensodai.avalonmediacard.contract.slot.RefreshIntegrationsCommand
import org.ensodai.avalonmediacard.contract.slot.SaveEpisodeProgressCommand
import org.ensodai.avalonmediacard.contract.slot.SaveMovieProgressCommand
import org.ensodai.avalonmediacard.contract.slot.ScreenStreamEvent
import org.ensodai.avalonmediacard.contract.slot.SearchQueryCommand
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.slot.UpdateIntegrationSettingCommand
import org.ensodai.avalonmediacard.contract.slot.UploadCustomTorrentCommand
import org.ensodai.avalonmediacard.contract.slot.UserAwareCommand
import org.ensodai.avalonmediacard.contract.slot.ValidationStatus
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.TmdbApi
import org.ensodai.avalonmediacard.plugin.playback.CorePlaybackSlotFactory
import org.ensodai.avalonmediacard.recommendation.RecommendationEngineRegistry
import org.ensodai.avalonmediacard.repository.SystemSettingsRepository
import org.ensodai.avalonmediacard.repository.UserExternalAuthRepository
import org.ensodai.avalonmediacard.repository.UserFeedCacheRepository
import org.ensodai.avalonmediacard.repository.UserIntegrationSettingsRepository
import org.ensodai.avalonmediacard.repository.UserSettingsRepository
import org.koin.core.annotation.Single

@Single
class CoreIntegrations(
    private val sharedHttpClient: HttpClient,
    private val catalog: MediaCatalog,
    private val userMovieProvider: UserMovieProvider,
    private val userEpisodeProvider: UserEpisodeProvider,
    private val userCustomLists: UserCustomListProvider,
    private val systemSettingsRepository: SystemSettingsRepository,
    private val tmdbApi: TmdbApi,
    private val userExternalAuthRepository: UserExternalAuthRepository,
    private val sourceMappingProvider: SourceMappingProvider,
    private val userMediaBindings: UserMediaBindingProvider,
    private val recommendationRegistry: RecommendationEngineRegistry,
    private val telemetryProvider: TelemetryProvider,
    private val affinityStore: AffinityVectorStore,
    private val genreDictionaryProvider: GenreDictionaryProvider,
    private val userFeedCacheRepository: UserFeedCacheRepository,
    private val userSettingsRepository: UserSettingsRepository
) {

    @Serializable
    data class ValidateTmdbToken(
        @SerialName("tmdb_read_token")
        val tmdbReadToken: String
    ) : ServerAction, UserAwareCommand {
        override var userId: Uuid? = null
    }

    private var tmdbValidationStatus = ValidationStatus.None
    private var tmdbValidationMessage: String? = null
    private var isTmdbSaveEnabled = true
    private var pluginContexts: Map<String, PluginContext> = emptyMap()

    lateinit var settings: PluginSettings
        private set

    fun initialize(
        changeEvents: MutableSharedFlow<String>,
        pluginContexts: MutableMap<String, PluginContext>,
        userIntegrationSettingsRepository: UserIntegrationSettingsRepository,
        streams: StreamRegistry,
        slotUpdater: SlotUpdater
    ) {
        this.pluginContexts = pluginContexts
        val coreSettings = PluginSettingsImpl("core", systemSettingsRepository, changeEvents)
        this.settings = coreSettings

        val coreContext = PluginContext(
            pluginDir = "",
            logger = DefaultPluginLogger("Core"),
            httpClient = sharedHttpClient,
            catalog = catalog,
            i18n = PluginI18nLoader.loadI18n(this::class.java.classLoader),
            userMovies = userMovieProvider,
            userEpisodes = userEpisodeProvider,
            userCustomLists = userCustomLists,
            settings = coreSettings,
            userSettings = UserPluginSettingsImpl("core", userIntegrationSettingsRepository),
            integrationManager = IntegrationSettingsManagerImpl(
                "core",
                systemSettingsRepository,
                userIntegrationSettingsRepository,
                userExternalAuthRepository,
                userSettingsRepository
            ),
            userMediaBindings = userMediaBindings,
            sourceMappings = sourceMappingProvider,
            updater = slotUpdater,
            streams = streams,
            recommendations = recommendationRegistry,
            telemetry = telemetryProvider,
            affinityStore = affinityStore,
            genreDictionary = genreDictionaryProvider,
            feedCache = userFeedCacheRepository,
            userGlobalSettings = object : UserGlobalSettingsProvider {
                override suspend fun getUserSettings(userId: Uuid): UserSettingsDto? =
                    userSettingsRepository.getUserSettings(userId)
            }
        )
        pluginContexts["core"] = coreContext
        setupPlayButtonSlots(coreContext)
        setupValidateTmdbCommand(coreContext, changeEvents)
        setupProgressCommands(coreContext)
    }

    private fun setupPlayButtonSlots(coreContext: PluginContext) {
        val playbackSlotFactory = CorePlaybackSlotFactory("core", coreContext)
        val playButtonsLayout = listOf(LayoutNode("core", SlotId.PlayButtons))

        coreContext.slots.declare<Screen.MovieDetails>(listOf(SlotId.PlayButtons)) { playButtonsLayout }
        coreContext.slots.onScreen<Screen.MovieDetails> { screen, userId ->
            val locale = if (userId != null) userSettingsRepository.getUserLocale(userId) else "ru"
            ScreenSlots(
                layout = playButtonsLayout,
                flow = playbackSlotFactory.buildPlayButtonsFlow(screen.key, userId, isTvShow = false, locale = locale)
                    .map { ScreenStreamEvent.Update(it) }
            )
        }

        coreContext.slots.declare<Screen.TvShowDetails>(listOf(SlotId.PlayButtons)) { playButtonsLayout }
        coreContext.slots.onScreen<Screen.TvShowDetails> { screen, userId ->
            val locale = if (userId != null) userSettingsRepository.getUserLocale(userId) else "ru"
            ScreenSlots(
                layout = playButtonsLayout,
                flow = playbackSlotFactory.buildPlayButtonsFlow(screen.key, userId, isTvShow = true, locale = locale)
                    .map { ScreenStreamEvent.Update(it) }
            )
        }
    }

    private fun setupValidateTmdbCommand(coreContext: PluginContext, changeEvents: MutableSharedFlow<String>) {
        coreContext.actions.bind<ValidateTmdbToken> { cmd, userId ->
            val locale = userId?.let { userSettingsRepository.getUserLocale(it) } ?: "ru"
            val isEn = locale.startsWith("en", ignoreCase = true)

            updateTmdbValidation(
                ValidationStatus.Pending,
                pickLocale(isEn, "Checking token...", "Проверяем токен..."),
                false
            )
            changeEvents.emit("plugin:core:tmdb_read_token")

            val isValid = tmdbApi.validateToken(cmd.tmdbReadToken)
            if (isValid) {
                systemSettingsRepository.saveSetting("tmdb_read_token", cmd.tmdbReadToken)
                tmdbApi.resetClient()
                updateTmdbValidation(
                    ValidationStatus.Success,
                    pickLocale(isEn, "Token verified and saved!", "Токен успешно проверен и сохранен!"),
                    true
                )
            } else {
                updateTmdbValidation(
                    ValidationStatus.Error,
                    pickLocale(isEn, "Invalid token or network error", "Неверный токен или нет сети"),
                    false
                )
            }
            changeEvents.emit("plugin:core:tmdb_read_token")
            ActionResult.NoOp
        }
    }

    private fun updateTmdbValidation(status: ValidationStatus, message: String, saveEnabled: Boolean) {
        tmdbValidationStatus = status
        tmdbValidationMessage = message
        isTmdbSaveEnabled = saveEnabled
    }

    private fun pickLocale(isEn: Boolean, en: String, ru: String): String = if (isEn) en else ru

    private fun setupProgressCommands(coreContext: PluginContext) {
        coreContext.actions.bind<SaveEpisodeProgressCommand> { cmd, userId ->
            if (userId != null) {
                coreContext.userEpisodes.saveEpisodeProgress(
                    userId = userId,
                    mediaId = cmd.mediaId,
                    season = cmd.season,
                    episode = cmd.episode,
                    progressSeconds = cmd.progressSeconds,
                    durationSeconds = cmd.durationSeconds,
                    isWatched = cmd.isWatched
                )
                coreContext.userMovies.notifyUpdate()
            }
            ActionResult.NoOp
        }

        coreContext.actions.bind<SaveMovieProgressCommand> { cmd, userId ->
            if (userId != null) {
                val existing = coreContext.userMovies.getUserMovies(userId).find { it.mediaId == cmd.mediaId }
                val updated = buildMovieProgressUpdate(existing, cmd, userId)
                val _ = coreContext.userMovies.updateUserMovie(updated)
            }
            ActionResult.NoOp
        }
    }

    private fun buildMovieProgressUpdate(
        existing: UserMovieItem?,
        cmd: SaveMovieProgressCommand,
        userId: Uuid
    ): UserMovieItem {
        val now = Clock.System.now()
        return existing?.copy(
            progressSeconds = cmd.progressSeconds,
            durationSeconds = cmd.durationSeconds,
            status = if (cmd.isWatched) MediaStatus.COMPLETED else existing.status,
            lastWatchedAt = now
        ) ?: UserMovieItem(
            id = Uuid.random(),
            userId = userId,
            catalogId = "tmdb",
            mediaId = cmd.mediaId,
            mediaType = MediaType.MOVIE,
            status = if (cmd.isWatched) MediaStatus.COMPLETED else MediaStatus.WATCHING,
            progressSeconds = cmd.progressSeconds,
            durationSeconds = cmd.durationSeconds,
            lastWatchedAt = now
        )
    }

    suspend fun searchSources(key: MediaKey, userId: Uuid, forceRefresh: Boolean = false) {
        if (forceRefresh) {
            userMediaBindings.deleteAllBindings(userId, key.id)
        }
        emitSourcesForAllPlugins(pluginContexts, key, userId)
    }

    fun provideSerializers(): SerializersModule {
        return SerializersModule {
            polymorphic(Action::class) {
                subclass(ActionNavigate::class)
                subclass(ActionPlayVideo::class)
                subclass(ActionPreparePlayer::class)
                subclass(ActionOpenSources::class)
                subclass(ActionOpenUrl::class)
                subclass(SaveEpisodeProgressCommand::class)
                subclass(SaveMovieProgressCommand::class)
                subclass(SearchQueryCommand::class)
                subclass(RefreshIntegrationsCommand::class)
                subclass(UpdateIntegrationSettingCommand::class)
                subclass(ValidateTmdbToken::class)
                subclass(UploadCustomTorrentCommand::class)
            }
            polymorphic(ServerAction::class) {
                subclass(ValidateTmdbToken::class)
                subclass(SaveEpisodeProgressCommand::class)
                subclass(SaveMovieProgressCommand::class)
                subclass(SearchQueryCommand::class)
                subclass(RefreshIntegrationsCommand::class)
                subclass(UpdateIntegrationSettingCommand::class)
                subclass(UploadCustomTorrentCommand::class)
            }
        }
    }
}
