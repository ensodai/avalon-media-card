package org.ensodai.avalonmediacard.rpc

import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import org.ensodai.avalonmediacard.contract.auth.AuthState
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.MediaCatalog
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.withUserSettings
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.StreamCursor
import org.ensodai.avalonmediacard.contract.plugins.UserMediaBindingProvider
import org.ensodai.avalonmediacard.contract.plugins.resolveTargetStream
import org.ensodai.avalonmediacard.contract.rpc.PlaybackMetadataResult
import org.ensodai.avalonmediacard.contract.rpc.PlaybackRpcService
import org.ensodai.avalonmediacard.contract.rpc.SourceSelectionResult
import org.ensodai.avalonmediacard.contract.rpc.StreamPlaybackResult
import org.ensodai.avalonmediacard.feature.watchparty.application.WatchRoomSessionManager
import org.ensodai.avalonmediacard.feature.watchparty.application.WatchRoomSessionManager.SoloSessionParams
import org.ensodai.avalonmediacard.plugin.PluginManager
import org.ensodai.avalonmediacard.plugin.getPlaylistForMedia
import org.ensodai.avalonmediacard.plugin.prepareStream
import org.ensodai.avalonmediacard.plugin.searchSources
import org.ensodai.avalonmediacard.repository.UserSettingsRepository
import org.ensodai.avalonmediacard.security.RpcSessionContext
import org.ensodai.avalonmediacard.security.StreamProxyService
import org.koin.core.annotation.Factory
import org.koin.core.annotation.InjectedParam
import org.slf4j.LoggerFactory

private const val SECONDS_PER_MINUTE = 60

