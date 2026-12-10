package org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.playback

import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.rpc.SourceSelectionResult
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.contract.slot.UploadCustomTorrentCommand
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.torrent.InspectAndMapTorrentUseCase
import kotlin.uuid.Uuid

private const val UPLOAD_ERROR_STATUS = 500

class HandleUploadCustomTorrentCommandUseCase(
    private val inspectUseCase: InspectAndMapTorrentUseCase,
    private val resolveInspectorStreamUseCase: ResolveInspectorStreamUseCase
) {
    suspend fun execute(command: UploadCustomTorrentCommand, userId: Uuid?): ActionResult =
        if (userId == null) {
            ActionResult.NoOp
        } else {
            suspendRunCatching {
                val result = inspectUseCase.execute(
                    magnetUrl = "",
                    title = command.fileName.removeSuffix(".torrent"),
                    mediaId = command.key.id,
                    mediaType = command.key.type,
                    userId = userId,
                    torrentFileBytes = command.fileBytes
                )
                when (result) {
                    is SourceSelectionResult.Ready -> resolveInspectorStreamUseCase
                        .execute(command.key.id, command.key.type, userId)
                        ?: ActionResult.Error(UPLOAD_ERROR_STATUS, "Не удалось подготовить поток для воспроизведения")
                    is SourceSelectionResult.Error -> ActionResult.Error(UPLOAD_ERROR_STATUS, result.message)
                    else -> ActionResult.Error(
                        UPLOAD_ERROR_STATUS,
                        "Не удалось распознать серии или добавить торрент в TorrServer"
                    )
                }
            }.getOrElse { e ->
                ActionResult.Error(UPLOAD_ERROR_STATUS, "Ошибка при загрузке торрент-файла: ${e.message}")
            }
        }
}

