package org.ensodai.avalonmediacard.feature.aiRecommendations.application

import org.ensodai.avalonmediacard.contract.model.AiRecommendationSlotCategory
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiPipelineConfig
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.OptionalInt
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.PortfolioPick
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.VerifiedTmdbCandidate

internal object AiPortfolioSelector {

    /** Hard portfolio rules are re-applied in code; the model's picks are only a ranked suggestion. */
    fun enforceRules(
        proposed: List<PortfolioPick>,
        survivors: List<AiPortfolioRules.ScoredCandidate>
    ): List<PortfolioPick> {
        val accumulator = PortfolioAccumulator(survivors.associate { it.candidate.tmdbId to it.candidate })
        for (pick in proposed) {
            if (accumulator.tryAdd(pick)) break
        }
        if (accumulator.needsBackfill) {
            for (scored in survivors) {
                val fill = PortfolioPick(
                    tmdbId = scored.candidate.tmdbId,
                    slotCategory = defaultSlotFor(scored.candidate),
                    selectionReason = scored.critic.defenseRebuttal
                )
                if (accumulator.tryAdd(fill)) break
            }
        }
        return accumulator.picks
    }

    private fun defaultSlotFor(candidate: VerifiedTmdbCandidate): AiRecommendationSlotCategory =
        if (AiPortfolioRules.isMainstream(candidate)) {
            AiRecommendationSlotCategory.EXACT_NERVE_HIT
        } else {
            AiRecommendationSlotCategory.HIDDEN_GEM_CLASSIC
        }
}

private class PortfolioAccumulator(
    private val candidatesById: Map<Int, VerifiedTmdbCandidate>
) {
    private val usedDirectors = mutableSetOf<String>()
    private val usedCollections = mutableSetOf<Int>()
    private val accepted = mutableListOf<PortfolioPick>()
    private var mainstreamCount = 0

    val picks: List<PortfolioPick> get() = accepted.toList()
    val needsBackfill: Boolean get() = accepted.size < AiPipelineConfig.PICKS_MIN

    fun tryAdd(pick: PortfolioPick): Boolean {
        val candidate = candidatesById[pick.tmdbId]
        if (candidate != null && accepted.none { it.tmdbId == pick.tmdbId } && hasCapacityFor(candidate)) {
            record(pick, candidate)
        }
        return accepted.size >= AiPipelineConfig.PICKS_TARGET
    }

    private fun hasCapacityFor(candidate: VerifiedTmdbCandidate): Boolean {
        val directors = candidate.directors.map { it.value.lowercase() }
        val directorLimitOk = directors.count { it in usedDirectors } < AiPipelineConfig.MAX_PER_DIRECTOR
        val collectionOk = when (val collection = candidate.collectionId) {
            OptionalInt.Absent -> true
            is OptionalInt.Present -> collection.value !in usedCollections
        }
        val mainstreamOk = !AiPortfolioRules.isMainstream(candidate) ||
            mainstreamCount < AiPipelineConfig.MAX_MAINSTREAM_PICKS
        return directorLimitOk && collectionOk && mainstreamOk
    }

    private fun record(pick: PortfolioPick, candidate: VerifiedTmdbCandidate) {
        usedDirectors.addAll(candidate.directors.map { it.value.lowercase() })
        if (candidate.collectionId is OptionalInt.Present) {
            usedCollections.add(candidate.collectionId.value)
        }
        if (AiPortfolioRules.isMainstream(candidate)) mainstreamCount++
        accepted.add(pick)
    }
}
