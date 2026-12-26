package org.ensodai.avalonmediacard.plugins.torrserver.presentation

import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.slot.UploadCustomTorrentCommand
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrApiKey
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrHost
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalText
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalUserId
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrText
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrUrl
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.playback.HandleOpenTorrentInspectorCommandUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.playback.HandleRemapTorrentFileCommandUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.playback.HandleUploadCustomTorrentCommandUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.settings.SaveJackettSettingsUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.settings.SaveProwlarrSettingsUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.settings.SaveTorrServerSettingsUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.settings.TestJackettConnectionUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.settings.TestProwlarrConnectionUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.settings.TestTorrServerConnectionUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.settings.TorrServerConnectionRequest
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.OpenTorrentInspectorCommand
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.RemapTorrentFileCommand
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.SaveJackettSettingsCommand
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.SaveProwlarrSettingsCommand
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.SaveTorrServerSettingsCommand
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.TestJackettConnectionCommand
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.TestProwlarrConnectionCommand
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.TestTorrServerConnectionCommand
import kotlin.uuid.Uuid

data class TorrServerTestHandlers(
    val testProwlarr: TestProwlarrConnectionUseCase,
    val testJackett: TestJackettConnectionUseCase,
    val testTorrServer: TestTorrServerConnectionUseCase
)

data class TorrServerSettingsHandlers(
    val saveTorrServerSettings: SaveTorrServerSettingsUseCase,
    val saveProwlarrSettings: SaveProwlarrSettingsUseCase,
    val saveJackettSettings: SaveJackettSettingsUseCase
)

data class TorrServerTorrentHandlers(
    val handleOpenTorrentInspector: HandleOpenTorrentInspectorCommandUseCase,
    val handleRemapTorrentFile: HandleRemapTorrentFileCommandUseCase,
    val handleUploadCustomTorrent: HandleUploadCustomTorrentCommandUseCase
)

data class TorrServerActionHandlers(
    val tests: TorrServerTestHandlers,
    val settings: TorrServerSettingsHandlers,
    val torrents: TorrServerTorrentHandlers
)

object TorrServerActionRegistry {
    fun register(
        context: PluginContext,
        handlers: TorrServerActionHandlers
    ) {
        context.actions.bind<TestProwlarrConnectionCommand> { cmd, userId ->
            handlers.tests.testProwlarr.execute(userId.toTorrUser(), TorrUrl(cmd.url), TorrApiKey(cmd.apiKey))
        }
        context.actions.bind<TestJackettConnectionCommand> { cmd, userId ->
            handlers.tests.testJackett.execute(userId.toTorrUser(), TorrUrl(cmd.url), TorrApiKey(cmd.apiKey))
        }
        context.actions.bind<TestTorrServerConnectionCommand> { cmd, userId ->
            handlers.tests.testTorrServer.execute(
                user = userId.toTorrUser(),
                request = TorrServerConnectionRequest(
                    host = TorrHost(cmd.host),
                    login = cmd.login.toTorrOptText(),
                    pass = cmd.password.toTorrOptText(),
                    useGstStr = cmd.useGst.toTorrOptText()
                )
            )
        }
        context.actions.bind<SaveTorrServerSettingsCommand> { cmd, userId ->
            handlers.settings.saveTorrServerSettings.execute(userId.toTorrUser(), cmd)
        }
        context.actions.bind<SaveProwlarrSettingsCommand> { cmd, userId ->
            handlers.settings.saveProwlarrSettings.execute(userId.toTorrUser(), cmd)
        }
        context.actions.bind<SaveJackettSettingsCommand> { cmd, userId ->
            handlers.settings.saveJackettSettings.execute(userId.toTorrUser(), cmd)
        }
        context.actions.bind<OpenTorrentInspectorCommand> { cmd, userId ->
            handlers.torrents.handleOpenTorrentInspector.execute(cmd, userId.toTorrUser())
        }
        context.actions.bind<RemapTorrentFileCommand> { cmd, userId ->
            handlers.torrents.handleRemapTorrentFile.execute(cmd, userId.toTorrUser())
        }
        context.actions.bind<UploadCustomTorrentCommand> { cmd, userId ->
            handlers.torrents.handleUploadCustomTorrent.execute(cmd, userId.toTorrUser())
        }
    }
}

private fun Uuid?.toTorrUser(): TorrOptionalUserId =
    if (this != null) TorrOptionalUserId.Identified(this) else TorrOptionalUserId.Anonymous

private fun String?.toTorrOptText(): TorrOptionalText =
    if (this != null) TorrOptionalText.Present(TorrText(this)) else TorrOptionalText.Absent
