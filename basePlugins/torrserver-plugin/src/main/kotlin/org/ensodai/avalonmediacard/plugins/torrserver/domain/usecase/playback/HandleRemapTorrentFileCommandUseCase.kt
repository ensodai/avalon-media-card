package org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.playback

import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.RemapTorrentFileCommand
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.torrent.RemapTorrentUseCase
import kotlin.uuid.Uuid

class HandleRemapTorrentFileCommandUseCase(
    private val remapUseCase: RemapTorrentUseCase,
    private val resolveRemappedStreamUseCase: ResolveRemappedStreamUseCase
) {
    suspend fun execute(cmd: RemapTorrentFileCommand, userId: Uuid?): ActionResult =
        if (userId == null) {
            ActionResult.NoOp
        } else {
            remapUseCase.execute(cmd, userId)
            resolveRemappedStreamUseCase.execute(cmd, userId)
        }
}
