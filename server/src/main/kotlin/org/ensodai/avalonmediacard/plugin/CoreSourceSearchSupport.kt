package org.ensodai.avalonmediacard.plugin

import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.StreamType
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.slot.SlotState
import org.ensodai.avalonmediacard.contract.slot.SlotUpdate

internal suspend fun emitSourcesForAllPlugins(
    pluginContexts: Map<String, PluginContext>,
    key: MediaKey,
    userId: Uuid
) {
    coroutineScope {
        for ((pluginId, context) in pluginContexts) {
            launchPluginSourceFetch(this, pluginId, context, key, userId)
        }
    }
}

private fun launchPluginSourceFetch(
    scope: CoroutineScope,
    pluginId: String,
    context: PluginContext,
    key: MediaKey,
    userId: Uuid
) {
    val streamFlow = context.streams.getStreams(key, season = null, episode = null, userId = userId) ?: return
    scope.launch {
        val providerTitle = context.pluginName.ifBlank {
            pluginId.replaceFirstChar { it.uppercase() }
        }
        context.updater.emitSlotUpdate(userId, key, SlotUpdate(SlotId.MediaSources, pluginId, SlotState.Loading()))
        val collectedStreams = mutableListOf<MediaStream>()
        try {
            streamFlow.collect { stream -> collectedStreams.add(stream) }
            emitMediaSourcesContent(context, userId, key, pluginId, providerTitle, collectedStreams)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            context.logger.error("Error fetching streams for plugin $pluginId", e)
            emitMediaSourcesContent(context, userId, key, pluginId, providerTitle, emptyList())
        }
    }
}

private suspend fun emitMediaSourcesContent(
    context: PluginContext,
    userId: Uuid,
    key: MediaKey,
    pluginId: String,
    providerTitle: String,
    streams: List<MediaStream>
) {
    val subFilters = if (streams.isEmpty()) emptyList() else buildSubFilters(streams, key)
    context.updater.emitSlotUpdate(
        userId,
        key,
        SlotUpdate(
            slotId = SlotId.MediaSources,
            nodeId = pluginId,
            state = SlotState.Content(
                SlotData.MediaSources(
                    sources = streams,
                    mediaKey = key,
                    providerId = pluginId,
                    providerTitle = providerTitle,
                    subFilters = subFilters
                )
            )
        )
    )
}

internal fun buildSubFilters(streams: List<MediaStream>, key: MediaKey): List<SlotData.SourceSubFilter> {
    val explicitGroups = streams
        .mapNotNull { stream -> stream.subFilterId?.takeIf { it.isNotBlank() }?.let { it to stream } }
        .groupBy(keySelector = { it.first }, valueTransform = { it.second })
    val result = when {
        explicitGroups.isNotEmpty() -> explicitGroups.map { (id, list) ->
            SlotData.SourceSubFilter(id = id, label = list.firstOrNull()?.subFilterLabel ?: id, count = list.size)
        }
        key.type == EntityType.TV -> buildSeasonSubFilters(streams)
        else -> buildTrackerSubFilters(streams)
    }
    return if (result.isEmpty() && key.type == EntityType.TV) buildTrackerSubFilters(streams) else result
}

private fun buildSeasonSubFilters(streams: List<MediaStream>): List<SlotData.SourceSubFilter> {
    val seasonGroups = streams
        .mapNotNull { stream -> stream.seasonNumber?.let { it to stream } }
        .groupBy(keySelector = { it.first }, valueTransform = { it.second })
        .toSortedMap()
    if (seasonGroups.size <= 1) return emptyList()
    return seasonGroups.map { (season, list) ->
        SlotData.SourceSubFilter(id = "season_$season", label = "Season $season", count = list.size)
    }
}

private fun buildTrackerSubFilters(streams: List<MediaStream>): List<SlotData.SourceSubFilter> {
    val hasTrackers = streams.any { it.type == StreamType.Torrent || it.type == StreamType.Magnet }
    val trackerGroups = if (hasTrackers) {
        streams.filter { it.sourceName.isNotBlank() }.groupBy { it.sourceName }
    } else {
        emptyMap()
    }
    return if (trackerGroups.size > 1) {
        trackerGroups.map { (tracker, list) ->
            SlotData.SourceSubFilter(id = "tracker_${tracker.lowercase()}", label = tracker, count = list.size)
        }
    } else {
        emptyList()
    }
}
