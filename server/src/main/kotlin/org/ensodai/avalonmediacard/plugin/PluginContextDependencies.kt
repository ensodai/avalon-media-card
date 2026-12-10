package org.ensodai.avalonmediacard.plugin

import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.MutableSharedFlow
import org.ensodai.avalonmediacard.contract.model.MediaCatalog
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.plugins.AffinityVectorStore
import org.ensodai.avalonmediacard.contract.plugins.GenreDictionaryProvider
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.SourceMappingProvider
import org.ensodai.avalonmediacard.contract.plugins.TelemetryProvider
import org.ensodai.avalonmediacard.contract.plugins.UserCustomListProvider
import org.ensodai.avalonmediacard.contract.plugins.UserEpisodeNotificationProvider
import org.ensodai.avalonmediacard.contract.plugins.UserEpisodeProvider
import org.ensodai.avalonmediacard.contract.plugins.UserMediaBindingProvider
import org.ensodai.avalonmediacard.contract.plugins.UserMovieProvider
import org.ensodai.avalonmediacard.recommendation.RecommendationEngineRegistry
import org.ensodai.avalonmediacard.repository.SystemSettingsRepository
import org.ensodai.avalonmediacard.repository.UserExternalAuthRepository
import org.ensodai.avalonmediacard.repository.UserFeedCacheRepository
import org.ensodai.avalonmediacard.repository.UserIntegrationSettingsRepository
import org.ensodai.avalonmediacard.repository.UserSettingsRepository
import org.ensodai.avalonmediacard.service.PluginProxyService

internal data class PluginContextDependencies(
    val catalog: MediaCatalog,
    val pluginProxyService: PluginProxyService,
    val userMovieProvider: UserMovieProvider,
    val userEpisodeProvider: UserEpisodeProvider,
    val userCustomLists: UserCustomListProvider,
    val systemSettingsRepository: SystemSettingsRepository,
    val userExternalAuthRepository: UserExternalAuthRepository,
    val sourceMappingProvider: SourceMappingProvider,
    val userMediaBindings: UserMediaBindingProvider,
    val userIntegrationSettingsRepository: UserIntegrationSettingsRepository,
    val recommendationRegistry: RecommendationEngineRegistry,
    val telemetryProvider: TelemetryProvider,
    val affinityVectorStore: AffinityVectorStore,
    val genreDictionaryProvider: GenreDictionaryProvider,
    val userFeedCacheRepository: UserFeedCacheRepository,
    val userSettingsRepository: UserSettingsRepository,
    val episodeNotificationProvider: UserEpisodeNotificationProvider,
    val changeEvents: MutableSharedFlow<String>,
    val slotUpdates: MutableSharedFlow<PluginManager.SlotUpdateEvent>,
    val fallbackProvider: suspend (MediaKey, String, Uuid?, String?) -> List<MediaStream>?,
    val fallbackPreparer: suspend (MediaStream, Uuid?) -> MediaStream
)
