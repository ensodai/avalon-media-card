package org.ensodai.avalonmediacard.plugins.torrserver

import kotlinx.coroutines.flow.flow
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.plugins.AvalonPlugin
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.PluginLogger
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.contract.slot.UploadCustomTorrentCommand
import org.ensodai.avalonmediacard.plugins.torrserver.data.network.TorrServerApiClient
import org.ensodai.avalonmediacard.plugins.torrserver.data.repository.SearchRepositoryImpl
import org.ensodai.avalonmediacard.plugins.torrserver.data.repository.SettingsRepositoryImpl
import org.ensodai.avalonmediacard.plugins.torrserver.data.repository.TorrServerRepositoryImpl
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrHash
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrMediaId
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalEntityType
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalFileBytes
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalHash
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalInt
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalMediaId
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalUserId
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrText
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrUrl
import org.ensodai.avalonmediacard.plugins.torrserver.domain.repository.TorrServerRepository
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.playback.HandleOpenTorrentInspectorCommandUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.playback.HandleRemapTorrentFileCommandUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.playback.HandleUploadCustomTorrentCommandUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.playback.ResolveInspectorStreamUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.playback.ResolveRemappedStreamUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.search.SearchTorrentsUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.settings.SaveJackettSettingsUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.settings.SaveProwlarrSettingsUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.settings.SaveTorrServerSettingsUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.settings.TestJackettConnectionUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.settings.TestProwlarrConnectionUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.settings.TestTorrServerConnectionUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.torrent.GetMappedStreamsUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.torrent.InspectAndMapTorrentUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.torrent.PrepareStreamUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.torrent.RemapTorrentUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.torrent.TorrentInspectionRequest
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.torrent.TorrentInspectionTarget
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.TorrServerActionHandlers
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.TorrServerActionRegistry
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.TorrServerScreenRegistry
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.TorrServerSettingsHandlers
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.TorrServerTestHandlers
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.TorrServerTorrentHandlers
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.ValidationStateStoreImpl
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.OpenTorrentInspectorCommand
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.RemapTorrentFileCommand
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.ResetMappingCommand
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.SaveJackettSettingsCommand
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.SaveProwlarrSettingsCommand
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.SaveTorrServerSettingsCommand
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.SelectEpisodeCommand
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.TestJackettConnectionCommand
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.TestProwlarrConnectionCommand
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.TestTorrServerConnectionCommand
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.playback.PlaybackScreenPresenter
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.settings.IntegrationsScreenPresenter

class TorrServerPlugin : AvalonPlugin {

    override val id: String = "torrserver-plugin"
    override val name: String = "Торренты"
    override val version: String = "1.3.3"
    override val author: String = "Avalon Media Card"

    private lateinit var logger: PluginLogger

    override fun provideSerializers(): SerializersModule = SerializersModule {
        polymorphic(Action::class) {
            subclass(OpenTorrentInspectorCommand::class)
            subclass(RemapTorrentFileCommand::class)
            subclass(ResetMappingCommand::class)
            subclass(SelectEpisodeCommand::class)
            subclass(TestProwlarrConnectionCommand::class)
            subclass(TestJackettConnectionCommand::class)
            subclass(TestTorrServerConnectionCommand::class)
            subclass(SaveTorrServerSettingsCommand::class)
            subclass(SaveProwlarrSettingsCommand::class)
            subclass(SaveJackettSettingsCommand::class)
        }
        polymorphic(ServerAction::class) {
            subclass(OpenTorrentInspectorCommand::class)
            subclass(RemapTorrentFileCommand::class)
            subclass(ResetMappingCommand::class)
            subclass(SelectEpisodeCommand::class)
            subclass(TestProwlarrConnectionCommand::class)
            subclass(TestJackettConnectionCommand::class)
            subclass(TestTorrServerConnectionCommand::class)
            subclass(SaveTorrServerSettingsCommand::class)
            subclass(SaveProwlarrSettingsCommand::class)
            subclass(SaveJackettSettingsCommand::class)
            subclass(UploadCustomTorrentCommand::class)
        }
    }

    override fun onInitialize(context: PluginContext) {
        logger = context.logger

        val torrServerApi = TorrServerApiClient(context, context.httpClient, logger)
        val torrServerRepository = TorrServerRepositoryImpl(torrServerApi)
        val mappedStreamsUseCase = GetMappedStreamsUseCase(context, torrServerRepository)
        val inspectUseCase = InspectAndMapTorrentUseCase(context, torrServerRepository)

        registerStreamHandlers(context, torrServerRepository, mappedStreamsUseCase, inspectUseCase)
        TorrServerScreenRegistry.register(
            context = context,
            pluginId = id,
            playbackPresenter = PlaybackScreenPresenter(id, context),
            settingsPresenter = IntegrationsScreenPresenter(id, context)
        )
        registerActions(context, torrServerRepository, mappedStreamsUseCase, inspectUseCase)

        logger.info("Плагин TorrServer & Jackett успешно инициализирован! \uD83C\uDF45")
    }

