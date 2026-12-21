package org.ensodai.avalonmediacard.feature.aiRecommendations.domain

import kotlinx.serialization.Serializable
import org.ensodai.avalonmediacard.contract.model.AiRecommendationFailure
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSlotCategory
import org.ensodai.avalonmediacard.contract.model.EntityType

/**
 * Structured outputs of every LLM stage. Field order matters: reasoning and evidence fields
 * always come BEFORE verdict/score fields, because providers emit keys in schema order.
 */

// ---------- Wave 1: Narrative DNA decomposer ----------

@Serializable
data class DnaMicroTrope(
    val tropeLabel: String,
    val requiredConditionsMet: List<String>
)

@Serializable
data class ActantialShift(
    val catalystRoleAct1: String,
    val catalystRoleAct2: String,
    val catalystRoleAct3: String,
    val hostVulnerability: String
)

@Serializable
data class NarrativeDna(
    val tmdbId: Int,
    val title: String,
    val settingStrippedCore: String,
    val actantialShift: ActantialShift,
    val verifiedMicroTropes: List<DnaMicroTrope>,
    val characterArchetypes: List<String>,
    val powerDynamic: String,
    val engagementEngine: String,
    val visualAndBehavioralCues: String,
    val emotionalHook: String,
    val endingAftertaste: String,
    val surfaceDistractors: List<String>
)

@Serializable
data class DecomposerOutput(
    val films: List<NarrativeDna>
)

// ---------- Wave 2a: interest clustering ----------

@Serializable
data class ClusteredInterestVector(
    val vectorId: String,
    val label: String,
    val weight: Double,
    val sourceTmdbIds: List<Int>
)

@Serializable
data class ClusteringOutput(
    val noiseOutlierTmdbIds: List<Int>,
    val interestVectors: List<ClusteredInterestVector>
)

// ---------- Wave 2b: latent taste profile ----------

@Serializable
data class SemioticSquare(
    val xThesis: String,
    val antiXAntithesis: String,
    val nonAntiXMediator: String,
    val nonXDegradation: String
)

@Serializable
data class LatentVector(
    val vectorId: String,
    val label: String,
    val weight: Double,
    val sourceTmdbIds: List<Int>,
    val surfaceTrapsToAvoid: List<String>,
    val structuralInvariants: List<String>,
    val variableAxes: List<String>,
    val semioticSquare: SemioticSquare,
    val desiredEmotionalPayoff: String
)

@Serializable
data class LatentProfileOutput(
    val sessionTitle: String = "",
    val redThreadSummary: String,
    val vectors: List<LatentVector>
)

// ---------- Wave 3: divergent strategist ----------

@Serializable
enum class ResearcherId {
    A_PSYCHOLOGY,
    B_POWER_INVERSION,
    C_WORLD_ARTHOUSE,
    D_LATERAL_GENRE
}

@Serializable
data class ResearchBrief(
    val researcherId: ResearcherId,
    val angle: String,
    val mandatoryShift: String,
    val targetMechanisms: List<String>,
    val quotaCandidates: Int
)

@Serializable
data class StrategistOutput(
    val banalityWarnings: List<String>,
    val researchBriefs: List<ResearchBrief>
)

// ---------- Wave 4: researchers ----------

@Serializable
enum class LlmMediaType {
    MOVIE,
    TV
}

@Serializable
data class LlmCandidate(
    val originalTitle: String,
    val englishTitle: String,
    val releaseYear: Int,
    val director: String,
    val leadActors: List<String>,
    val originalLanguage: String,
    val mediaType: LlmMediaType,
    val structuralMatchHypothesis: String,
    val howItDivergesFromSurface: String,
    val noveltyTierClaim: String
)

@Serializable
data class ResearcherOutput(
    val candidates: List<LlmCandidate>
)

fun LlmCandidate.toRawCandidate(): RawLlmCandidate = RawLlmCandidate(
    originalTitle = originalTitle,
    englishTitle = englishTitle,
    releaseYear = releaseYear,
    director = director,
    leadActors = leadActors,
    originalLanguage = originalLanguage,
    mediaType = when (mediaType) {
        LlmMediaType.MOVIE -> EntityType.MOVIE
        LlmMediaType.TV -> EntityType.TV
    },
    structuralMatchHypothesis = structuralMatchHypothesis,
    howItDivergesFromSurface = howItDivergesFromSurface,
    noveltyTierClaim = noveltyTierClaim
)

// ---------- Wave 6a: devil's advocate critic ----------

@Serializable
enum class CriticVerdict {
    PASS,
    REJECT
}

@Serializable
data class CriticAtomicScores(
    val deepMechanismFit: Int,
    val nonObviousness: Int,
    val emotionalToneFit: Int,
    val factualGrounding: Int
) {
    val total: Int get() = deepMechanismFit + nonObviousness + emotionalToneFit + factualGrounding
}

@Serializable
data class CriticItem(
    val tmdbId: Int,
    val factCheckAgainstTmdb: String,
    val devilsAdvocateAttack: String,
    val defenseRebuttal: String,
    val formatNote: String,
    val sameFranchiseOrRemakeRisk: Boolean,
    val banalityFlag: Boolean,
    val atomicScores: CriticAtomicScores,
    val verdict: CriticVerdict
)

