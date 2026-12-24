package org.ensodai.avalonmediacard.feature.aiRecommendations.application

import kotlin.time.Instant
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.CriticItem
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.CriticVerdict
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.HydratedInputMedia
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.NarrativeDna
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.OptionalOverview
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.OptionalStatus
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.TmdbPopularityTier
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.VerifiedTmdbCandidate

/** Builds compact JSON payloads for prompts. Optional facts are simply omitted, never sent as nulls. */
object AiPromptInputs {

    fun filmFacts(media: HydratedInputMedia): JsonObject = buildJsonObject {
        put("tmdbId", media.tmdbId)
        put("mediaType", media.mediaType.name)
        put("title", media.title.value)
        put("originalTitle", media.originalTitle.value)
        media.releaseYear?.let { put("year", it) }
        put("overview", media.overview.value)
        if (media.tagline is OptionalOverview.Present) put("tagline", media.tagline.text.value)
        putStrings("genres", media.genres.map { it.value })
        putStrings("keywords", media.keywords.map { it.value })
        putStrings("directorsOrCreators", media.directorOrCreators.map { it.value })
        putStrings("leadActors", media.leadActors.map { it.value })
        if (media.status is OptionalStatus.Present) put("status", media.status.status.value)
        media.numberOfSeasons?.let { put("seasons", it) }
        media.numberOfEpisodes?.let { put("episodes", it) }
        media.userRating?.let { put("userRating", it) }
        media.watchedAtEpochMs?.let { put("watchedAt", Instant.fromEpochMilliseconds(it).toString()) }
    }

    fun compactDna(dna: NarrativeDna, media: HydratedInputMedia?): JsonObject = buildJsonObject {
        put("tmdbId", dna.tmdbId)
        put("title", dna.title.value)
        put("settingStrippedCore", dna.settingStrippedCore.value)
        putStrings("microTropes", dna.verifiedMicroTropes.map { it.tropeLabel.value })
        put("powerDynamic", dna.powerDynamic.value)
        put("engagementEngine", dna.engagementEngine.value)
        media?.userRating?.let { put("userRating", it) }
        media?.watchedAtEpochMs?.let { put("watchedAt", Instant.fromEpochMilliseconds(it).toString()) }
    }

    fun candidateFacts(candidate: VerifiedTmdbCandidate): JsonObject = buildJsonObject {
        put("tmdbId", candidate.tmdbId)
        put("mediaType", candidate.mediaType.name)
        put("title", candidate.title.value)
        put("originalTitle", candidate.originalTitle.value)
        put("year", candidate.releaseYear)
        put("tmdbOverview", candidate.overview.value)
        put("voteCount", candidate.voteCount)
        put("popularityTier", candidate.popularityTier.name)
        put("originalLanguage", candidate.originalLanguage.value)
        putStrings("originCountries", candidate.originCountries.map { it.value })
        putStrings("genres", candidate.genres.map { it.value })
        putStrings("directorsOrCreators", candidate.directors.map { it.value })
        if (candidate.status is OptionalStatus.Present) put("status", candidate.status.status.value)
        candidate.numberOfSeasons?.let { put("seasons", it) }
        candidate.numberOfEpisodes?.let { put("episodes", it) }
        put("researcherHypothesis", candidate.structuralMatchHypothesis.value)
    }

    private fun JsonObjectBuilder.putStrings(key: String, values: List<String>) {
        putJsonArray(key) { values.forEach { add(JsonPrimitive(it)) } }
    }
}

/** Deterministic post-processing that never trusts the model with hard rules. */
object AiPortfolioRules {

    data class ScoredCandidate(
        val candidate: VerifiedTmdbCandidate,
        val critic: CriticItem
    )

    fun selectSurvivors(
        candidates: List<VerifiedTmdbCandidate>,
        verdicts: List<CriticItem>,
        minSurvivors: Int
    ): List<ScoredCandidate> {
        val byId = candidates.associateBy { it.tmdbId }
        val scored = verdicts
            .distinctBy { it.tmdbId }
            .mapNotNull { item -> byId[item.tmdbId]?.let { ScoredCandidate(it, item) } }

        val passed = scored
            .filter { it.critic.verdict == CriticVerdict.PASS }
            .filterNot { it.critic.sameFranchiseOrRemakeRisk }
            .sortedByDescending { it.critic.atomicScores.total }

        if (passed.size >= minSurvivors) return passed

        val passedIds = passed.map { it.candidate.tmdbId }.toSet()
        val reserve = scored
            .filter { it.candidate.tmdbId !in passedIds }
            .filterNot { it.critic.sameFranchiseOrRemakeRisk || it.critic.banalityFlag }
            .filter { it.critic.atomicScores.factualGrounding >= 1 }
            .sortedByDescending { it.critic.atomicScores.total }
        return passed + reserve.take(minSurvivors - passed.size)
    }

    fun isMainstream(candidate: VerifiedTmdbCandidate): Boolean =
        candidate.popularityTier == TmdbPopularityTier.MAINSTREAM

    fun targetMatches(candidate: VerifiedTmdbCandidate, allowTv: Boolean, allowMovie: Boolean): Boolean =
        when (candidate.mediaType) {
            EntityType.TV -> allowTv
            EntityType.MOVIE -> allowMovie
            EntityType.PERSON,
            EntityType.CUSTOM -> false
        }
}
