package org.ensodai.avalonmediacard.presentation.screens.player

import org.ensodai.avalonmediacard.contract.model.WatchRoomEvent
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantDto
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantRole
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.VideoQuality
import org.ensodai.avalonmediacard.contract.rpc.PlaybackMetadataResult
import org.ensodai.avalonmediacard.contract.rpc.StreamPlaybackResult
import org.ensodai.avalonmediacard.presentation.screens.player.action.formatChatTimecode
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlaybackStatus
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerInitParams
import org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerMode
import org.ensodai.avalonmediacard.presentation.screens.player.model.WatchPartyReaction
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerChatUiMessage
import org.ensodai.avalonmediacard.presentation.screens.player.viewState.PlayerViewState
import kotlin.uuid.Uuid

internal object PlayerSessionStateMapper {

    fun buildInitialState(
        params: PlayerInitParams,
        defaultEngine: org.ensodai.avalonmediacard.presentation.screens.player.model.PlayerEngine,
        currentUserId: String?
    ): PlayerViewState = PlayerViewState(
        title = params.title,
        seriesTitle = params.seriesTitle,
        mediaKey = params.mediaKey,
        currentStreamId = params.streamId.orEmpty(),
        currentStreamUrl = params.streamUrl?.takeIf { it.isNotBlank() },
        playlist = params.playlist,
        duration = params.durationSeconds ?: 0.0,
        currentTime = (params.startPositionSeconds ?: 0L).toDouble(),
        audioTracks = params.audioTracks,
        subtitleTracks = params.subtitleTracks,
        selectedAudioTrackIndex = params.audioTrackIndex,
        defaultPlayerEngine = defaultEngine,
        mode = params.mode,
        watchRoomId = params.watchRoomId,
        currentUserId = currentUserId,
        isHost = params.isHost,
        status = PlaybackStatus.BUFFERING
    )

    fun buildStreamKey(params: PlayerInitParams, season: Int?, episode: Int?): String =
        "${params.mediaKey}_${season ?: "none"}_${episode ?: "none"}_${params.streamId ?: "none"}_" +
            "${params.sourceType ?: "none"}_${params.sourceId ?: "none"}_${params.streamUrl ?: "none"}"

    fun applyPreviewState(
        current: PlayerViewState,
        params: PlayerInitParams,
        fullUrl: String
    ): PlayerViewState {
        val playlist = if (params.playlist.isNotEmpty()) {
            params.playlist
        } else {
            listOf(
                MediaStream(
                    id = params.streamId.orEmpty(),
                    title = params.title,
                    url = fullUrl,
                    type = org.ensodai.avalonmediacard.contract.plugins.StreamType.DirectUrl,
                    sourceName = params.title
                )
            )
        }
        return current.copy(
            currentStreamUrl = fullUrl,
            currentStreamId = params.streamId ?: current.currentStreamId,
            playlist = playlist,
            audioTracks = params.audioTracks,
            subtitleTracks = params.subtitleTracks,
            selectedAudioTrackIndex = params.audioTrackIndex,
            mode = params.mode,
            watchRoomId = params.watchRoomId,
            status = PlaybackStatus.BUFFERING
        )
    }

    fun applyMetadataResult(
        current: PlayerViewState,
        metaResult: PlaybackMetadataResult.Ready,
        params: PlayerInitParams,
        targetSeason: Int?,
        targetEpisode: Int?,
        resolveUrl: (String) -> String
    ): PlayerViewState {
        val fullPlaylist = metaResult.playlist.map { resolveStreamUrls(it, resolveUrl) }
        val currentEp = findTargetEpisode(
            playlist = fullPlaylist,
            metaSeason = metaResult.currentSeason,
            metaEpisode = metaResult.currentEpisode,
            targetSeason = targetSeason,
            targetEpisode = targetEpisode
        )
        val resolvedTitle = resolveEpisodeTitle(currentEp, metaResult.episodeTitle)
        val initialPosition = resolveStartPosition(
            mode = current.mode,
            partyStartSeconds = params.startPositionSeconds,
            resolvedSeconds = metaResult.startPositionSeconds,
            episodeSeconds = currentEp?.watchedProgressSeconds
        )
        val (epQualities, initialQualityLabel) = resolveQualityState(
            variants = currentEp?.qualityVariants.orEmpty(),
            episodeQuality = currentEp?.quality,
            resolveUrl = resolveUrl
        )
        val streamId = currentEp?.canonicalId.orEmpty()
        return current.copy(
            title = resolvedTitle.ifBlank { current.title },
            seriesTitle = metaResult.seriesTitle ?: current.seriesTitle,
            currentStreamId = streamId.ifBlank { current.currentStreamId },
            playlist = fullPlaylist,
            qualityVariants = epQualities.ifEmpty { current.qualityVariants },
            selectedQuality = initialQualityLabel ?: current.selectedQuality,
            duration = metaResult.durationSeconds ?: current.duration,
            currentTime = initialPosition.toDouble()
        )
    }

