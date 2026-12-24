package org.ensodai.avalonmediacard.feature.aiRecommendations.application

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.ensodai.avalonmediacard.contract.common.ContractJson
import org.ensodai.avalonmediacard.contract.model.AiRecommendationFailure
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiModelTier
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiPipelineConfig
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiPipelineException
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiPromptLibrary
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiThinkingLevel
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.ClusteringOutput
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.DecomposerOutput
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.HydratedInputMedia
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.LatentProfileOutput
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.NarrativeDna
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.ResolvedAiCredentials
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.StrategistOutput
import org.koin.core.annotation.Single

private const val SINGLE_ITEM_BATCH_SIZE = 1

data class LatentProfileStageResult(
    val profile: LatentProfileOutput,
    val anchorTitles: List<String>
)

/**
 * Executes Waves 1-3 of the recommendation pipeline: narrative DNA decomposition,
 * interest clustering, latent taste profile synthesis, and divergent search strategy planning.
 */
@Single
class AiTasteProfileStage(
    private val stageRunner: AiStageRunner
) {
    suspend fun decompose(
        credentials: ResolvedAiCredentials,
        hydrated: List<HydratedInputMedia>
    ): List<NarrativeDna> {
        val batchSize = decompositionBatchSize(hydrated.size)
        val spec = StageSpec(
            name = "narrative_dna",
            tier = AiModelTier.FAST,
            thinkingLevel = AiThinkingLevel.MEDIUM,
            maxOutputTokens = AiPipelineConfig.DECOMPOSER_MAX_TOKENS
        )
        val validIds = hydrated.map { it.tmdbId }.toSet()
        val results = coroutineScope {
            hydrated.chunked(batchSize).map { batch ->
                async {
                    val payload = JsonArray(batch.map { AiPromptInputs.filmFacts(it) }).toString()
                    stageRunner.run(
                        credentials,
                        spec,
                        DecomposerOutput.serializer(),
                        AiPromptLibrary.decomposerSystem.value,
                        payload
                    )
                }
            }.awaitAll()
        }
        val dna = results.flatMap { it.films }.filter { it.tmdbId in validIds }.distinctBy { it.tmdbId }
        if (dna.isEmpty()) {
            throw AiPipelineException(AiRecommendationFailure.StageError.DecompositionEmpty)
        }
        return dna
    }

    private fun decompositionBatchSize(inputCount: Int): Int = when {
        inputCount <= AiPipelineConfig.PER_FILM_DECOMPOSITION_MAX_INPUTS -> SINGLE_ITEM_BATCH_SIZE
        inputCount <= AiPipelineConfig.LARGE_BATCH_THRESHOLD -> AiPipelineConfig.SMALL_BATCH_SIZE
        else -> AiPipelineConfig.LARGE_BATCH_SIZE
    }

    suspend fun buildLatentProfile(
        credentials: ResolvedAiCredentials,
        dna: List<NarrativeDna>,
        mediaById: Map<Int, HydratedInputMedia>,
        hydrated: List<HydratedInputMedia>,
        userNote: String?
    ): LatentProfileStageResult {
        val clustering = if (dna.size >= AiPipelineConfig.CLUSTERING_MIN_INPUTS) {
            cluster(credentials, dna, mediaById)
        } else {
            null
        }
        val noiseIds = clustering?.noiseOutlierTmdbIds?.toSet().orEmpty()
        val profileDna = dna.filter { it.tmdbId !in noiseIds }.ifEmpty { dna }
        val profile = synthesizeProfile(credentials, profileDna, clustering, mediaById, userNote)
        val anchorTitles = selectAnchorTitles(profile, mediaById, hydrated)
        return LatentProfileStageResult(profile = profile, anchorTitles = anchorTitles)
    }

    suspend fun planStrategy(
        credentials: ResolvedAiCredentials,
        profileJson: String
    ): StrategistOutput {
        val spec = StageSpec(
            name = "divergent_strategy",
            tier = AiModelTier.DEEP,
            thinkingLevel = AiThinkingLevel.HIGH,
            maxOutputTokens = AiPipelineConfig.STRATEGIST_MAX_TOKENS
        )
        val strategy = stageRunner.run(
            credentials,
            spec,
            StrategistOutput.serializer(),
            AiPromptLibrary.strategistSystem.value,
            profileJson
        )
        if (strategy.researchBriefs.isEmpty()) {
            throw AiPipelineException(AiRecommendationFailure.StageError.StrategyEmpty)
        }
        return strategy
    }

    private suspend fun cluster(
        credentials: ResolvedAiCredentials,
        dna: List<NarrativeDna>,
        mediaById: Map<Int, HydratedInputMedia>
    ): ClusteringOutput {
        val spec = StageSpec(
            name = "interest_clustering",
            tier = AiModelTier.BALANCED,
            thinkingLevel = AiThinkingLevel.MEDIUM,
            maxOutputTokens = AiPipelineConfig.CLUSTERING_MAX_TOKENS
        )
        val payload = JsonArray(dna.map { AiPromptInputs.compactDna(it, mediaById[it.tmdbId]) })
        return stageRunner.run(
            credentials,
            spec,
            ClusteringOutput.serializer(),
            AiPromptLibrary.clusteringSystem.value,
            payload.toString()
        )
    }

    private suspend fun synthesizeProfile(
        credentials: ResolvedAiCredentials,
        dna: List<NarrativeDna>,
        clustering: ClusteringOutput?,
        mediaById: Map<Int, HydratedInputMedia>,
        userNote: String?
    ): LatentProfileOutput {
        val spec = StageSpec(
            name = "latent_taste_profile",
            tier = AiModelTier.DEEP,
            thinkingLevel = AiThinkingLevel.HIGH,
            maxOutputTokens = AiPipelineConfig.PROFILE_MAX_TOKENS
        )
        val payload = buildJsonObject {
            userNote?.takeIf { it.isNotBlank() }?.let { put("explicitUserNote", it) }
            clustering?.let {
                val serialized = ContractJson.encodeToString(ClusteringOutput.serializer(), it)
                put("preClusteredVectors", ContractJson.parseToJsonElement(serialized))
            }
            put("films", JsonArray(dna.map { AiPromptInputs.compactDna(it, mediaById[it.tmdbId]) }))
        }
        val profile = stageRunner.run(
            credentials,
            spec,
            LatentProfileOutput.serializer(),
            AiPromptLibrary.profileSystem.value,
            payload.toString()
        )
        if (profile.vectors.isEmpty()) {
            throw AiPipelineException(AiRecommendationFailure.StageError.ProfileEmpty)
        }
        return profile
    }

    private fun selectAnchorTitles(
        profile: LatentProfileOutput,
        mediaById: Map<Int, HydratedInputMedia>,
        hydrated: List<HydratedInputMedia>
    ): List<String> {
        val primary = profile.vectors.maxByOrNull { it.weight }?.sourceTmdbIds
            ?.mapNotNull { mediaById[it]?.title?.value }
            .orEmpty()
        val titles = primary.ifEmpty { hydrated.map { it.title.value } }
        return titles.take(AiPipelineConfig.ANCHOR_TITLES_LIMIT)
    }
}
