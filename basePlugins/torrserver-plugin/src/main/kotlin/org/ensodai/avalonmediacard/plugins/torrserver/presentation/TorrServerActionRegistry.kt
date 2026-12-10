package org.ensodai.avalonmediacard.plugins.torrserver.presentation

import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.slot.UploadCustomTorrentCommand
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.OpenTorrentInspectorCommand
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.RemapTorrentFileCommand
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.SaveJackettSettingsCommand
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.SaveProwlarrSettingsCommand
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.SaveTorrServerSettingsCommand
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TestJackettConnectionCommand
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TestProwlarrConnectionCommand
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TestTorrServerConnectionCommand
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.playback.HandleOpenTorrentInspectorCommandUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.playback.HandleRemapTorrentFileCommandUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.playback.HandleUploadCustomTorrentCommandUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.settings.SaveJackettSettingsUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.settings.SaveProwlarrSettingsUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.settings.SaveTorrServerSettingsUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.settings.TestJackettConnectionUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.settings.TestProwlarrConnectionUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.settings.TestTorrServerConnectionUseCase

object TorrServerActionRegistry {
    fun register(
        context: PluginContext,
        testProwlarr: TestProwlarrConnectionUseCase,
        testJackett: TestJackettConnectionUseCase,
        testTorrServer: TestTorrServerConnectionUseCase,
        saveTorrServerSettings: SaveTorrServerSettingsUseCase,
        saveProwlarrSettings: SaveProwlarrSettingsUseCase,
        saveJackettSettings: SaveJackettSettingsUseCase,
        handleOpenTorrentInspector: HandleOpenTorrentInspectorCommandUseCase,
        handleRemapTorrentFile: HandleRemapTorrentFileCommandUseCase,
        handleUploadCustomTorrent: HandleUploadCustomTorrentCommandUseCase
    ) {
        // --- Settings Actions ---
        context.actions.bind<TestProwlarrConnectionCommand> { cmd, userId ->
            testProwlarr.execute(userId, cmd.url, cmd.apiKey)
        }
        
        context.actions.bind<TestJackettConnectionCommand> { cmd, userId ->
            testJackett.execute(userId, cmd.url, cmd.apiKey)
        }

        context.actions.bind<TestTorrServerConnectionCommand> { cmd, userId ->
            testTorrServer.execute(userId, cmd.host, cmd.login, cmd.password, cmd.useGst)
        }

        context.actions.bind<SaveTorrServerSettingsCommand> { cmd, userId ->
            saveTorrServerSettings.execute(userId, cmd)
        }

        context.actions.bind<SaveProwlarrSettingsCommand> { cmd, userId ->
            saveProwlarrSettings.execute(userId, cmd)
        }

        context.actions.bind<SaveJackettSettingsCommand> { cmd, userId ->
            saveJackettSettings.execute(userId, cmd)
        }

        // --- Torrent Inspector & Mapping Actions ---
        context.actions.bind<OpenTorrentInspectorCommand> { cmd, userId ->
            handleOpenTorrentInspector.execute(cmd, userId)
        }

        context.actions.bind<RemapTorrentFileCommand> { cmd, userId ->
            handleRemapTorrentFile.execute(cmd, userId)
        }

        context.actions.bind<UploadCustomTorrentCommand> { cmd, userId ->
            handleUploadCustomTorrent.execute(cmd, userId)
        }
    }
}
