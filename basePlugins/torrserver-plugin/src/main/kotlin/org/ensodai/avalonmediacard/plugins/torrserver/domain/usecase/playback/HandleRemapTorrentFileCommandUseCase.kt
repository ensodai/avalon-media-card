package org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.playback

import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalUserId
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.torrent.RemapTorrentUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.RemapTorrentFileCommand

class HandleRemapTorrentFileCommandUseCase(
    private val remapUseCase: RemapTorrentUseCase,
    private val resolveRemappedStreamUseCase: ResolveRemappedStreamUseCase
) {
    suspend fun execute(cmd: RemapTorrentFileCommand, user: TorrOptionalUserId): ActionResult =
        when (user) {
            TorrOptionalUserId.Anonymous -> ActionResult.NoOp
            is TorrOptionalUserId.Identified -> {
                remapUseCase.execute(cmd, user)
                resolveRemappedStreamUseCase.execute(cmd, user.userId)
            }
        }
}