    fun applyPlaybackStreamResult(
        current: PlayerViewState,
        result: StreamPlaybackResult.Ready,
        params: PlayerInitParams,
        resolveUrl: (String) -> String
    ): PlayerViewState {
        val fullUrl = resolveUrl(result.streamUrl)
        val fullPlaylist = result.playlist.ifEmpty { current.playlist }.map { resolveStreamUrls(it, resolveUrl) }
        val targetEpisode = resolveTargetEpisode(fullPlaylist, result.streamId, fullUrl)
        val resolvedTitle = resolveEpisodeTitle(targetEpisode, current.title)
        val startPosition = resolveStartPosition(
            mode = current.mode,
            partyStartSeconds = params.startPositionSeconds,
            resolvedSeconds = result.startPositionSeconds,
            episodeSeconds = targetEpisode?.watchedProgressSeconds
        )
        val resolvedAudio = result.audioTracks.map { it.copy(url = it.url?.let(resolveUrl)) }
        val resolvedSubs = result.subtitleTracks.map { it.copy(url = it.url?.let(resolveUrl)) }
        val rawQualities = result.qualityVariants.ifEmpty { targetEpisode?.qualityVariants.orEmpty() }
        val (resolvedQualities, activeQualityLabel) = resolveQualityState(
            variants = rawQualities,
            episodeQuality = targetEpisode?.quality,
            resolveUrl = resolveUrl
        )
        return current.copy(
            title = resolvedTitle.ifBlank { current.title },
            currentStreamId = result.streamId,
            currentStreamUrl = fullUrl,
            duration = result.durationSeconds ?: targetEpisode?.durationSeconds ?: current.duration,
            currentTime = startPosition.toDouble(),
            audioTracks = resolvedAudio.ifEmpty { current.audioTracks },
            subtitleTracks = resolvedSubs.ifEmpty { current.subtitleTracks },
            qualityVariants = resolvedQualities.ifEmpty { current.qualityVariants },
            selectedQuality = activeQualityLabel ?: current.selectedQuality,
            selectedAudioTrackIndex = result.audioTrackIndex ?: current.selectedAudioTrackIndex,
            playlist = selectFinalPlaylist(result.playlist, fullPlaylist, current.playlist),
            status = PlaybackStatus.BUFFERING,
            errorMessage = null
        )
    }

    private fun resolveStreamUrls(
        stream: MediaStream,
        resolveUrl: (String) -> String
    ): MediaStream = stream.copy(
        url = resolveUrl(stream.url),
        qualityVariants = stream.qualityVariants.map { it.copy(url = resolveUrl(it.url)) },
        subtitleTracks = stream.subtitleTracks.map { it.copy(url = it.url?.let(resolveUrl)) }
    )

    private fun findTargetEpisode(
        playlist: List<MediaStream>,
        metaSeason: Int?,
        metaEpisode: Int?,
        targetSeason: Int?,
        targetEpisode: Int?
    ): MediaStream? {
        val seasonMatch = metaSeason ?: targetSeason
        val episodeMatch = metaEpisode ?: targetEpisode
        val isMovieStream = metaSeason == null || metaSeason == 0
        return playlist.find { ep ->
            val unnumbered = ep.seasonNumber == null && ep.episodeNumber == null && isMovieStream
            unnumbered || (ep.seasonNumber == seasonMatch && ep.episodeNumber == episodeMatch)
        } ?: playlist.firstOrNull()
    }
}

internal object PlayerRoomEventReducer {

