package org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.playback

import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.slot.ActionPlayVideo
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrHash
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalHash
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalInt
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalStreamCursor
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalTargetStream
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalUserId
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.torrent.GetMappedStreamsUseCase
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.torrent.resolveTargetStream
import org.ensodai.avalonmediacard.plugins.torrserver.presentation.command.RemapTorrentFileCommand
import kotlin.uuid.Uuid

class ResolveRemappedStreamUseCase(
    private val context: PluginContext,
    private val mappedStreamsUseCase: GetMappedStreamsUseCase
) {
    suspend fun execute(
        cmd: RemapTorrentFileCommand,
        userId: Uuid
    ): ActionResult {
        if (cmd.mediaId.isEmpty()) return ActionResult.NoOp

        val key = MediaKey(MediaProvider.Tmdb, EntityType.TV, cmd.mediaId)
        val boundHash = context.userMediaBindings.getBinding(userId, key.id, "torrserver")
            ?: return ActionResult.NoOp
        val mappedStreams = mappedStreamsUseCase.execute(
            key = key,
            boundHash = TorrOptionalHash.Present(TorrHash(boundHash)),
            user = TorrOptionalUserId.Identified(userId)
        )
        val target = resolveTargetStream(mappedStreams, TorrOptionalInt.Absent, TorrOptionalInt.Absent)
        if (target !is TorrOptionalTargetStream.Found) return ActionResult.NoOp
        val preparedStream = context.streams.prepareStream(target.stream, userId) ?: target.stream
        val startPos = (target.cursor as? TorrOptionalStreamCursor.Present)?.cursor?.progressSeconds
        return ActionResult.ExecuteAction(
            ActionPlayVideo(
                url = preparedStream.url,
                title = preparedStream.episodeName ?: preparedStream.title,
                streamId = preparedStream.canonicalId,
                durationSeconds = preparedStream.durationSeconds,
                startPositionSeconds = startPos,
                playlist = mappedStreams.filter { it.isMapped },
                mediaKey = key,
                audioTracks = preparedStream.audioTracks,
                subtitleTracks = preparedStream.subtitleTracks
            )
        )
    }
}