@Factory
class PlaybackRpcServiceImpl(
    @InjectedParam private val session: RpcSessionContext,
    private val userMediaBindings: UserMediaBindingProvider,
    private val pluginManager: PluginManager,
    private val mediaCatalog: MediaCatalog,
    private val streamProxyService: StreamProxyService,
    private val userSettingsRepository: UserSettingsRepository,
    private val watchRoomSessionManager: WatchRoomSessionManager
) : PlaybackRpcService {

    private val logger = LoggerFactory.getLogger(PlaybackRpcServiceImpl::class.java)

    private fun currentUserId(): Uuid? =
        (session.state.value as? AuthState.Authorized)?.userId?.value

    override suspend fun getPlaybackMetadata(
        key: MediaKey,
        seasonNumber: Int?,
        episodeNumber: Int?,
        sourceType: String?,
        sourceId: String?
    ): PlaybackMetadataResult {
        val userId = currentUserId()
            ?: return PlaybackMetadataResult.Error("Пользователь не авторизован")
        return try {
            loadPlaybackMetadata(
                userId = userId,
                key = key,
                targetSeason = seasonNumber?.takeIf { it > 0 },
                targetEpisode = episodeNumber?.takeIf { it > 0 },
                sourceType = sourceType,
                sourceId = sourceId
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.error("Ошибка получения метаданных воспроизведения для key=${key.id}: ${e.message.orEmpty()}", e)
            PlaybackMetadataResult.Error("Ошибка получения метаданных: ${e.message.orEmpty()}")
        }
    }

    private suspend fun loadPlaybackMetadata(
        userId: Uuid,
        key: MediaKey,
        targetSeason: Int?,
        targetEpisode: Int?,
        sourceType: String?,
        sourceId: String?
    ): PlaybackMetadataResult {
        val binding = resolveSourceBinding(userId, key, sourceType, sourceId)
        val mappedStreams = binding?.let { (providerId, source) ->
            pluginManager.getPlaylistForMedia(key = key, sourceId = source, userId = userId, providerId = providerId)
        }.orEmpty()
        val targetPair = resolveTargetStream(mappedStreams, targetSeason, targetEpisode)
            ?: (mappedStreams.firstOrNull()?.let { it to null })

        return if (binding != null && targetPair != null) {
            buildReadyMetadataResult(
                userId = userId,
                key = key,
                resolvedProviderId = binding.first,
                mappedStreams = mappedStreams,
                targetStream = targetPair.first,
                progress = targetPair.second
            )
        } else {
            PlaybackMetadataResult.NoSourceBound
        }
    }

    private suspend fun buildReadyMetadataResult(
        userId: Uuid,
        key: MediaKey,
        resolvedProviderId: String,
        mappedStreams: List<MediaStream>,
        targetStream: MediaStream,
        progress: StreamCursor?
    ): PlaybackMetadataResult.Ready {
        val userSettings = suspendRunCatching { userSettingsRepository.getUserSettings(userId) }.getOrNull()
        val targetLang = userSettings?.uiLocale?.takeIf { it.isNotBlank() } ?: "ru"
        val customizedDetails = suspendRunCatching { mediaCatalog.getMediaDetails(key, language = targetLang) }
            .getOrNull()?.withUserSettings(userSettings)
        val canonicalSeriesTitle = customizedDetails?.title?.takeIf { it.isNotBlank() }
        val fallbackDuration = targetStream.durationSeconds
            ?: customizedDetails?.runtime?.takeIf { it > 0 }?.let { (it * SECONDS_PER_MINUTE).toDouble() }
        val preparedStream = suspendRunCatching { pluginManager.prepareStream(targetStream, userId) }
            .getOrDefault(targetStream)
        val updatedStreams = mappedStreams.map {
            if (it.canonicalId == targetStream.canonicalId) preparedStream else it
        }
        val sanitizedPlaylist = streamProxyService.sanitizePlaylist(updatedStreams, userId, preparedStream.headers)

        return PlaybackMetadataResult.Ready(
            currentSeason = targetStream.seasonNumber ?: progress?.season?.takeIf { it > 0 },
            currentEpisode = targetStream.episodeNumber ?: progress?.episode?.takeIf { it > 0 },
            episodeTitle = targetStream.episodeName ?: targetStream.title,
            seriesTitle = canonicalSeriesTitle ?: targetStream.title,
            durationSeconds = fallbackDuration,
            startPositionSeconds = targetStream.watchedProgressSeconds ?: progress?.progressSeconds,
            playlist = sanitizedPlaylist,
            boundSourceTitle = targetStream.sourceName.ifBlank { resolvedProviderId }
        )
    }

    override suspend fun getStreamUrl(
        key: MediaKey,
        seasonNumber: Int?,
        episodeNumber: Int?,
        sourceType: String?,
        sourceId: String?
    ): StreamPlaybackResult {
        val userId = currentUserId()
            ?: return StreamPlaybackResult.Error("Пользователь не авторизован")
        return try {
            loadStreamPlaybackResult(
                userId = userId,
                key = key,
                targetSeason = seasonNumber?.takeIf { it > 0 },
                targetEpisode = episodeNumber?.takeIf { it > 0 },
                sourceType = sourceType,
                sourceId = sourceId
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.error("Ошибка подготовки потока для key=${key.id}: ${e.message.orEmpty()}", e)
            StreamPlaybackResult.Error("Ошибка подготовки потока: ${e.message.orEmpty()}")
        }
    }

    private suspend fun loadStreamPlaybackResult(
        userId: Uuid,
        key: MediaKey,
        targetSeason: Int?,
        targetEpisode: Int?,
        sourceType: String?,
        sourceId: String?
    ): StreamPlaybackResult {
        val binding = resolveSourceBinding(userId, key, sourceType, sourceId)
        val mappedStreams = binding?.let { (providerId, source) ->
            pluginManager.getPlaylistForMedia(key = key, sourceId = source, userId = userId, providerId = providerId)
        }.orEmpty()
        val targetPair = resolveTargetStream(mappedStreams, targetSeason, targetEpisode)
            ?: mappedStreams.firstOrNull()?.let { it to null }

        return when {
            binding == null -> StreamPlaybackResult.NoSourceBound("Источник не привязан к медиа")
            mappedStreams.isEmpty() -> StreamPlaybackResult.NoSourceBound("Потоки не найдены для выбранного источника")
            targetPair == null -> StreamPlaybackResult.NoSourceBound("Серия не найдена в текущем источнике")
            else -> prepareReadyStreamResult(
                userId = userId,
                key = key,
                target = ReadyStreamTarget(
                    providerId = binding.first,
                    sourceId = binding.second,
                    season = targetSeason,
                    episode = targetEpisode
                ),
                mappedStreams = mappedStreams,
                targetPair = targetPair
            )
        }
    }

    private data class ReadyStreamTarget(
        val providerId: String,
        val sourceId: String,
        val season: Int?,
        val episode: Int?
    )

    private suspend fun prepareReadyStreamResult(
        userId: Uuid,
        key: MediaKey,
        target: ReadyStreamTarget,
        mappedStreams: List<MediaStream>,
        targetPair: Pair<MediaStream, StreamCursor?>
    ): StreamPlaybackResult.Ready {
        val targetStream = targetPair.first
        val preparedStream = pluginManager.prepareStream(targetStream, userId)
        val sanitizedTarget = streamProxyService.sanitizeStream(preparedStream, userId)
        val updatedStreams = mappedStreams.map {
            if (it.canonicalId == targetStream.canonicalId) preparedStream else it
        }
        val sanitizedPlaylist = streamProxyService.sanitizePlaylist(updatedStreams, userId, preparedStream.headers)
        val fallbackDuration = preparedStream.durationSeconds
            ?: targetStream.durationSeconds
            ?: suspendRunCatching { mediaCatalog.getMediaDetails(key, language = "ru") }
                .getOrNull()?.runtime?.takeIf { it > 0 }?.let { (it * SECONDS_PER_MINUTE).toDouble() }
        val soloSession = watchRoomSessionManager.getOrCreateSoloSession(
            userId = userId,
            params = SoloSessionParams(
                    mediaId = key.id,
                    title = targetStream.title,
                    sourceType = target.providerId,
                    sourceId = target.sourceId,
                    season = target.season,
                    episode = target.episode,
                    startPositionSeconds = targetPair.second?.progressSeconds ?: 0L
                )
        )
        return StreamPlaybackResult.Ready(
            streamUrl = sanitizedTarget.url,
            streamId = sanitizedTarget.canonicalId,
            durationSeconds = fallbackDuration,
            startPositionSeconds = targetPair.second?.progressSeconds,
            audioTracks = sanitizedTarget.audioTracks,
            subtitleTracks = sanitizedTarget.subtitleTracks,
            playlist = sanitizedPlaylist,
            sessionId = soloSession.roomId,
            qualityVariants = sanitizedTarget.qualityVariants
        )
    }

    private suspend fun resolveSourceBinding(
        userId: Uuid,
        key: MediaKey,
        sourceType: String?,
        sourceId: String?
    ): Pair<String, String>? {
        val explicit = if (!sourceType.isNullOrBlank() && !sourceId.isNullOrBlank()) sourceType to sourceId else null
        return explicit ?: userMediaBindings.getActiveBinding(userId, key.id)?.let {
            it.sourceType to it.sourceId
        }
    }

    override suspend fun selectSource(
        key: MediaKey,
        providerId: String,
        sourceId: String,
        seasonNumber: Int?,
        episodeNumber: Int?
    ): SourceSelectionResult {
        val userId = currentUserId() ?: return SourceSelectionResult.Error("Пользователь не авторизован")
        logger.info(
            "selectSource: key={}, provider={}, sourceId={}, season={}, episode={}",
            key.id,
            providerId,
            sourceId,
            seasonNumber,
            episodeNumber
        )
        userMediaBindings.saveBinding(userId, key.id, providerId, sourceId)
        val playlist = pluginManager.getPlaylistForMedia(key, sourceId, userId, providerId)
        val isTorrentEmpty = playlist.isNullOrEmpty() &&
            (providerId.contains("torrserver", ignoreCase = true) || sourceId.startsWith("magnet:"))

        return if (isTorrentEmpty) {
            SourceSelectionResult.Error("Не удалось получить потоки из выбранного источника")
        } else {
            SourceSelectionResult.Ready(targetSeason = seasonNumber, targetEpisode = episodeNumber)
        }
    }

    override suspend fun searchSources(key: MediaKey, forceRefresh: Boolean): Boolean {
        val userId = currentUserId() ?: return false
        pluginManager.searchSources(key, userId, forceRefresh)
        return true
    }
}
