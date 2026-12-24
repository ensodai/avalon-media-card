package org.ensodai.avalonmediacard.plugin

import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.SidebarItem
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.ScreenSlots
import org.ensodai.avalonmediacard.contract.slot.ActionResult
import org.ensodai.avalonmediacard.contract.slot.GlobalManifest
import org.ensodai.avalonmediacard.contract.slot.ScreenManifest
import org.ensodai.avalonmediacard.contract.slot.ServerAction
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen

private const val HTTP_NOT_FOUND_STATUS = 404

suspend fun PluginManager.getScreenSlots(
    screen: Screen,
    userId: Uuid? = null
): List<ScreenSlots> = pluginContexts.values.mapNotNull { context ->
    context.slots.getScreenSlots(screen, userId)
}

suspend fun PluginManager.buildGlobalManifest(userId: Uuid?): GlobalManifest {
    val screens = mutableMapOf<String, ScreenManifest>()
    for (context in pluginContexts.values) {
        for ((screenClass, slotIds) in context.slots.declarations) {
            val screenName = screenClass.simpleName ?: continue
            val layout = context.slots.getManifestLayoutBuilder(screenClass)?.invoke(userId).orEmpty()
            val existing = screens.getOrPut(screenName) { ScreenManifest(emptyList(), emptyList()) }
            screens[screenName] = ScreenManifest(
                slots = (existing.slots + slotIds).distinct(),
                layout = (existing.layout + layout).distinct()
            )
        }
    }
    return GlobalManifest(screens)
}

fun PluginManager.getSidebarFlows(userId: Uuid? = null): List<Flow<List<SidebarItem>>> =
    pluginContexts.values.mapNotNull { it.sidebars.getFlow(userId) }

fun PluginManager.getStreamsForMedia(
    key: MediaKey,
    season: Int?,
    episode: Int?,
    userId: Uuid?
): List<Flow<MediaStream>> = pluginContexts.values.mapNotNull { context ->
    context.streams.getStreams(key, season, episode, userId)
}

suspend fun PluginManager.prepareStream(stream: MediaStream, userId: Uuid?): MediaStream {
    val matchedContext = stream.sourceName.takeIf { it.isNotBlank() }?.let { sourceName ->
        pluginContexts.entries.firstOrNull { (id, _) ->
            id.contains(sourceName, ignoreCase = true) || sourceName.contains(id, ignoreCase = true)
        }?.value
    }
    val preparedByMatch = matchedContext?.streams?.prepareDirectStream(stream, userId)
    val prepared = preparedByMatch ?: pluginContexts.values.firstNotNullOfOrNull { context ->
        context.streams.prepareDirectStream(stream, userId)
    }
    return prepared ?: stream
}

suspend fun PluginManager.getPlaylistForMedia(
    key: MediaKey,
    sourceId: String,
    userId: Uuid?,
    providerId: String? = null
): List<MediaStream>? {
    if (providerId != null) {
        val targetContext = pluginContexts[providerId]
            ?: pluginContexts.entries.firstOrNull { (id, _) ->
                id.contains(providerId, ignoreCase = true) || providerId.contains(id, ignoreCase = true)
            }?.value
        val directList = targetContext?.streams?.getDirectPlaylist(key, sourceId, userId)
        if (!directList.isNullOrEmpty()) return directList
    }
    return findPlaylistInAnyContext(key, sourceId, userId)
}

private suspend fun PluginManager.findPlaylistInAnyContext(
    key: MediaKey,
    sourceId: String,
    userId: Uuid?
): List<MediaStream>? {
    for (context in pluginContexts.values) {
        val list = context.streams.getDirectPlaylist(key, sourceId, userId)
        if (!list.isNullOrEmpty()) return list
    }
    return null
}

suspend fun PluginManager.searchSources(key: MediaKey, userId: Uuid, forceRefresh: Boolean = false) {
    coreIntegrations.searchSources(key, userId, forceRefresh)
}

suspend fun PluginManager.handleAction(action: ServerAction, userId: Uuid?): ActionResult {
    val actionClass = action::class
    for (context in pluginContexts.values) {
        val handler = context.actions.handlers[actionClass]
        if (handler != null) {
            return handler.invoke(action, userId)
        }
    }
    return ActionResult.Error(HTTP_NOT_FOUND_STATUS, "No handler found for action ${actionClass.simpleName.orEmpty()}")
}
