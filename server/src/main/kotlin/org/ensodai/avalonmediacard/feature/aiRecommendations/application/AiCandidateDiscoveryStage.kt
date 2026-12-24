package org.ensodai.avalonmediacard.feature.aiRecommendations.application

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.ensodai.avalonmediacard.contract.common.ContractJson
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.AiRecommendationFailure
import org.ensodai.avalonmediacard.contract.model.AiTargetMediaType
import org.ensodai.avalonmediacard.contract.model.StartAiRecommendationRequest
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiModelTier
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiPipelineConfig
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiPipelineException
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiPromptLibrary
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiThinkingLevel
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.HardExclusionSet
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.LlmCandidate
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.ResearchBrief
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.ResearcherId
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.ResearcherOutput
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.ResolvedAiCredentials
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.StrategistOutput
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.VerifiedTmdbCandidate
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.toRawCandidate
import org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.tmdb.TmdbAiResolver
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory

data class GroundedPool(
    val verified: List<VerifiedTmdbCandidate>,
    val totalRaw: Int
)

private data class ResearcherCallParams(
    val target: AiTargetMediaType,
    val profileJson: String,
    val brief: ResearchBrief,
    val banalityWarnings: List<String>,
    val anchorTitles: List<String>,
    val alreadyProposed: List<String>
)

private data class FilteredResolution(
    val verified: List<VerifiedTmdbCandidate>,
    val totalRawUnique: Int
)

/**
 * Executes Waves 4-5 of the recommendation pipeline: parallel researcher agents,
 * TMDB grounding with exclusion filtering, and optional backfill when too few pass.
 */
