@file:Suppress("DEPRECATION")

package org.ensodai.avalonmediacard.feature.sync.application

import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid
import kotlinx.coroutines.withContext
import org.ensodai.avalonmediacard.auth.ExternalDataSyncProvider
import org.ensodai.avalonmediacard.auth.ExternalShowProgressProvider
import org.ensodai.avalonmediacard.auth.OAuthProvider
import org.ensodai.avalonmediacard.auth.TraktSettings
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.IntegrationService
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.contract.sync.SyncStatus
import org.ensodai.avalonmediacard.coroutines.AppDispatchers
import org.ensodai.avalonmediacard.feature.library.infrastructure.UserMovieRepository
import org.ensodai.avalonmediacard.feature.library.infrastructure.getSyncStatuses
import org.ensodai.avalonmediacard.feature.library.infrastructure.saveCachedShowWatchedProgress
import org.ensodai.avalonmediacard.feature.library.infrastructure.store.SyncTargetKey
import org.ensodai.avalonmediacard.feature.library.infrastructure.updateSyncStatus
import org.ensodai.avalonmediacard.feature.sync.application.processors.CollectionSyncProcessor
import org.ensodai.avalonmediacard.feature.sync.application.processors.CustomListsSyncProcessor
import org.ensodai.avalonmediacard.feature.sync.application.processors.HistorySyncProcessor
import org.ensodai.avalonmediacard.feature.sync.application.processors.RatingSyncProcessor
import org.ensodai.avalonmediacard.feature.sync.application.processors.SyncContext
import org.ensodai.avalonmediacard.feature.sync.application.processors.WatchlistSyncProcessor
import org.ensodai.avalonmediacard.plugin.CoreIntegrations
import org.ensodai.avalonmediacard.repository.UserExternalAuthRepository
import org.slf4j.LoggerFactory


const val GLOBAL_SYNC_MEDIA_ID = "all"

