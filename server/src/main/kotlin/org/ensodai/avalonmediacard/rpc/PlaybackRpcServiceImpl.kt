package org.ensodai.avalonmediacard.rpc

import io.ktor.http.*
import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import org.ensodai.avalonmediacard.contract.auth.AuthState
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.MediaCatalog
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.withUserSettings
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.contract.plugins.UserMediaBindingProvider
import org.ensodai.avalonmediacard.contract.plugins.resolveTargetStream
import org.ensodai.avalonmediacard.contract.rpc.PlaybackMetadataResult
import org.ensodai.avalonmediacard.contract.rpc.PlaybackRpcService
import org.ensodai.avalonmediacard.contract.rpc.SourceSelectionResult
import org.ensodai.avalonmediacard.contract.rpc.StreamPlaybackResult
import org.ensodai.avalonmediacard.feature.watchparty.application.WatchRoomSessionManager
import org.ensodai.avalonmediacard.plugin.PluginManager
import org.ensodai.avalonmediacard.repository.UserSettingsRepository
import org.ensodai.avalonmediacard.security.RpcSessionContext
import org.ensodai.avalonmediacard.security.StreamProxyService
import org.koin.core.annotation.Factory
import org.koin.core.annotation.InjectedParam
import org.slf4j.LoggerFactory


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

    private fun currentUserId(): Uuid? {
        val state = session.state.value
        return (state as? AuthState.Authorized)?.userId?.value
    }

    override suspend fun getPlaybackMetadata(
        key: MediaKey,
        seasonNumber: Int?,
        episodeNumber: Int?,
        sourceType: String?,
        sourceId: String?
    ): PlaybackMetadataResult {
        val userId = currentUserId()
            ?: return PlaybackMetadataResult.Error("Пользователь не авторизован")

        val targetSeason = seasonNumber?.takeIf { it > 0 }
        val targetEpisode = episodeNumber?.takeIf { it > 0 }

        try {
            val resolvedProviderId: String
            val resolvedSourceId: String

            if (!sourceType.isNullOrBlank() && !sourceId.isNullOrBlank()) {
                resolvedProviderId = sourceType
                resolvedSourceId = sourceId
            } else {
                val activeBinding = userMediaBindings.getActiveBinding(userId, key.id)
                    ?: return PlaybackMetadataResult.NoSourceBound
                resolvedProviderId = activeBinding.sourceType
                resolvedSourceId = activeBinding.sourceId
            }

            val mappedStreams = pluginManager.getPlaylistForMedia(
                key = key,
                sourceId = resolvedSourceId,
                userId = userId,
                providerId = resolvedProviderId
            ) ?: emptyList()

            if (mappedStreams.isEmpty()) {
                return PlaybackMetadataResult.NoSourceBound
            }

            val targetPair = resolveTargetStream(mappedStreams, targetSeason, targetEpisode)
                ?: (mappedStreams.firstOrNull() to null)

            val targetStream = targetPair.first
                ?: return PlaybackMetadataResult.NoSourceBound

            val userSettings = if (userId != null) {
                suspendRunCatching { userSettingsRepository.getUserSettings(userId) }.getOrNull()
            } else {
                null
            }
            val targetLang = userSettings?.uiLocale?.takeIf { it.isNotBlank() } ?: "ru"
            val mediaDetails = suspendRunCatching {
                mediaCatalog.getMediaDetails(key, language = targetLang)
            }.getOrNull()
            val customizedDetails = mediaDetails?.withUserSettings(userSettings)
            val canonicalSeriesTitle = customizedDetails?.title?.takeIf { it.isNotBlank() }

            val fallbackDuration = targetStream.durationSeconds
                ?: customizedDetails?.runtime?.takeIf { it > 0 }?.let { (it * 60).toDouble() }

            val preparedStream = suspendRunCatching { pluginManager.prepareStream(targetStream, userId) }
                .getOrDefault(targetStream)
            val updatedStreams = mappedStreams.map {
                if (it.canonicalId == targetStream.canonicalId) preparedStream else it
            }
            val sanitizedPlaylist = streamProxyService.sanitizePlaylist(
                streams = updatedStreams,
                userId = userId,
                defaultHeaders = preparedStream.headers
            )

            return PlaybackMetadataResult.Ready(
                currentSeason = targetStream.seasonNumber ?: targetPair.second?.season?.takeIf { it > 0 },
                currentEpisode = targetStream.episodeNumber ?: targetPair.second?.episode?.takeIf { it > 0 },
                episodeTitle = targetStream.episodeName ?: targetStream.title,
                seriesTitle = canonicalSeriesTitle ?: targetStream.title,
                durationSeconds = fallbackDuration,
                startPositionSeconds = targetStream.watchedProgressSeconds ?: targetPair.second?.progressSeconds,
                playlist = sanitizedPlaylist,
                boundSourceTitle = targetStream.sourceName.ifBlank { resolvedProviderId }
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logger.error("Ошибка получения метаданных воспроизведения для key=${key.id}: ${e.message}", e)
            return PlaybackMetadataResult.Error("Ошибка получения метаданных: ${e.message}")
        }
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

        val targetSeason = seasonNumber?.takeIf { it > 0 }
        val targetEpisode = episodeNumber?.takeIf { it > 0 }

        try {
            val resolvedProviderId: String
            val resolvedSourceId: String

            if (!sourceType.isNullOrBlank() && !sourceId.isNullOrBlank()) {
                resolvedProviderId = sourceType
                resolvedSourceId = sourceId
            } else {
                val activeBinding = userMediaBindings.getActiveBinding(userId, key.id)
                    ?: return StreamPlaybackResult.NoSourceBound("Источник не привязан к медиа")
                resolvedProviderId = activeBinding.sourceType
                resolvedSourceId = activeBinding.sourceId
            }

            val mappedStreams = pluginManager.getPlaylistForMedia(
                key = key,
                sourceId = resolvedSourceId,
                userId = userId,
                providerId = resolvedProviderId
            ) ?: emptyList()

            if (mappedStreams.isEmpty()) {
                return StreamPlaybackResult.NoSourceBound("Потоки не найдены для выбранного источника")
            }

            val targetPair = resolveTargetStream(mappedStreams, targetSeason, targetEpisode)
                ?: (mappedStreams.firstOrNull() to null)

            val targetStream = targetPair.first
                ?: return StreamPlaybackResult.NoSourceBound("Серия не найдена в текущем источнике")

            val preparedStream = pluginManager.prepareStream(targetStream, userId)
            val sanitizedTarget = streamProxyService.sanitizeStream(
                stream = preparedStream,
                userId = userId
            )
            val updatedStreams = mappedStreams.map {
                if (it.canonicalId == targetStream.canonicalId) preparedStream else it
            }
            val sanitizedPlaylist = streamProxyService.sanitizePlaylist(
                streams = updatedStreams,
                userId = userId,
                defaultHeaders = preparedStream.headers
            )

            val fallbackDuration = preparedStream.durationSeconds
                ?: targetStream.durationSeconds
                ?: suspendRunCatching { mediaCatalog.getMediaDetails(key, language = "ru") }
                    .getOrNull()?.runtime?.takeIf { it > 0 }?.let { (it * 60).toDouble() }

            val soloSession = watchRoomSessionManager.getOrCreateSoloSession(
                userId = userId,
                mediaId = key.id,
                title = targetStream.title,
                sourceType = resolvedProviderId,
                sourceId = resolvedSourceId,
                season = targetSeason,
                episode = targetEpisode,
                startPositionSeconds = targetPair.second?.progressSeconds ?: 0L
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
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logger.error("Ошибка подготовки потока для key=${key.id}: ${e.message}", e)
            return StreamPlaybackResult.Error("Ошибка подготовки потока: ${e.message}")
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
        logger.info("selectSource: key=${key.id}, provider=$providerId, sourceId=$sourceId, season=$seasonNumber, episode=$episodeNumber")

        userMediaBindings.saveBinding(userId, key.id, providerId, sourceId)
        val playlist = pluginManager.getPlaylistForMedia(key, sourceId, userId, providerId)

        if (playlist.isNullOrEmpty() && (providerId.contains("torrserver", ignoreCase = true) || sourceId.startsWith("magnet:"))) {
            return SourceSelectionResult.Error("Не удалось получить потоки из выбранного источника")
        }

        return SourceSelectionResult.Ready(
            targetSeason = seasonNumber,
            targetEpisode = episodeNumber
        )
    }

    override suspend fun searchSources(
        key: MediaKey,
        forceRefresh: Boolean
    ): Boolean {
        val userId = currentUserId() ?: return false
        pluginManager.searchSources(key, userId, forceRefresh)
        return true
    }
}
