package org.ensodai.avalonmediacard.plugins.rutube

import kotlinx.coroutines.flow.flow
import org.ensodai.avalonmediacard.contract.plugins.AvalonPlugin
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.PluginLogger
import org.ensodai.avalonmediacard.plugins.rutube.data.network.RutubeApiClient
import org.ensodai.avalonmediacard.plugins.rutube.data.repository.RutubeRepositoryImpl
import org.ensodai.avalonmediacard.plugins.rutube.domain.usecase.GetRutubePlaylistUseCase
import org.ensodai.avalonmediacard.plugins.rutube.domain.usecase.SearchRutubeStreamsUseCase
import org.ensodai.avalonmediacard.plugins.rutube.presentation.RutubeScreenRegistry
import org.ensodai.avalonmediacard.plugins.rutube.presentation.playback.RutubePlaybackScreenPresenter

/**
 * **Rutube Online Plugin**
 *
 * Provides high-speed direct HLS video streams (1080p Full HD) from Rutube CDN
 * for movies and TV shows in **Avalon Media Card**.
 *
 * @see AvalonPlugin
 * @see PluginContext
 */
class RutubePlugin : AvalonPlugin {

    override val id: String = "rutube-plugin"
    override val name: String = "Rutube"
    override val version: String = "1.3.1"
    override val author: String = "Avalon Media Card"

    private lateinit var logger: PluginLogger

    companion object {
        val STREAM_HEADERS: Map<String, String> = mapOf(
            "Referer" to "https://rutube.ru/",
            "Origin" to "https://rutube.ru"
        )
    }

    override fun onInitialize(context: PluginContext) {
        logger = context.logger
        logger.info("Initializing Rutube Online Plugin [v$version]")

        val apiClient = RutubeApiClient(context.httpClient, logger)
        val repository = RutubeRepositoryImpl(apiClient)
        val searchUseCase = SearchRutubeStreamsUseCase(context, repository)
        val playlistUseCase = GetRutubePlaylistUseCase(context, repository)

        registerStreamHandlers(context, repository, searchUseCase, playlistUseCase)

        val playbackPresenter = RutubePlaybackScreenPresenter(id, context)
        RutubeScreenRegistry.register(
            context = context,
            pluginId = id,
            playbackPresenter = playbackPresenter
        )

        logger.info("Rutube Online Plugin successfully registered and ready!")
    }

    private fun registerStreamHandlers(
        context: PluginContext,
        repository: RutubeRepositoryImpl,
        searchUseCase: SearchRutubeStreamsUseCase,
        playlistUseCase: GetRutubePlaylistUseCase
    ) {
        context.streams.onMedia { key, season, episode, userId ->
            flow {
                searchUseCase.execute(key, season, episode, userId).forEach { emit(it) }
            }
        }

        context.streams.onPrepare { stream, _ ->
            prepareStream(repository, stream)
        }

        context.streams.onPlaylist { key, sourceId, userId ->
            playlistUseCase.execute(key, sourceId, userId)
        }
    }

    private suspend fun prepareStream(
        repository: RutubeRepositoryImpl,
        stream: org.ensodai.avalonmediacard.contract.plugins.MediaStream
    ): org.ensodai.avalonmediacard.contract.plugins.MediaStream {
        val needsResolve = stream.url.contains("/play/embed/") ||
            stream.url.isBlank() ||
            stream.qualityVariants.isEmpty()
        val resolvedStream = if (needsResolve) {
            val videoId = stream.id.removePrefix("rutube_ep_").removePrefix("rutube_")
            val streamInfo = repository.getStreamInfo(videoId)
            streamInfo?.let {
                stream.copy(
                    url = it.masterHlsUrl,
                    qualityVariants = it.qualities,
                    quality = it.qualities.firstOrNull()?.label ?: stream.quality
                )
            } ?: stream
        } else {
            stream
        }
        return resolvedStream.copy(headers = STREAM_HEADERS)
    }
}
