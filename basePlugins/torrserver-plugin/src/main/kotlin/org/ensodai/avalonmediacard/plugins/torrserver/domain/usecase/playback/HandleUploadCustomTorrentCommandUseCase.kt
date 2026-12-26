package org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.playback

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.rpc.SourceSelectionResult
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.contract.slot.UploadCustomTorrentCommand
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

private const val UPLOAD_ERROR_STATUS = 500

class HandleUploadCustomTorrentCommandUseCase(
    private val inspectUseCase: InspectAndMapTorrentUseCase,
    private val resolveInspectorStreamUseCase: ResolveInspectorStreamUseCase
) {
    suspend fun execute(command: UploadCustomTorrentCommand, user: TorrOptionalUserId): ActionResult =
        when (user) {
            TorrOptionalUserId.Anonymous -> ActionResult.NoOp
            is TorrOptionalUserId.Identified -> suspendRunCatching {
                val result = inspectUseCase.execute(
                    TorrentInspectionRequest(
                        magnetUrl = TorrUrl(""),
                        title = TorrText(command.fileName.removeSuffix(".torrent")),
                        torrentFileBytes = TorrOptionalFileBytes.Present(command.fileBytes),
                        target = TorrentInspectionTarget(
                            mediaId = TorrOptionalMediaId.Present(TorrMediaId(command.key.id)),
                            mediaType = TorrOptionalEntityType.Present(command.key.type),
                            user = user,
                            targetSeason = TorrOptionalInt.Absent,
                            targetEpisode = TorrOptionalInt.Absent
                        )
                    )
                )
                handleInspectionResult(result, command, user)
            }.getOrElse { e ->
                ActionResult.Error(UPLOAD_ERROR_STATUS, "Ошибка при загрузке торрент-файла: ${e.message.orEmpty()}")
            }
        }

    private suspend fun handleInspectionResult(
        result: SourceSelectionResult,
        command: UploadCustomTorrentCommand,
        user: TorrOptionalUserId.Identified
    ): ActionResult = when (result) {
        is SourceSelectionResult.Ready -> {
            val resolved = resolveInspectorStreamUseCase.execute(
                mediaId = TorrMediaId(command.key.id),
                mediaType = TorrOptionalEntityType.Present(command.key.type),
                userId = user.userId
            )
            when (resolved) {
                is TorrOptionalActionResult.Present -> resolved.result
                TorrOptionalActionResult.Absent ->
                    ActionResult.Error(UPLOAD_ERROR_STATUS, "Не удалось подготовить поток для воспроизведения")
            }
        }
        is SourceSelectionResult.Error -> ActionResult.Error(UPLOAD_ERROR_STATUS, result.message)
        is SourceSelectionResult.RequiresManualMapping -> ActionResult.Error(
            UPLOAD_ERROR_STATUS,
            "Не удалось распознать серии или добавить торрент в TorrServer"
        )
    }
}
