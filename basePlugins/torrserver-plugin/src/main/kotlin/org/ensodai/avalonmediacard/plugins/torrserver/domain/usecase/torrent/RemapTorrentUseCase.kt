package org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.torrent

import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalUserId
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.RemapTorrentFileCommand

class RemapTorrentUseCase(
    private val context: PluginContext
) {
    suspend fun execute(cmd: RemapTorrentFileCommand, user: TorrOptionalUserId) {
        if (cmd.mediaId.isNotEmpty()) {
            context.logger.info("Сохраняем ручной маппинг для ${cmd.filePath} -> S${cmd.season}E${cmd.episode}")

            val _ = context.torrentMappings.saveMapping(
                torrentHash = cmd.hash,
                filePath = cmd.filePath,
                seasons = listOf(cmd.season),
                episodes = listOf(cmd.episode),
                isAbsolute = false,
                isManual = true,
                mediaId = cmd.mediaId,
                fileIndex = cmd.fileIndex,
                fileSize = cmd.fileSize
            )

            if (user is TorrOptionalUserId.Identified && cmd.mediaId.isNotEmpty()) {
                context.userMediaBindings.saveBinding(user.userId, cmd.mediaId, "torrserver", cmd.hash)
            }
        }
    }
}
