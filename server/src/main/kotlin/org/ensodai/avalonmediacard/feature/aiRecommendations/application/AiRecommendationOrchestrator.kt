package org.ensodai.avalonmediacard.feature.aiRecommendations.application

import kotlin.time.TimeSource
import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import org.ensodai.avalonmediacard.contract.common.ContractJson
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.AiCandidatePreviewDto
import org.ensodai.avalonmediacard.contract.model.AiCandidateVerdictDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationCardDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationFailure
import org.ensodai.avalonmediacard.contract.model.AiRecommendationProgressEvent
import org.ensodai.avalonmediacard.contract.model.AiRecommendationWave
import org.ensodai.avalonmediacard.contract.model.StartAiRecommendationRequest
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiPipelineConfig
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiPipelineException
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.HardExclusionSet
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.LatentProfileOutput
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.ResolvedAiCredentials
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.StrategistOutput
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.OptionalImagePath
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.VerifiedTmdbCandidate
import org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.AiRecommendationSessionRepository
import org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.AiSettingsRepository
import org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.tmdb.TmdbAiResolver
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory

private data class TasteContext(
    val exclusions: HardExclusionSet,
    val profile: LatentProfileOutput,
    val profileJson: String,
    val anchorTitles: List<String>,
    val strategy: StrategistOutput
)

/**
 * 8-wave durable DAG: TMDB hydration -> narrative DNA -> taste profile -> divergent strategy ->
 * parallel researchers -> TMDB grounding -> critic + portfolio -> copywriter + spoiler audit.
 */