@Serializable
data class CriticOutput(
    val items: List<CriticItem>
)

// ---------- Wave 6b: portfolio ranker ----------

@Serializable
data class PortfolioPick(
    val tmdbId: Int,
    val slotCategory: AiRecommendationSlotCategory,
    val selectionReason: String
)

@Serializable
data class RankerOutput(
    val portfolioDiversityCheck: String,
    val picks: List<PortfolioPick>
)

// ---------- Wave 7: copywriter and spoiler auditor ----------

@Serializable
data class PitchItem(
    val tmdbId: Int,
    val hookBadge: String,
    val whyItFits: String,
    val freshTwist: String,
    val anchorInputTitles: List<String>
)

@Serializable
data class PitchOutput(
    val pitches: List<PitchItem>
)

@Serializable
data class AuditItem(
    val tmdbId: Int,
    val spoilerLeakFound: Boolean,
    val factualErrorFound: Boolean,
    val auditNotes: String,
    val finalHookBadge: String,
    val finalWhyItFits: String,
    val finalFreshTwist: String
)

@Serializable
data class AuditOutput(
    val items: List<AuditItem>
)

// ---------- Pipeline tuning ----------

object AiPipelineConfig {
    const val PER_FILM_DECOMPOSITION_MAX_INPUTS = 6
    const val SMALL_BATCH_SIZE = 5
    const val LARGE_BATCH_SIZE = 7
    const val LARGE_BATCH_THRESHOLD = 25
    const val CLUSTERING_MIN_INPUTS = 11
    const val MIN_VERIFIED_BEFORE_CRITIC = 18
    const val BACKFILL_QUOTA = 15
    const val CRITIC_BATCH_SIZE = 15
    const val MIN_SURVIVORS = 8
    const val PICKS_TARGET = 10
    const val PICKS_MIN = 8
    const val MAX_MAINSTREAM_PICKS = 2
    const val MAX_PER_DIRECTOR = 1
    const val MAX_PER_COLLECTION = 1
    const val COPYWRITER_BATCH_SIZE = 5
    const val ANCHOR_TITLES_LIMIT = 12
    const val MAINSTREAM_VOTE_THRESHOLD = 6_000

    const val DECOMPOSER_MAX_TOKENS = 16_384
    const val CLUSTERING_MAX_TOKENS = 8_192
    const val PROFILE_MAX_TOKENS = 16_384
    const val STRATEGIST_MAX_TOKENS = 16_384
    const val RESEARCHER_MAX_TOKENS = 16_384
    const val CRITIC_MAX_TOKENS = 16_384
    const val RANKER_MAX_TOKENS = 16_384
    const val COPYWRITER_MAX_TOKENS = 16_384
    const val AUDITOR_MAX_TOKENS = 16_384
}

fun AiRecommendationFailure.toDiagnosticMessage(): String = when (this) {
    is AiRecommendationFailure.RequestError -> toRequestDiagnosticMessage()
    is AiRecommendationFailure.StageError -> toStageDiagnosticMessage()
    is AiRecommendationFailure.RuntimeError -> toRuntimeDiagnosticMessage()
}

private fun AiRecommendationFailure.RequestError.toRequestDiagnosticMessage(): String = when (this) {
    AiRecommendationFailure.RequestError.Unauthorized -> "Unauthorized"
    AiRecommendationFailure.RequestError.KeyNotConfigured -> "AI provider API key is not configured"
    AiRecommendationFailure.RequestError.EmptyInput -> "No input media selected for analysis"
    AiRecommendationFailure.RequestError.TmdbHydrationFailed -> "Failed to load TMDB metadata for selected titles"
}

private fun AiRecommendationFailure.StageError.toStageDiagnosticMessage(): String = when (this) {
    AiRecommendationFailure.StageError.DecompositionEmpty -> "Model could not analyze selected titles"
    AiRecommendationFailure.StageError.ProfileEmpty -> "Failed to extract latent taste vectors"
    AiRecommendationFailure.StageError.StrategyEmpty -> "Strategist produced no research plan"
    AiRecommendationFailure.StageError.ResearchersFailed -> "Researchers failed to propose any candidates"
    AiRecommendationFailure.StageError.NoGroundedCandidates -> "No suitable new titles verified by TMDB"
    AiRecommendationFailure.StageError.CriticRejectedAll -> "Critic rejected all candidate titles"
    AiRecommendationFailure.StageError.CardGenerationEmpty -> "Failed to build recommendation cards"
}

private fun AiRecommendationFailure.RuntimeError.toRuntimeDiagnosticMessage(): String = when (this) {
    is AiRecommendationFailure.RuntimeError.InvalidModelJson -> "$stageName: model returned invalid JSON"
    is AiRecommendationFailure.RuntimeError.OutputTruncated -> "$stageName: truncated ($detail)"
    is AiRecommendationFailure.RuntimeError.ProviderError -> "[$errorCode] $stageName: $detail"
    is AiRecommendationFailure.RuntimeError.UnexpectedPipelineError -> detail
}

class AiPipelineException(
    val failure: AiRecommendationFailure,
    override val message: String = failure.toDiagnosticMessage(),
    cause: Throwable? = null
) : Exception(message, cause)
