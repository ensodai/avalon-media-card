package org.ensodai.avalonmediacard.feature.aiRecommendations.application

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.ensodai.avalonmediacard.contract.common.ContractJson
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.AiRecommendationCardDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSlotCategory
import org.ensodai.avalonmediacard.contract.model.AiTargetMediaType
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiModelTier
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiPipelineConfig
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiPromptLibrary
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiThinkingLevel
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AuditItem
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AuditOutput
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.CriticItem
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.CriticOutput
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.PitchItem
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.PitchOutput
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.PortfolioPick
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.RankerOutput
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.ResolvedAiCredentials
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.OptionalImagePath
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.VerifiedTmdbCandidate
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory

private val SLOT_ORDER = listOf(
    AiRecommendationSlotCategory.EXACT_NERVE_HIT,
    AiRecommendationSlotCategory.HIDDEN_GEM_CLASSIC,
    AiRecommendationSlotCategory.LATERAL_GENRE_SHIFT,
    AiRecommendationSlotCategory.CLEVER_INVERSION
)

/**
 * Executes Waves 6-7 of the recommendation pipeline: devil's advocate critic,
 * portfolio ranking with hard diversity rules, copywriting, and spoiler auditing.
 */
@Single
class AiSelectionAndCardsStage(
    private val stageRunner: AiStageRunner
) {
    private val logger = LoggerFactory.getLogger(AiSelectionAndCardsStage::class.java)

    suspend fun criticize(
        credentials: ResolvedAiCredentials,
        target: AiTargetMediaType,
        profileJson: String,
        candidates: List<VerifiedTmdbCandidate>
    ): List<CriticItem> {
        val spec = StageSpec(
            name = "devils_advocate",
            tier = AiModelTier.CRITIC,
            thinkingLevel = AiThinkingLevel.MEDIUM,
            maxOutputTokens = AiPipelineConfig.CRITIC_MAX_TOKENS
        )
        val outputs = coroutineScope {
            candidates.chunked(AiPipelineConfig.CRITIC_BATCH_SIZE).map { batch ->
                async {
                    val payload = buildJsonObject {
                        put("latentProfile", ContractJson.parseToJsonElement(profileJson))
                        put("candidates", JsonArray(batch.map { AiPromptInputs.candidateFacts(it) }))
                    }
                    stageRunner.run(
                        credentials,
                        spec,
                        CriticOutput.serializer(),
                        AiPromptLibrary.criticSystem(target).value,
                        payload.toString()
                    )
                }
            }.awaitAll()
        }
        return outputs.flatMap { it.items }
    }

    suspend fun rankPortfolio(
        credentials: ResolvedAiCredentials,
        profileJson: String,
        survivors: List<AiPortfolioRules.ScoredCandidate>
    ): List<PortfolioPick> {
        val spec = StageSpec(
            name = "portfolio_ranker",
            tier = AiModelTier.DEEP,
            thinkingLevel = AiThinkingLevel.HIGH,
            maxOutputTokens = AiPipelineConfig.RANKER_MAX_TOKENS
        )
        val payload = buildRankerPayload(profileJson, survivors)
        val ranked = suspendRunCatching {
            stageRunner.run(
                credentials,
                spec,
                RankerOutput.serializer(),
                AiPromptLibrary.rankerSystem.value,
                payload
            )
        }.onFailure { error ->
            logger.warn("Portfolio ranker failed, falling back to deterministic fill: {}", error.message)
        }.getOrNull()
        return AiPortfolioSelector.enforceRules(ranked?.picks.orEmpty(), survivors)
    }

    suspend fun writeCards(
        credentials: ResolvedAiCredentials,
        target: AiTargetMediaType,
        picks: List<PortfolioPick>,
        survivors: List<AiPortfolioRules.ScoredCandidate>,
        anchorTitles: List<String>,
        redThread: String
    ): List<AiRecommendationCardDto> {
        val byId = survivors.associate { it.candidate.tmdbId to it.candidate }
        val pickCandidates = picks.mapNotNull { pick -> byId[pick.tmdbId]?.let { pick to it } }
        val pitches = generatePitches(credentials, target, pickCandidates, anchorTitles, redThread)
        val audited = auditPitches(credentials, pickCandidates, pitches)
        return assembleCards(pickCandidates, pitches, audited)
    }

    private fun buildRankerPayload(
        profileJson: String,
        survivors: List<AiPortfolioRules.ScoredCandidate>
    ): String = buildJsonObject {
        put("latentProfile", ContractJson.parseToJsonElement(profileJson))
        put(
            "survivors",
            JsonArray(
                survivors.map { scored ->
                    buildJsonObject {
                        AiPromptInputs.candidateFacts(scored.candidate)
                            .forEach { (key, value) -> put(key, value) }
                        put("criticScoreTotal", scored.critic.atomicScores.total)
                        put("criticAttack", scored.critic.devilsAdvocateAttack.value)
                        put("formatNote", scored.critic.formatNote.value)
                    }
                }
            )
        )
    }.toString()

    private suspend fun generatePitches(
        credentials: ResolvedAiCredentials,
        target: AiTargetMediaType,
        pickCandidates: List<Pair<PortfolioPick, VerifiedTmdbCandidate>>,
        anchorTitles: List<String>,
        redThread: String
    ): Map<Int, PitchItem> {
        val copySpec = StageSpec(
            name = "copywriter",
            tier = AiModelTier.BALANCED,
            thinkingLevel = AiThinkingLevel.LOW,
            maxOutputTokens = AiPipelineConfig.COPYWRITER_MAX_TOKENS
        )
        val systemPrompt = AiPromptLibrary.copywriterSystem(target).value
        val pitchOutputs = coroutineScope {
            pickCandidates.chunked(AiPipelineConfig.COPYWRITER_BATCH_SIZE).map { batch ->
                async {
                    val payload = buildCopywriterPayload(batch, anchorTitles, redThread)
                    stageRunner.run(credentials, copySpec, PitchOutput.serializer(), systemPrompt, payload)
                }
            }.awaitAll()
        }
        return pitchOutputs.flatMap { it.pitches }.associateBy { it.tmdbId }
    }

    private fun buildCopywriterPayload(
        batch: List<Pair<PortfolioPick, VerifiedTmdbCandidate>>,
        anchorTitles: List<String>,
        redThread: String
    ): String = buildJsonObject {
        put("redThread", redThread)
        put("userInputTitles", JsonArray(anchorTitles.map { JsonPrimitive(it) }))
        put(
            "picks",
            JsonArray(
                batch.map { (pick, candidate) ->
                    buildJsonObject {
                        AiPromptInputs.candidateFacts(candidate).forEach { (key, value) -> put(key, value) }
                        put("slot", pick.slotCategory.name)
                    }
                }
            )
        )
    }.toString()

    private suspend fun auditPitches(
        credentials: ResolvedAiCredentials,
        pickCandidates: List<Pair<PortfolioPick, VerifiedTmdbCandidate>>,
        pitches: Map<Int, PitchItem>
    ): Map<Int, AuditItem> {
        val auditSpec = StageSpec(
            name = "spoiler_auditor",
            tier = AiModelTier.FAST,
            thinkingLevel = AiThinkingLevel.MEDIUM,
            maxOutputTokens = AiPipelineConfig.AUDITOR_MAX_TOKENS
        )
        val auditPayload = buildAuditPayload(pickCandidates, pitches)
        return suspendRunCatching {
            stageRunner.run(
                credentials,
                auditSpec,
                AuditOutput.serializer(),
                AiPromptLibrary.auditorSystem.value,
                auditPayload
            )
        }.onFailure { error ->
            logger.warn("Spoiler auditor failed, using unaudited copy: {}", error.message)
        }.getOrNull()
            ?.items?.associateBy { it.tmdbId }.orEmpty()
    }

    private fun buildAuditPayload(
        pickCandidates: List<Pair<PortfolioPick, VerifiedTmdbCandidate>>,
        pitches: Map<Int, PitchItem>
    ): String = buildJsonObject {
        put(
            "cards",
            JsonArray(
                pickCandidates.mapNotNull { (_, candidate) ->
                    val pitch = pitches[candidate.tmdbId] ?: return@mapNotNull null
                    buildJsonObject {
                        put("tmdbId", candidate.tmdbId)
                        put("tmdbOverview", candidate.overview.value)
                        put("hookBadge", pitch.hookBadge.value)
                        put("whyItFits", pitch.whyItFits.value)
                        put("freshTwist", pitch.freshTwist.value)
                    }
                }
            )
        )
    }.toString()

    private fun assembleCards(
        pickCandidates: List<Pair<PortfolioPick, VerifiedTmdbCandidate>>,
        pitches: Map<Int, PitchItem>,
        audited: Map<Int, AuditItem>
    ): List<AiRecommendationCardDto> = pickCandidates
        .mapNotNull { (pick, candidate) ->
            val pitch = pitches[candidate.tmdbId] ?: return@mapNotNull null
            val audit = audited[candidate.tmdbId]
            AiRecommendationCardDto(
                tmdbId = candidate.tmdbId,
                mediaType = candidate.mediaType,
                title = candidate.title.value,
                originalTitle = candidate.originalTitle.value,
                releaseYear = candidate.releaseYear,
                posterPath = (candidate.posterPath as? OptionalImagePath.Present)?.path?.value,
                backdropPath = (candidate.backdropPath as? OptionalImagePath.Present)?.path?.value,
                voteAverage = candidate.voteAverage,
                voteCount = candidate.voteCount,
                slotCategory = pick.slotCategory,
                hookBadge = audit?.finalHookBadge?.value ?: pitch.hookBadge.value,
                whyItFits = audit?.finalWhyItFits?.value ?: pitch.whyItFits.value,
                freshTwist = audit?.finalFreshTwist?.value ?: pitch.freshTwist.value,
                anchorInputTitles = pitch.anchorInputTitles.map { it.value }
            )
        }
        .sortedBy { SLOT_ORDER.indexOf(it.slotCategory) }
}
