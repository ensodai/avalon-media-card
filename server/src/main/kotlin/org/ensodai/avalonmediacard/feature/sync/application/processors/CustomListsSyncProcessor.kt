@file:Suppress("DEPRECATION")

package org.ensodai.avalonmediacard.feature.sync.application.processors

import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import org.ensodai.avalonmediacard.feature.library.infrastructure.CustomList
import org.ensodai.avalonmediacard.feature.library.infrastructure.UserCustomListRepository
import org.ensodai.avalonmediacard.feature.library.infrastructure.markCustomListItemSynced
import org.ensodai.avalonmediacard.feature.library.infrastructure.markCustomListSynced
import org.slf4j.LoggerFactory

@Deprecated("Unused Trakt sync processor; disabled and excluded from Koin DI.")
class CustomListsSyncProcessor(
    private val userCustomListRepository: UserCustomListRepository
) {
    private val logger = LoggerFactory.getLogger(CustomListsSyncProcessor::class.java)

    suspend fun sync(context: SyncContext) {
        if (!context.settings.syncLists) return
        val userId = context.userId
        pushUnsyncedLists(context, userId)
        pushUnsyncedListItems(context, userId)
        pullRemoteLists(context, userId)
    }

    private suspend fun pushUnsyncedLists(context: SyncContext, userId: Uuid) {
        val unsyncedLists = userCustomListRepository.getListsForUser(userId, context.service).filter { !it.isSynced }
        logger.info("Found {} unsynced custom lists for user {}", unsyncedLists.size, userId)
        for (list in unsyncedLists) {
            try {
                val created = context.syncProvider.createCustomList(context.accessToken, list.name, list.privacy)
                if (created != null) {
                    val _ = userCustomListRepository.markCustomListSynced(list.id, created.externalListId, created.slug)
                    logger.info("Pushed custom list '{}' -> {}", list.name, created.externalListId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.error("Failed to push custom list '${list.name}' to Trakt", e)
            }
        }
    }

    private suspend fun pushUnsyncedListItems(context: SyncContext, userId: Uuid) {
        userCustomListRepository.getListsForUser(userId, context.service)
            .filter { it.isSynced }
            .forEach { list -> syncListItemsToRemote(context, list) }
    }

    private suspend fun syncListItemsToRemote(context: SyncContext, list: CustomList) {
        val unsyncedItems = userCustomListRepository.getListItems(list.id).filter { !it.isSynced }
        if (unsyncedItems.isEmpty()) return
        logger.info("Found {} unsynced items in list '{}'", unsyncedItems.size, list.name)
        for (item in unsyncedItems) {
            try {
                val pushed = context.syncProvider.addMediaToList(
                    context.accessToken,
                    list.externalListId,
                    item.mediaType,
                    item.tmdbId
                )
                if (pushed) {
                    val _ = userCustomListRepository.markCustomListItemSynced(list.id, item.mediaType, item.tmdbId)
                    logger.info("Pushed item {} to Trakt list '{}'", item.tmdbId, list.name)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.error("Failed to push item ${item.tmdbId} to Trakt list '${list.name}'", e)
            }
        }
    }

    private suspend fun pullRemoteLists(context: SyncContext, userId: Uuid) {
        logger.info("Fetching custom lists from Trakt for user {}", userId)
        val externalLists = context.syncProvider.fetchUserLists(context.accessToken)
        userCustomListRepository.syncLists(userId, context.service, externalLists)
        logger.info("Pulled {} custom lists from Trakt for user {}", externalLists.size, userId)
    }
}