    private fun registerStreamHandlers(
        context: PluginContext,
        torrServerRepository: TorrServerRepository,
        mappedStreamsUseCase: GetMappedStreamsUseCase,
        inspectUseCase: InspectAndMapTorrentUseCase
    ) {
        val searchUseCase = SearchTorrentsUseCase(context, SearchRepositoryImpl(context))
        val prepareStreamUseCase = PrepareStreamUseCase(context, torrServerRepository)

        context.streams.onMedia { key, season, episode, userId ->
            val user = userId?.let(TorrOptionalUserId::Identified) ?: TorrOptionalUserId.Anonymous
            val seasonOpt = season?.let(TorrOptionalInt::Present) ?: TorrOptionalInt.Absent
            val episodeOpt = episode?.let(TorrOptionalInt::Present) ?: TorrOptionalInt.Absent
            flow { searchUseCase.execute(key, seasonOpt, episodeOpt, user).forEach { emit(it) } }
        }
        context.streams.onPrepare { stream, userId ->
            val user = userId?.let(TorrOptionalUserId::Identified) ?: TorrOptionalUserId.Anonymous
            prepareStreamUseCase.execute(stream, user)
        }
        context.streams.onPlaylist { key, sourceId, userId ->
            val user = userId?.let(TorrOptionalUserId::Identified) ?: TorrOptionalUserId.Anonymous
            val hash = resolvePlaylistHash(context, key, sourceId, user, inspectUseCase)
            mappedStreamsUseCase.execute(key, TorrOptionalHash.Present(TorrHash(hash)), user)
        }
    }

    private suspend fun resolvePlaylistHash(
        context: PluginContext,
        key: org.ensodai.avalonmediacard.contract.model.MediaKey,
        sourceId: String,
        user: TorrOptionalUserId,
        inspectUseCase: InspectAndMapTorrentUseCase
    ): String {
        if (!sourceId.startsWith("magnet:") && !sourceId.startsWith("http")) return sourceId
        val metadata = suspendRunCatching { context.catalog.getMediaDetails(key) }.getOrElse { e ->
            logger.warn("TorrServerPlugin: Failed to load metadata for ${key.id}: ${e.message.orEmpty()}")
            null
        }
        val _ = inspectUseCase.execute(
            TorrentInspectionRequest(
                magnetUrl = TorrUrl(sourceId),
                title = TorrText(metadata?.title.orEmpty()),
                torrentFileBytes = TorrOptionalFileBytes.Absent,
                target = TorrentInspectionTarget(
                    mediaId = TorrOptionalMediaId.Present(TorrMediaId(key.id)),
                    mediaType = TorrOptionalEntityType.Present(key.type),
                    user = user,
                    targetSeason = TorrOptionalInt.Absent,
                    targetEpisode = TorrOptionalInt.Absent
                )
            )
        )
        val rawUserId = (user as? TorrOptionalUserId.Identified)?.userId
        val binding = rawUserId?.let { context.userMediaBindings.getActiveBinding(it, key.id) }
        return binding?.sourceId ?: sourceId
    }

    private fun registerActions(
        context: PluginContext,
        torrServerRepository: TorrServerRepository,
        mappedStreamsUseCase: GetMappedStreamsUseCase,
        inspectUseCase: InspectAndMapTorrentUseCase
    ) {
        val settingsRepository = SettingsRepositoryImpl(context)
        val validationStore = ValidationStateStoreImpl()
        val remapUseCase = RemapTorrentUseCase(context)
        val resolveInspectorStream = ResolveInspectorStreamUseCase(context, mappedStreamsUseCase)
        val resolveRemappedStream = ResolveRemappedStreamUseCase(context, mappedStreamsUseCase)

        TorrServerActionRegistry.register(
            context = context,
            handlers = TorrServerActionHandlers(
                tests = TorrServerTestHandlers(
                    testProwlarr = TestProwlarrConnectionUseCase(context, context.httpClient, validationStore),
                    testJackett = TestJackettConnectionUseCase(context, context.httpClient, validationStore),
                    testTorrServer = TestTorrServerConnectionUseCase(context, torrServerRepository, validationStore)
                ),
                settings = TorrServerSettingsHandlers(
                    saveTorrServerSettings = SaveTorrServerSettingsUseCase(context, settingsRepository),
                    saveProwlarrSettings = SaveProwlarrSettingsUseCase(context, settingsRepository),
                    saveJackettSettings = SaveJackettSettingsUseCase(context, settingsRepository)
                ),
                torrents = TorrServerTorrentHandlers(
                    handleOpenTorrentInspector = HandleOpenTorrentInspectorCommandUseCase(
                        inspectUseCase,
                        resolveInspectorStream
                    ),
                    handleRemapTorrentFile = HandleRemapTorrentFileCommandUseCase(remapUseCase, resolveRemappedStream),
                    handleUploadCustomTorrent = HandleUploadCustomTorrentCommandUseCase(
                        inspectUseCase,
                        resolveInspectorStream
                    )
                )
            )
        )
    }
}
