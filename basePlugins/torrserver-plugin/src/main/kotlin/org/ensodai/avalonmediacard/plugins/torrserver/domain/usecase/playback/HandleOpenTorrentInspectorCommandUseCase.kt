package org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.playback

import org.ensodai.avalonmediacard.contract.rpc.SourceSelectionResult
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrMediaId
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalActionResult
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalEntityType
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalFileBytes
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalInt
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalMediaId
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalUserId
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrText
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrUrl
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.torrent.InspectAndMapTorrentUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.torrent.TorrentInspectionRequest
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.torrent.TorrentInspectionTarget
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.OpenTorrentInspectorCommand

class HandleOpenTorrentInspectorCommandUseCase(
    private val inspectUseCase: InspectAndMapTorrentUseCase,
    private val resolveInspectorStreamUseCase: ResolveInspectorStreamUseCase
) {
    suspend fun execute(cmd: OpenTorrentInspectorCommand, user: TorrOptionalUserId): ActionResult {
        if (user !is TorrOptionalUserId.Identified) return ActionResult.NoOp
        val mediaIdOpt = cmd.mediaId?.let { TorrOptionalMediaId.Present(TorrMediaId(it)) }
            ?: TorrOptionalMediaId.Absent
        val mediaTypeOpt = cmd.mediaType?.let(TorrOptionalEntityType::Present) ?: TorrOptionalEntityType.Absent
        val result = inspectUseCase.execute(
            TorrentInspectionRequest(
                magnetUrl = TorrUrl(cmd.url),
                title = TorrText(cmd.title),
                torrentFileBytes = TorrOptionalFileBytes.Absent,
                target = TorrentInspectionTarget(
                    mediaId = mediaIdOpt,
                    mediaType = mediaTypeOpt,
                    user = user,
                    targetSeason = TorrOptionalInt.Absent,
                    targetEpisode = TorrOptionalInt.Absent
                )
            )
        )
        return if (result is SourceSelectionResult.Ready && mediaIdOpt is TorrOptionalMediaId.Present) {
            when (val resolved = resolveInspectorStreamUseCase.execute(mediaIdOpt.mediaId, mediaTypeOpt, user.userId)) {
                is TorrOptionalActionResult.Present -> resolved.result
                TorrOptionalActionResult.Absent -> ActionResult.NoOp
            }
        } else {
            ActionResult.NoOp
        }
    }
}
