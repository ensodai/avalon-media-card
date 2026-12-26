package org.ensodai.avalonmediacard.feature.aiRecommendations.domain

import kotlinx.serialization.Serializable
import org.ensodai.avalonmediacard.contract.model.AiRecommendationFailure
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSlotCategory
import org.ensodai.avalonmediacard.contract.model.EntityType

/**
 * Structured outputs of every LLM stage. Field order matters: reasoning and evidence fields
 * always come BEFORE verdict/score fields, because providers emit keys in schema order.
 */

@Serializable
@JvmInline
value class NarrativeText(val value: String)

@Serializable
@JvmInline
value class VectorId(val value: String)

@Serializable
@JvmInline
value class VectorLabel(val value: String)

@Serializable
@JvmInline
value class ResearchText(val value: String)

@Serializable
@JvmInline
value class CriticReasoningText(val value: String)

@Serializable
@JvmInline
value class PitchText(val value: String)

@Serializable
@JvmInline
value class AuditText(val value: String)

@Serializable
@JvmInline
value class SessionTitleText(val value: String)

// ---------- Wave 1: Narrative DNA decomposer ----------

@Serializable
data class DnaMicroTrope(
    val tropeLabel: NarrativeText,
    val requiredConditionsMet: List<NarrativeText>
)

@Serializable
data class ActantialShift(
    val catalystRoleAct1: NarrativeText,
    val catalystRoleAct2: NarrativeText,
    val catalystRoleAct3: NarrativeText,
    val hostVulnerability: NarrativeText
)

@Serializable
data class NarrativeDna(
    val tmdbId: Int,
    val title: MediaTitleText,
    val settingStrippedCore: NarrativeText,
    val actantialShift: ActantialShift,
    val verifiedMicroTropes: List<DnaMicroTrope>,
    val characterArchetypes: List<NarrativeText>,
    val powerDynamic: NarrativeText,
    val engagementEngine: NarrativeText,
    val visualAndBehavioralCues: NarrativeText,
    val emotionalHook: NarrativeText,
    val endingAftertaste: NarrativeText,
    val surfaceDistractors: List<NarrativeText>
)

@Serializable
data class DecomposerOutput(
    val films: List<NarrativeDna>
)

// ---------- Wave 2a: interest clustering ----------

@Serializable
data class ClusteredInterestVector(
    val vectorId: VectorId,
    val label: VectorLabel,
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
    val xThesis: NarrativeText,
    val antiXAntithesis: NarrativeText,
    val nonAntiXMediator: NarrativeText,
    val nonXDegradation: NarrativeText
)

@Serializable
data class LatentVector(
    val vectorId: VectorId,
    val label: VectorLabel,
    val weight: Double,
    val sourceTmdbIds: List<Int>,
    val surfaceTrapsToAvoid: List<NarrativeText>,
    val structuralInvariants: List<NarrativeText>,
    val variableAxes: List<NarrativeText>,
    val semioticSquare: SemioticSquare,
    val desiredEmotionalPayoff: NarrativeText
)

@Serializable
data class LatentProfileOutput(
    val sessionTitle: SessionTitleText,
    val redThreadSummary: NarrativeText,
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
    val angle: ResearchText,
    val mandatoryShift: ResearchText,
    val targetMechanisms: List<ResearchText>,
    val quotaCandidates: Int
)

@Serializable
data class StrategistOutput(
    val banalityWarnings: List<ResearchText>,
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
    val originalTitle: MediaTitleText,
    val englishTitle: MediaTitleText,
    val releaseYear: Int,
    val director: PersonNameText,
    val leadActors: List<PersonNameText>,
    val originalLanguage: LanguageCode,
    val mediaType: LlmMediaType,
    val structuralMatchHypothesis: MatchReasoningText,
    val howItDivergesFromSurface: MatchReasoningText,
    val noveltyTierClaim: NoveltyTierClaim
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
    val factCheckAgainstTmdb: CriticReasoningText,
    val devilsAdvocateAttack: CriticReasoningText,
    val defenseRebuttal: CriticReasoningText,
    val formatNote: CriticReasoningText,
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
    val selectionReason: CriticReasoningText
)