@Single
class AiCandidateDiscoveryStage(
    private val stageRunner: AiStageRunner,
    private val tmdbAiResolver: TmdbAiResolver
) {
    private val logger = LoggerFactory.getLogger(AiCandidateDiscoveryStage::class.java)

    suspend fun research(
        credentials: ResolvedAiCredentials,
        target: AiTargetMediaType,
        profileJson: String,
        strategy: StrategistOutput,
        anchorTitles: List<String>
    ): List<LlmCandidate> {
        val outputs = coroutineScope {
            strategy.researchBriefs.distinctBy { it.researcherId }.map { brief ->
                async {
                    val params = ResearcherCallParams(
                        target = target,
                        profileJson = profileJson,
                        brief = brief,
                        banalityWarnings = strategy.banalityWarnings.map { it.value },
                        anchorTitles = anchorTitles,
                        alreadyProposed = emptyList()
                    )
                    suspendRunCatching { researcherCall(credentials, params) }
                        .onFailure { error ->
                            logger.warn("Researcher {} failed: {}", brief.researcherId, error.message)
                        }
                        .getOrNull()
                }
            }.awaitAll()
        }
        val candidates = outputs.filterNotNull().flatMap { it.candidates }
        if (candidates.isEmpty()) {
            throw AiPipelineException(AiRecommendationFailure.StageError.ResearchersFailed)
        }
        return candidates
    }

    suspend fun ground(
        credentials: ResolvedAiCredentials,
        request: StartAiRecommendationRequest,
        rawCandidates: List<LlmCandidate>,
        exclusions: HardExclusionSet,
        profileJson: String,
        strategy: StrategistOutput
    ): GroundedPool {
        val first = resolveAndFilter(
            candidates = rawCandidates,
            exclusions = exclusions,
            includeRemakeOriginals = request.includeRemakeOriginals,
            targetMediaType = request.targetMediaType
        )
        if (first.verified.size >= AiPipelineConfig.MIN_VERIFIED_BEFORE_CRITIC) {
            return GroundedPool(first.verified, first.totalRawUnique)
        }
        val backfill = fetchBackfill(
            credentials = credentials,
            target = request.targetMediaType,
            profileJson = profileJson,
            strategy = strategy,
            alreadyProposed = rawCandidates.map { it.englishTitle.value }
        )
        return if (backfill == null) {
            GroundedPool(first.verified, first.totalRawUnique)
        } else {
            val second = resolveAndFilter(
                candidates = backfill.candidates,
                exclusions = exclusions,
                includeRemakeOriginals = request.includeRemakeOriginals,
                targetMediaType = request.targetMediaType
            )
            val known = first.verified.map { it.mediaType to it.tmdbId }.toSet()
            val extra = second.verified.filter { (it.mediaType to it.tmdbId) !in known }
            GroundedPool(
                verified = (first.verified + extra).shuffled(),
                totalRaw = first.totalRawUnique + second.totalRawUnique
            )
        }
    }

    private suspend fun resolveAndFilter(
        candidates: List<LlmCandidate>,
        exclusions: HardExclusionSet,
        includeRemakeOriginals: Boolean,
        targetMediaType: AiTargetMediaType
    ): FilteredResolution {
        val allowMovie = targetMediaType != AiTargetMediaType.TV
        val allowTv = targetMediaType != AiTargetMediaType.MOVIE
        val resolution = tmdbAiResolver.resolveAndFilterCandidates(
            rawCandidates = candidates.map { it.toRawCandidate() },
            exclusionSet = exclusions,
            includeRemakeOriginals = includeRemakeOriginals
        )
        return FilteredResolution(
            verified = resolution.verified.filter { AiPortfolioRules.targetMatches(it, allowTv, allowMovie) },
            totalRawUnique = resolution.totalRawUnique
        )
    }

    private suspend fun fetchBackfill(
        credentials: ResolvedAiCredentials,
        target: AiTargetMediaType,
        profileJson: String,
        strategy: StrategistOutput,
        alreadyProposed: List<String>
    ): ResearcherOutput? {
        val brief = strategy.researchBriefs.first().copy(quotaCandidates = AiPipelineConfig.BACKFILL_QUOTA)
        val params = ResearcherCallParams(
            target = target,
            profileJson = profileJson,
            brief = brief,
            banalityWarnings = strategy.banalityWarnings.map { it.value },
            anchorTitles = emptyList(),
            alreadyProposed = alreadyProposed
        )
        return suspendRunCatching { researcherCall(credentials, params) }
            .onFailure { error -> logger.warn("Backfill researcher failed: {}", error.message) }
            .getOrNull()
    }

    private suspend fun researcherCall(
        credentials: ResolvedAiCredentials,
        params: ResearcherCallParams
    ): ResearcherOutput {
        val tier = when (params.brief.researcherId) {
            ResearcherId.A_PSYCHOLOGY -> AiModelTier.BALANCED
            ResearcherId.B_POWER_INVERSION -> AiModelTier.CRITIC
            ResearcherId.C_WORLD_ARTHOUSE -> AiModelTier.DEEP
            ResearcherId.D_LATERAL_GENRE -> AiModelTier.BALANCED
        }
        val spec = StageSpec(
            name = "researcher_${params.brief.researcherId.name.lowercase()}",
            tier = tier,
            thinkingLevel = AiThinkingLevel.MEDIUM,
            maxOutputTokens = AiPipelineConfig.RESEARCHER_MAX_TOKENS
        )
        val payload = buildJsonObject {
            put("latentProfile", ContractJson.parseToJsonElement(params.profileJson))
            val serializedBrief = ContractJson.encodeToString(ResearchBrief.serializer(), params.brief)
            put("yourBrief", ContractJson.parseToJsonElement(serializedBrief))
            put("banalAnswersToAvoid", JsonArray(params.banalityWarnings.map { JsonPrimitive(it) }))
            put("userInputTitles", JsonArray(params.anchorTitles.map { JsonPrimitive(it) }))
            if (params.alreadyProposed.isNotEmpty()) {
                put("alreadyProposedTitles", JsonArray(params.alreadyProposed.map { JsonPrimitive(it) }))
            }
        }
        val system = if (params.alreadyProposed.isEmpty()) {
            AiPromptLibrary.researcherSystem(params.target).value
        } else {
            AiPromptLibrary.backfillResearcherSystem(params.target).value
        }
        return stageRunner.run(credentials, spec, ResearcherOutput.serializer(), system, payload.toString())
    }
}
