package org.ensodai.avalonmediacard.feature.aiRecommendations.application

import java.util.concurrent.ConcurrentHashMap
import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.ensodai.avalonmediacard.coroutines.AppDispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.model.AiRecommendationProgressEvent
import org.ensodai.avalonmediacard.contract.model.StartAiRecommendationRequest
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory

private data class ActiveRunSnapshot(
    val sessionId: String = "",
    val lastWave: AiRecommendationProgressEvent.WaveStarted? = null,
    val redThread: AiRecommendationProgressEvent.RedThreadDiscovered? = null,
    val candidatePool: AiRecommendationProgressEvent.CandidatePoolDiscovered? = null,
    val criticVerdicts: AiRecommendationProgressEvent.CriticVerdictsDiscovered? = null,
    val groundingStats: AiRecommendationProgressEvent.TmdbGroundingStats? = null,
    val criticSummary: AiRecommendationProgressEvent.CriticSummary? = null,
    val terminal: AiRecommendationProgressEvent? = null
) {
    fun withEvent(event: AiRecommendationProgressEvent): ActiveRunSnapshot {
        val nextSessionId = event.sessionId.ifBlank { sessionId }
        return when (event) {
            is AiRecommendationProgressEvent.WaveStarted -> copy(sessionId = nextSessionId, lastWave = event)
            is AiRecommendationProgressEvent.RedThreadDiscovered -> copy(sessionId = nextSessionId, redThread = event)
            is AiRecommendationProgressEvent.CandidatePoolDiscovered ->
                copy(sessionId = nextSessionId, candidatePool = event)
            is AiRecommendationProgressEvent.CriticVerdictsDiscovered ->
                copy(sessionId = nextSessionId, criticVerdicts = event)
            is AiRecommendationProgressEvent.TmdbGroundingStats ->
                copy(sessionId = nextSessionId, groundingStats = event)
            is AiRecommendationProgressEvent.CriticSummary -> copy(sessionId = nextSessionId, criticSummary = event)
            is AiRecommendationProgressEvent.Completed,
            is AiRecommendationProgressEvent.Failed -> copy(sessionId = nextSessionId, terminal = event)
        }
    }

    fun toOrderedEvents(): List<AiRecommendationProgressEvent> =
        listOfNotNull(lastWave, redThread, candidatePool, groundingStats, criticVerdicts, criticSummary, terminal)
}

private class ActiveRecommendationRun(
    val requestSignature: StartAiRecommendationRequest
) {
    val snapshot = MutableStateFlow(ActiveRunSnapshot())

    fun record(event: AiRecommendationProgressEvent) {
        snapshot.update { it.withEvent(event) }
    }

    fun isFinished(): Boolean = snapshot.value.terminal != null
}

/**
 * Decouples AI recommendation pipeline execution from the caller's WebSocket lifecycle.
 * Reconnecting clients reattach to the already-running pipeline and receive current state
 * instead of spawning duplicate RUNNING sessions.
 */
@Single
class AiRecommendationRunManager(
    private val orchestrator: AiRecommendationOrchestrator,
    appDispatchers: AppDispatchers
) {
    private val logger = LoggerFactory.getLogger(AiRecommendationRunManager::class.java)
    private val scope = CoroutineScope(SupervisorJob() + appDispatchers.pluginIo)
    private val activeRuns = ConcurrentHashMap<Uuid, ActiveRecommendationRun>()

    fun startOrAttach(
        userId: Uuid,
        request: StartAiRecommendationRequest
    ): Flow<AiRecommendationProgressEvent> = flow {
        val (run, isNew) = acquireOrCreateRun(userId, request)
        if (!isNew) {
            val currentWave = run.snapshot.value.lastWave?.wave
            logger.info("AI client reattached to active run [userId={}, currentWave={}]", userId, currentWave)
        }
        streamRunSnapshot(run)
    }

    fun attach(userId: Uuid, sessionId: String): Flow<AiRecommendationProgressEvent> = flow {
        val run = activeRuns[userId] ?: return@flow
        val currentSessionId = run.snapshot.value.sessionId
        if (currentSessionId.isNotEmpty() && currentSessionId != sessionId) return@flow
        logger.info("AI client attached to session [userId={}, sessionId={}]", userId, sessionId)
        streamRunSnapshot(run)
    }

    private suspend fun FlowCollector<AiRecommendationProgressEvent>.streamRunSnapshot(run: ActiveRecommendationRun) {
        val emitted = mutableSetOf<AiRecommendationProgressEvent>()
        var shouldContinue = true
        run.snapshot.takeWhile { shouldContinue }.collect { state ->
            state.toOrderedEvents().forEach { event ->
                if (emitted.add(event)) {
                    emit(event)
                }
            }
            if (state.terminal != null) {
                shouldContinue = false
            }
        }
    }

    private fun acquireOrCreateRun(
        userId: Uuid,
        request: StartAiRecommendationRequest
    ): Pair<ActiveRecommendationRun, Boolean> {
        var created = false
        val run = activeRuns.compute(userId) { _, existing ->
            if (existing != null && !existing.isFinished() && existing.requestSignature == request) {
                existing
            } else {
                created = true
                ActiveRecommendationRun(request)
            }
        } ?: throw AiRunRegistrationException("Failed to register active AI recommendation run")

        if (created) {
            launchBackgroundRun(userId, run, request)
        }
        return run to created
    }

    private fun launchBackgroundRun(
        userId: Uuid,
        run: ActiveRecommendationRun,
        request: StartAiRecommendationRequest
    ) {
        logger.info(
            "Starting background AI pipeline [userId={}, title='{}', inputs={}]",
            userId,
            request.title,
            request.inputItems.size
        )
        scope.launch {
            try {
                orchestrator.runPipeline(userId, request).collect(run::record)
            } catch (e: CancellationException) {
                logger.warn("Background AI pipeline cancelled [userId={}, reason={}]", userId, e.message)
                throw e
            } finally {
                activeRuns.remove(userId, run)
                logger.info("Background AI pipeline finished [userId={}]", userId)
            }
        }
    }
}

class AiRunRegistrationException(message: String) : RuntimeException(message)