    fun reduce(
        state: PlayerViewState,
        event: WatchRoomEvent,
        nextReactionId: () -> Long,
        onReturnedToLobby: (Uuid) -> Unit
    ): PlayerViewState = when (event) {
        is WatchRoomEvent.ParticipantsUpdated -> {
            val myRole = event.participants
                .find { it.userId.toString() == state.currentUserId }
                ?.role
            state.copy(
                watchRoomParticipants = event.participants,
                isHost = state.isHost || myRole == WatchRoomParticipantRole.HOST
            )
        }
        is WatchRoomEvent.ReturnedToLobby -> {
            state.watchRoomId?.let(onReturnedToLobby)
            state
        }
        is WatchRoomEvent.ChatHistorySnapshot -> {
            val uiMessages = event.messages.map {
                toUiMessage(it, state.currentUserId, state.watchRoomParticipants)
            }
            state.copy(chatState = state.chatState.copy(messages = uiMessages))
        }
        is WatchRoomEvent.ChatMessageReceived -> applyIncomingChatMessage(state, event)
        is WatchRoomEvent.ReactionTriggered -> applyReaction(state, event, nextReactionId)
        is WatchRoomEvent.SyncState,
        is WatchRoomEvent.SystemNotice -> state
    }

    private fun applyIncomingChatMessage(
        state: PlayerViewState,
        event: WatchRoomEvent.ChatMessageReceived
    ): PlayerViewState {
        val msg = event.message
        val uiMessage = toUiMessage(msg, state.currentUserId, state.watchRoomParticipants)
        val existing = state.chatState.messages
        val filtered = if (uiMessage.isFromMe) {
            val idx = existing.indexOfFirst { it.isSending && it.text == msg.text }
            if (idx != -1) existing.toMutableList().apply { removeAt(idx) } else existing
        } else {
            existing
        }
        val unread = if (!state.chatState.isVisible && !state.chatState.isInputFocused) {
            state.chatState.unreadCount + 1
        } else {
            0
        }
        return state.copy(
            chatState = state.chatState.copy(
                messages = filtered + uiMessage,
                unreadCount = unread
            )
        )
    }

    private fun applyReaction(
        state: PlayerViewState,
        event: WatchRoomEvent.ReactionTriggered,
        nextReactionId: () -> Long
    ): PlayerViewState {
        if (event.userId.toString() == state.currentUserId) return state
        return state.copy(
            lastReaction = WatchPartyReaction(
                id = nextReactionId(),
                emoji = event.emoji,
                senderUsername = event.username,
                isFromMe = false
            )
        )
    }

    private fun toUiMessage(
        msg: org.ensodai.avalonmediacard.contract.model.WatchRoomChatMessageDto,
        currentUserId: String?,
        participants: List<WatchRoomParticipantDto>
    ): PlayerChatUiMessage {
        val isHost =
            participants.find { it.userId == msg.senderUserId }?.role ==
                WatchRoomParticipantRole.HOST
        return PlayerChatUiMessage(
            id = msg.id,
            senderUserId = msg.senderUserId.value,
            senderUsername = msg.senderUsername,
            senderAvatarUrl = msg.senderAvatarUrl,
            text = msg.text,
            formattedPosition = formatChatTimecode(msg.playbackPositionMs),
            rawPositionMs = msg.playbackPositionMs,
            isFromMe = msg.senderUserId.value.toString() == currentUserId,
            isHost = isHost,
            isSending = false,
            createdAt = msg.createdAt
        )
    }
}

private fun resolveEpisodeTitle(episode: MediaStream?, fallback: String): String =
    episode?.episodeName ?: episode?.title ?: fallback

private fun resolveStartPosition(
    mode: PlayerMode,
    partyStartSeconds: Long?,
    resolvedSeconds: Long?,
    episodeSeconds: Long?
): Long = if (mode == PlayerMode.WATCH_PARTY) {
    partyStartSeconds ?: 0L
} else {
    resolvedSeconds ?: episodeSeconds ?: 0L
}

private fun resolveQualityState(
    variants: List<VideoQuality>,
    episodeQuality: String?,
    resolveUrl: (String) -> String
): Pair<List<VideoQuality>, String?> {
    val resolved = variants.map { it.copy(url = resolveUrl(it.url)) }
    val label = episodeQuality ?: resolved.firstOrNull()?.label
    return resolved to label
}

private fun resolveTargetEpisode(
    playlist: List<MediaStream>,
    streamId: String,
    fullUrl: String
): MediaStream? = playlist.find { it.canonicalId == streamId }
    ?: playlist.find { it.url == fullUrl }
    ?: playlist.firstOrNull()

private fun selectFinalPlaylist(
    resultPlaylist: List<MediaStream>,
    fullPlaylist: List<MediaStream>,
    currentPlaylist: List<MediaStream>
): List<MediaStream> =
    if (resultPlaylist.isNotEmpty() || currentPlaylist.isEmpty()) fullPlaylist else currentPlaylist