@Deprecated("Unused Trakt sync service; disabled and excluded from Koin DI.")
class IntegrationSyncService(
    private val userMovieRepository: UserMovieRepository,
    private val userExternalAuthRepository: UserExternalAuthRepository,
    private val oauthProviders: List<OAuthProvider>,
    private val syncProviders: List<ExternalDataSyncProvider>,
    private val historySyncProcessor: HistorySyncProcessor,
    private val ratingSyncProcessor: RatingSyncProcessor,
    private val watchlistSyncProcessor: WatchlistSyncProcessor,
    private val collectionSyncProcessor: CollectionSyncProcessor,
    private val customListsSyncProcessor: CustomListsSyncProcessor,
    private val coreIntegrations: CoreIntegrations,
    private val appDispatchers: AppDispatchers
) {
    private val logger = LoggerFactory.getLogger(IntegrationSyncService::class.java)

    suspend fun sync(userId: Uuid, service: IntegrationService): Boolean = withContext(appDispatchers.pluginIo) {
        val (oauthProvider, syncProvider) = resolveProviders(service) ?: return@withContext false
        val auth = userExternalAuthRepository.getToken(userId, service)
        if (auth == null) {
            logger.warn("Credentials not found for service ${service.id} and user $userId")
            return@withContext false
        }
        val accessToken = tryRefreshToken(oauthProvider, auth, service) ?: return@withContext false

        val settings = readTraktSettings()
        logger.info("Starting sync for user $userId on service ${service.id}. Settings: $settings")
        val _ = userMovieRepository.updateSyncStatus(
            target = SyncTargetKey(userId, GLOBAL_SYNC_MEDIA_ID, MediaType.MOVIE, service.id),
            status = SyncStatus.PENDING
        )

        executeSyncPipeline(userId, service, accessToken, syncProvider, settings)
    }

    private fun resolveProviders(service: IntegrationService): Pair<OAuthProvider, ExternalDataSyncProvider>? {
        val oauthProvider = oauthProviders.find { it.serviceName.equals(service.id, ignoreCase = true) }
        val syncProvider = syncProviders.find { it.serviceName.equals(service.id, ignoreCase = true) }
        return if (oauthProvider == null || syncProvider == null) {
            logger.error("Unsupported sync service: ${service.id}")
            null
        } else {
            oauthProvider to syncProvider
        }
    }

    private suspend fun tryRefreshToken(
        oauthProvider: OAuthProvider,
        auth: org.ensodai.avalonmediacard.repository.UserExternalAuth,
        service: IntegrationService
    ): String? = suspendRunCatching {
        getOrRefreshAccessToken(oauthProvider, auth, service)
    }.getOrElse { e ->
        logger.error("Failed to refresh token during sync", e)
        null
    }

    private suspend fun readTraktSettings(): TraktSettings = TraktSettings(
        syncHistory = coreIntegrations.settings.getBoolean("trakt_sync_history", true),
        syncRatings = coreIntegrations.settings.getBoolean("trakt_sync_ratings", true),
        syncWatchlist = coreIntegrations.settings.getBoolean("trakt_sync_watchlist", true),
        syncCollection = coreIntegrations.settings.getBoolean("trakt_sync_collection", true),
        syncLists = true
    )

    private suspend fun executeSyncPipeline(
        userId: Uuid,
        service: IntegrationService,
        accessToken: String,
        syncProvider: ExternalDataSyncProvider,
        settings: TraktSettings
    ): Boolean = suspendRunCatching {
        val isFirstSync = userMovieRepository.getSyncStatuses(userId, GLOBAL_SYNC_MEDIA_ID)
            .find { it.service == service.id }?.lastSyncedAt == null
        val externalData = syncProvider.fetchUserData(accessToken)
        val localMovies = userMovieRepository.getUserMovies(userId)
        val localEpisodes = localMovies.filter { it.mediaType == MediaType.TV }.flatMap {
            userMovieRepository.getUserEpisodes(userId, it.mediaId)
        }
        val context = SyncContext(userId, service, isFirstSync, accessToken, syncProvider, settings)

        val historyToPush = historySyncProcessor.sync(
            context, localMovies, localEpisodes, externalData.history
        )
        val ratingsToPush = ratingSyncProcessor.sync(context, localMovies, externalData.ratings)
        val watchlistToPush = watchlistSyncProcessor.sync(context, localMovies, externalData.watchlist)
        val collectionToPush = collectionSyncProcessor.sync(
            context, localMovies, localEpisodes, externalData.collection
        )
        customListsSyncProcessor.sync(context)

        pushLocalChanges(
            service, accessToken, syncProvider, historyToPush, ratingsToPush, watchlistToPush, collectionToPush
        )
        cacheShowsProgress(userId, accessToken, syncProvider, localMovies)
        markSyncOutcome(userId, service.id, SyncStatus.SUCCESS)
        logger.info("Sync completed successfully for user $userId on service ${service.id}")
        true
    }.getOrElse { e ->
        logger.error("Error during sync with service ${service.id}", e)
        markSyncOutcome(userId, service.id, SyncStatus.FAILED, errorMessage = e.message ?: "Sync error")
        false
    }

    private suspend fun markSyncOutcome(
        userId: Uuid,
        serviceId: String,
        status: SyncStatus,
        errorMessage: String? = null
    ) {
        val _ = userMovieRepository.updateSyncStatus(
            target = SyncTargetKey(userId, GLOBAL_SYNC_MEDIA_ID, MediaType.MOVIE, serviceId),
            status = status,
            lastSyncedAt = Clock.System.now(),
            errorMessage = errorMessage
        )
    }

    @Suppress("LongParameterList")
    private suspend fun pushLocalChanges(
        service: IntegrationService,
        accessToken: String,
        syncProvider: ExternalDataSyncProvider,
        historyToPush: List<org.ensodai.avalonmediacard.auth.ExternalHistoryItem>,
        ratingsToPush: List<org.ensodai.avalonmediacard.auth.ExternalRatingItem>,
        watchlistToPush: List<org.ensodai.avalonmediacard.auth.ExternalWatchlistItem>,
        collectionToPush: List<org.ensodai.avalonmediacard.auth.ExternalCollectionItem>
    ) {
        val hasChanges = listOf(historyToPush, ratingsToPush, watchlistToPush, collectionToPush).any { it.isNotEmpty() }
        if (!hasChanges) return

        logger.info(
            "Pushing local updates to ${service.id}. History: ${historyToPush.size}, " +
                "Ratings: ${ratingsToPush.size}, Watchlist: ${watchlistToPush.size}, " +
                "Collection: ${collectionToPush.size}"
        )
        val pushSuccess = syncProvider.pushUserData(
            accessToken,
            historyToPush,
            ratingsToPush,
            watchlistToPush,
            collectionToPush
        )
        if (!pushSuccess) {
            logger.warn("Failed to push some updates to ${service.id}")
        }
    }

    private suspend fun cacheShowsProgress(
        userId: Uuid,
        accessToken: String,
        syncProvider: ExternalDataSyncProvider,
        localMovies: List<org.ensodai.avalonmediacard.contract.model.UserMovieItem>
    ) {
        suspendRunCatching {
            val progressProvider = syncProvider as? ExternalShowProgressProvider ?: return@suspendRunCatching
            val tvShows = localMovies.filter { it.mediaType == MediaType.TV }
            logger.info("Caching show watched progress for ${tvShows.size} shows")
            tvShows.forEach { show ->
                val showTmdbId = show.mediaId.toIntOrNull()
                if (showTmdbId != null) {
                    val progress = progressProvider.getShowWatchedProgress(accessToken, showTmdbId)
                    userMovieRepository.saveCachedShowWatchedProgress(userId, showTmdbId, progress)
                }
            }
        }.onFailure { e ->
            logger.error("Error during show watched progress caching", e)
        }
    }

    private suspend fun getOrRefreshAccessToken(
        provider: OAuthProvider,
        auth: org.ensodai.avalonmediacard.repository.UserExternalAuth,
        service: IntegrationService
    ): String? {
        val now = Clock.System.now()
        val expiresIn = auth.expiresIn ?: 0L
        val expiryTime = auth.updatedAt.plus(expiresIn.seconds)
        val threshold = now.plus(86400.seconds)

        if (expiryTime < threshold && auth.refreshToken != null) {
            logger.info(
                "Token is expiring soon for user ${auth.userId} on service ${provider.serviceName}. Refreshing..."
            )
            val tokenResponse = provider.refreshToken(auth.refreshToken)
            val _ = userExternalAuthRepository.saveToken(
                userId = auth.userId,
                service = service,
                accessToken = tokenResponse.accessToken,
                refreshToken = tokenResponse.refreshToken,
                expiresIn = tokenResponse.expiresIn
            )
            return tokenResponse.accessToken
        }
        return auth.accessToken
    }
}
