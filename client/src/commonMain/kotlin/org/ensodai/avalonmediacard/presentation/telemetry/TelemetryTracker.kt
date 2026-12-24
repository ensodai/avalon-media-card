package org.ensodai.avalonmediacard.presentation.telemetry

import androidx.compose.runtime.compositionLocalOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.presentation.navigation.MissingCompositionLocalException
import org.ensodai.avalonmediacard.contract.model.ClickstreamContext
import org.ensodai.avalonmediacard.contract.model.ClickstreamEventType
import org.ensodai.avalonmediacard.contract.model.ClickstreamPayload
import org.ensodai.avalonmediacard.contract.model.ClickstreamTargetType
import org.ensodai.avalonmediacard.contract.model.TelemetryEvent
import org.ensodai.avalonmediacard.contract.rpc.TelemetryRpcService
import org.koin.core.annotation.Single
import kotlin.time.Clock

private val logger = AppLogging.logger("TelemetryTracker")

interface TelemetryTracker {
    fun logClick(
        targetType: ClickstreamTargetType,
        targetId: String,
        context: ClickstreamContext,
        payload: ClickstreamPayload = ClickstreamPayload.Empty
    )

    fun logPageView(
        context: ClickstreamContext,
        dwellTimeMs: Long,
        targetType: ClickstreamTargetType? = null,
        targetId: String? = null
    )

    fun logImpressions(items: List<ClickstreamPayload.ImpressionItem>, context: ClickstreamContext)
    fun logScrollDepth(context: ClickstreamContext, maxDepth: Double)
    fun logSearch(query: String)
    fun logPlaybackStop(targetType: ClickstreamTargetType, targetId: String, completionPercentage: Double)
    fun startScreenSession() // called when screen changes to reset impression caches
}

@Single
class TelemetryTrackerImpl(
    private val telemetryRpcService: TelemetryRpcService
) : TelemetryTracker {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val seenImpressions = mutableSetOf<String>()

    override fun startScreenSession() {
        seenImpressions.clear()
    }

    override fun logSearch(query: String) {
        if (query.isBlank()) return
        sendEvent(
            TelemetryEvent(
                eventType = ClickstreamEventType.SEARCH,
                context = ClickstreamContext.SEARCH_PAGE,
                payload = ClickstreamPayload.SearchEvent(query),
                timestamp = Clock.System.now()
            )
        )
    }

    override fun logPlaybackStop(
        targetType: ClickstreamTargetType,
        targetId: String,
        completionPercentage: Double
    ) {
        sendEvent(
            TelemetryEvent(
                eventType = ClickstreamEventType.PLAYBACK_STOP,
                targetType = targetType,
                targetId = targetId,
                context = ClickstreamContext.DETAILS_PAGE, // Player opens from Details
                payload = ClickstreamPayload.PlaybackStop(completionPercentage),
                timestamp = Clock.System.now()
            )
        )
    }

    override fun logClick(
        targetType: ClickstreamTargetType,
        targetId: String,
        context: ClickstreamContext,
        payload: ClickstreamPayload
    ) {
        sendEvent(
            TelemetryEvent(
                eventType = ClickstreamEventType.CLICK,
                targetType = targetType,
                targetId = targetId,
                context = context,
                payload = payload,
                timestamp = Clock.System.now()
            )
        )
    }

    override fun logPageView(
        context: ClickstreamContext,
        dwellTimeMs: Long,
        targetType: ClickstreamTargetType?,
        targetId: String?
    ) {
        sendEvent(
            TelemetryEvent(
                eventType = ClickstreamEventType.PAGE_VIEW,
                targetType = targetType,
                targetId = targetId,
                context = context,
                dwellTimeMs = dwellTimeMs,
                timestamp = Clock.System.now()
            )
        )
    }

    override fun logImpressions(items: List<ClickstreamPayload.ImpressionItem>, context: ClickstreamContext) {
        val unseen = items.filter { !seenImpressions.contains(it.id) }
        if (unseen.isEmpty()) return

        seenImpressions.addAll(unseen.map { it.id })
        sendEvent(
            TelemetryEvent(
                eventType = ClickstreamEventType.IMPRESSION_BATCH,
                context = context,
                payload = ClickstreamPayload.ImpressionBatch(unseen),
                timestamp = Clock.System.now()
            )
        )
    }

    override fun logScrollDepth(context: ClickstreamContext, maxDepth: Double) {
        sendEvent(
            TelemetryEvent(
                eventType = ClickstreamEventType.SCROLL,
                context = context,
                payload = ClickstreamPayload.ScrollDepth(maxDepth),
                timestamp = Clock.System.now()
            )
        )
    }

    private fun sendEvent(event: TelemetryEvent) {
        scope.launch {
            try {
                telemetryRpcService.logEvent(event)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.w(e) { "Failed to send telemetry event: ${event.eventType}" }
            }
        }
    }
}

val LocalTelemetryTracker = compositionLocalOf<TelemetryTracker> {
    throw MissingCompositionLocalException("No TelemetryTracker provided")
}