@Serializable
data class RankerOutput(
    val portfolioDiversityCheck: CriticReasoningText,
    val picks: List<PortfolioPick>
)

// ---------- Wave 7: copywriter and spoiler auditor ----------

@Serializable
data class PitchItem(
    val tmdbId: Int,
    val hookBadge: PitchText,
    val whyItFits: PitchText,
    val freshTwist: PitchText,
    val anchorInputTitles: List<MediaTitleText>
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
    val auditNotes: AuditText,
    val finalHookBadge: AuditText,
    val finalWhyItFits: AuditText,
    val finalFreshTwist: AuditText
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

@JvmInline
value class AiDiagnosticMessage(val value: String)

fun AiRecommendationFailure.toDiagnosticMessage(): AiDiagnosticMessage = when (this) {
    is AiRecommendationFailure.RequestError -> toRequestDiagnosticMessage()
    is AiRecommendationFailure.StageError -> toStageDiagnosticMessage()
    is AiRecommendationFailure.RuntimeError -> toRuntimeDiagnosticMessage()
}

private fun AiRecommendationFailure.RequestError.toRequestDiagnosticMessage(): AiDiagnosticMessage =
    AiDiagnosticMessage(
        when (this) {
            AiRecommendationFailure.RequestError.Unauthorized -> "Unauthorized"
            AiRecommendationFailure.RequestError.KeyNotConfigured -> "AI provider API key is not configured"
            AiRecommendationFailure.RequestError.EmptyInput -> "No input media selected for analysis"
            AiRecommendationFailure.RequestError.TmdbHydrationFailed ->
                "Failed to load TMDB metadata for selected titles"
        }
    )

private fun AiRecommendationFailure.StageError.toStageDiagnosticMessage(): AiDiagnosticMessage =
    AiDiagnosticMessage(
        when (this) {
            AiRecommendationFailure.StageError.DecompositionEmpty -> "Model could not analyze selected titles"
            AiRecommendationFailure.StageError.ProfileEmpty -> "Failed to extract latent taste vectors"
            AiRecommendationFailure.StageError.StrategyEmpty -> "Strategist produced no research plan"
            AiRecommendationFailure.StageError.ResearchersFailed -> "Researchers failed to propose any candidates"
            AiRecommendationFailure.StageError.NoGroundedCandidates -> "No suitable new titles verified by TMDB"
            AiRecommendationFailure.StageError.CriticRejectedAll -> "Critic rejected all candidate titles"
            AiRecommendationFailure.StageError.CardGenerationEmpty -> "Failed to build recommendation cards"
        }
    )

private fun AiRecommendationFailure.RuntimeError.toRuntimeDiagnosticMessage(): AiDiagnosticMessage =
    AiDiagnosticMessage(
        when (this) {
            is AiRecommendationFailure.RuntimeError.InvalidModelJson -> "$stageName: model returned invalid JSON"
            is AiRecommendationFailure.RuntimeError.OutputTruncated -> "$stageName: truncated ($detail)"
            is AiRecommendationFailure.RuntimeError.ProviderError -> "[$errorCode] $stageName: $detail"
            is AiRecommendationFailure.RuntimeError.UnexpectedPipelineError -> detail
        }
    )

class AiPipelineException : Exception {
    val failure: AiRecommendationFailure

    constructor(failure: AiRecommendationFailure) : super(failure.toDiagnosticMessage().value) {
        this.failure = failure
    }

    constructor(failure: AiRecommendationFailure, message: String) : super(message) {
        this.failure = failure
    }

    constructor(failure: AiRecommendationFailure, message: String, cause: Throwable) : super(message, cause) {
        this.failure = failure
    }
}
