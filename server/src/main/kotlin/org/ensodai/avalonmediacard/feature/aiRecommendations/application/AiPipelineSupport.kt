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
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.OptionalInt
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.OptionalLong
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
        putOptionalInt("year", media.releaseYear)
        put("overview", media.overview.value)
        putOptionalOverview("tagline", media.tagline)
        putStrings("genres", media.genres.map { it.value })
        putStrings("keywords", media.keywords.map { it.value })
        putStrings("directorsOrCreators", media.directorOrCreators.map { it.value })
        putStrings("leadActors", media.leadActors.map { it.value })
        putOptionalStatus("status", media.status)
        putOptionalInt("seasons", media.numberOfSeasons)
        putOptionalInt("episodes", media.numberOfEpisodes)
        putOptionalInt("userRating", media.userRating)
        putOptionalInstant("watchedAt", media.watchedAtEpochMs)
    }

    fun compactDna(dna: NarrativeDna, media: HydratedInputMedia?): JsonObject = buildJsonObject {
        put("tmdbId", dna.tmdbId)
        put("title", dna.title.value)
        put("settingStrippedCore", dna.settingStrippedCore.value)
        putStrings("microTropes", dna.verifiedMicroTropes.map { it.tropeLabel.value })
        put("powerDynamic", dna.powerDynamic.value)
        put("engagementEngine", dna.engagementEngine.value)
        media?.let {
            putOptionalInt("userRating", it.userRating)
            putOptionalInstant("watchedAt", it.watchedAtEpochMs)
        }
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
        putOptionalStatus("status", candidate.status)
        putOptionalInt("seasons", candidate.numberOfSeasons)
        putOptionalInt("episodes", candidate.numberOfEpisodes)
        put("researcherHypothesis", candidate.structuralMatchHypothesis.value)
    }

    private fun JsonObjectBuilder.putOptionalInt(key: String, opt: OptionalInt) {
        if (opt is OptionalInt.Present) put(key, opt.value)
    }

    private fun JsonObjectBuilder.putOptionalInstant(key: String, opt: OptionalLong) {
        if (opt is OptionalLong.Present) put(key, Instant.fromEpochMilliseconds(opt.value).toString())
    }

    private fun JsonObjectBuilder.putOptionalOverview(key: String, opt: OptionalOverview) {
        if (opt is OptionalOverview.Present) put(key, opt.text.value)
    }

    private fun JsonObjectBuilder.putOptionalStatus(key: String, opt: OptionalStatus) {
        if (opt is OptionalStatus.Present) put(key, opt.status.value)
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