@Single
class AiRecommendationOrchestrator(
    private val aiSettingsRepository: AiSettingsRepository,
    private val sessionRepository: AiRecommendationSessionRepository,
    private val tmdbAiResolver: TmdbAiResolver,
    private val tasteProfileStage: AiTasteProfileStage,
    private val candidateDiscoveryStage: AiCandidateDiscoveryStage,
    private val selectionAndCardsStage: AiSelectionAndCardsStage
) {
    private val logger = LoggerFactory.getLogger(AiRecommendationOrchestrator::class.java)

    fun runPipeline(
        userId: Uuid,
        request: StartAiRecommendationRequest
    ): Flow<AiRecommendationProgressEvent> = flow {
        val credentials = aiSettingsRepository.resolveCredentials(userId)
        if (credentials == null) {
            emit(failed("", AiRecommendationFailure.RequestError.KeyNotConfigured))
            return@flow
        }
        if (request.inputItems.isEmpty()) {
            emit(failed("", AiRecommendationFailure.RequestError.EmptyInput))
            return@flow
        }
        val session = sessionRepository.createSession(
            userId = userId,
            title = request.title,
            targetMediaType = request.targetMediaType,
            userNote = request.userNote,
            inputItems = request.inputItems
        )
        runGuardedPipeline(userId, Uuid.parse(session.id), session.id, credentials, request)
    }

    private suspend fun FlowCollector<AiRecommendationProgressEvent>.runGuardedPipeline(
        userId: Uuid,
        sessionUuid: Uuid,
        sessionId: String,
        credentials: ResolvedAiCredentials,
        request: StartAiRecommendationRequest
    ) {
        try {
            suspendRunCatching {
                executeWaves(userId, sessionUuid, sessionId, credentials, request)
            }.onFailure { e ->
                if (e is AiPipelineException) {
                    logger.warn("AI pipeline failed [sessionId={}, failure={}]: {}", sessionId, e.failure, e.message)
                    sessionRepository.markFailed(sessionUuid, e.message.orEmpty())
                    emit(failed(sessionId, e.failure))
                } else {
                    logger.error("AI pipeline crashed [sessionId={}]", sessionId, e)
                    val detail = e.message ?: e::class.simpleName.orEmpty()
                    sessionRepository.markFailed(sessionUuid, detail)
                    emit(failed(sessionId, AiRecommendationFailure.RuntimeError.UnexpectedPipelineError(detail)))
                }
            }
        } catch (e: CancellationException) {
            logger.warn("AI pipeline cancelled [sessionId={}, reason={}]", sessionId, e.message)
            withContext(NonCancellable) { sessionRepository.markCancelled(sessionUuid) }
            throw e
        }
    }

    private suspend fun FlowCollector<AiRecommendationProgressEvent>.executeWaves(
        userId: Uuid,
        sessionUuid: Uuid,
        sessionId: String,
        credentials: ResolvedAiCredentials,
        request: StartAiRecommendationRequest
    ) {
        val runMark = TimeSource.Monotonic.markNow()
        logger.info("AI pipeline started [sessionId={}, inputs={}]", sessionId, request.inputItems.size)
        val taste = buildTasteContext(userId, sessionUuid, sessionId, credentials, request)
        val cards = discoverAndWriteCards(sessionId, credentials, request, taste)
        val completed = sessionRepository.markCompleted(userId, sessionUuid, cards)
        logger.info(
            "AI pipeline completed [sessionId={}, cards={}, elapsedMs={}]",
            sessionId,
            cards.size,
            runMark.elapsedNow().inWholeMilliseconds
        )
        emit(AiRecommendationProgressEvent.Completed(sessionId, completed))
    }

    private suspend fun FlowCollector<AiRecommendationProgressEvent>.buildTasteContext(
        userId: Uuid,
        sessionUuid: Uuid,
        sessionId: String,
        credentials: ResolvedAiCredentials,
        request: StartAiRecommendationRequest
    ): TasteContext {
        emit(wave(sessionId, AiRecommendationWave.TMDB_HYDRATION))
        val (hydrated, exclusions) = tmdbAiResolver.hydrateInputs(userId, request.inputItems)
        if (hydrated.isEmpty()) {
            throw AiPipelineException(AiRecommendationFailure.RequestError.TmdbHydrationFailed)
        }
        val mediaById = hydrated.associateBy { it.tmdbId }
        emit(wave(sessionId, AiRecommendationWave.NARRATIVE_DNA))
        val dna = tasteProfileStage.decompose(credentials, hydrated)

        emit(wave(sessionId, AiRecommendationWave.RED_THREAD))
        val profileResult = tasteProfileStage.buildLatentProfile(
            credentials, dna, mediaById, hydrated, request.userNote
        )
        val profileJson = ContractJson.encodeToString(LatentProfileOutput.serializer(), profileResult.profile)
        sessionRepository.updateRedThread(
            sessionId = sessionUuid,
            redThreadSummary = profileResult.profile.redThreadSummary.value,
            latentProfileJson = profileJson,
            sessionTitle = profileResult.profile.sessionTitle.value
        )
        emit(AiRecommendationProgressEvent.RedThreadDiscovered(sessionId, profileResult.profile.redThreadSummary.value))

        emit(wave(sessionId, AiRecommendationWave.SEARCH_STRATEGY))
        val strategy = tasteProfileStage.planStrategy(credentials, profileJson)
        return TasteContext(exclusions, profileResult.profile, profileJson, profileResult.anchorTitles, strategy)
    }

    private suspend fun FlowCollector<AiRecommendationProgressEvent>.discoverAndWriteCards(
        sessionId: String,
        credentials: ResolvedAiCredentials,
        request: StartAiRecommendationRequest,
        taste: TasteContext
    ): List<AiRecommendationCardDto> {
        emit(wave(sessionId, AiRecommendationWave.RESEARCHERS))
        val rawCandidates = candidateDiscoveryStage.research(
            credentials, request.targetMediaType, taste.profileJson, taste.strategy, taste.anchorTitles
        )

        emit(wave(sessionId, AiRecommendationWave.TMDB_GROUNDING))
        val grounded = candidateDiscoveryStage.ground(
            credentials, request, rawCandidates, taste.exclusions, taste.profileJson, taste.strategy
        )
        emit(
            AiRecommendationProgressEvent.TmdbGroundingStats(
                sessionId = sessionId,
                totalCandidates = grounded.totalRaw,
                verifiedCount = grounded.verified.size,
                filteredOutCount = grounded.totalRaw - grounded.verified.size
            )
        )
        if (grounded.verified.isEmpty()) {
            throw AiPipelineException(AiRecommendationFailure.StageError.NoGroundedCandidates)
        }
        val previews = grounded.verified.map { candidate ->
            AiCandidatePreviewDto(
                tmdbId = candidate.tmdbId,
                mediaType = candidate.mediaType,
                title = candidate.title.value,
                releaseYear = candidate.releaseYear,
                posterPath = (candidate.posterPath as? OptionalImagePath.Present)?.path?.value
            )
        }
        emit(AiRecommendationProgressEvent.CandidatePoolDiscovered(sessionId = sessionId, candidates = previews))
        return evaluateAndFormatCards(sessionId, credentials, request, taste, grounded.verified)
    }

    private suspend fun FlowCollector<AiRecommendationProgressEvent>.evaluateAndFormatCards(
        sessionId: String,
        credentials: ResolvedAiCredentials,
        request: StartAiRecommendationRequest,
        taste: TasteContext,
        verified: List<VerifiedTmdbCandidate>
    ): List<AiRecommendationCardDto> {
        emit(wave(sessionId, AiRecommendationWave.CRITIC_PORTFOLIO))
        val critic = selectionAndCardsStage.criticize(
            credentials, request.targetMediaType, taste.profileJson, verified
        )
        val survivors = AiPortfolioRules.selectSurvivors(verified, critic, AiPipelineConfig.MIN_SURVIVORS)
        if (survivors.isEmpty()) {
            throw AiPipelineException(AiRecommendationFailure.StageError.CriticRejectedAll)
        }
        val survivorIds = survivors.map { it.candidate.tmdbId }.toSet()
        val criticById = critic.associateBy { it.tmdbId }
        val verdicts = verified.map { candidate ->
            val passed = candidate.tmdbId in survivorIds
            val item = criticById[candidate.tmdbId]
            val reason = if (passed) {
                item?.defenseRebuttal?.value.orEmpty()
            } else {
                item?.devilsAdvocateAttack?.value.orEmpty()
            }
            AiCandidateVerdictDto(tmdbId = candidate.tmdbId, passed = passed, reason = reason)
        }
        emit(AiRecommendationProgressEvent.CriticVerdictsDiscovered(sessionId = sessionId, verdicts = verdicts))
        emit(
            AiRecommendationProgressEvent.CriticSummary(
                sessionId = sessionId,
                rejectedCount = verified.size - survivors.size,
                passedCount = survivors.size
            )
        )
        val picks = selectionAndCardsStage.rankPortfolio(credentials, taste.profileJson, survivors)

        emit(wave(sessionId, AiRecommendationWave.CARD_WRITING))
        val cards = selectionAndCardsStage.writeCards(
            credentials, request.targetMediaType, picks, survivors, taste.anchorTitles,
            taste.profile.redThreadSummary.value
        )
        if (cards.isEmpty()) {
            throw AiPipelineException(AiRecommendationFailure.StageError.CardGenerationEmpty)
        }
        return cards
    }

    private fun wave(sessionId: String, wave: AiRecommendationWave): AiRecommendationProgressEvent.WaveStarted {
        logger.info("AI wave started [sessionId={}, wave={}({})]", sessionId, wave.stepIndex, wave.name)
        return AiRecommendationProgressEvent.WaveStarted(sessionId = sessionId, wave = wave)
    }

    private fun failed(sessionId: String, failure: AiRecommendationFailure) =
        AiRecommendationProgressEvent.Failed(sessionId = sessionId, failure = failure)
}
