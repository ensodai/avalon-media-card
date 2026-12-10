package org.ensodai.avalonmediacard.plugin.recommendation.interpreter

import org.ensodai.avalonmediacard.contract.model.SectionType

private const val DEFAULT_MAX_SHELVES = 15

class VectorInterpreterEngine(
    private val blueprints: List<InterpreterBlueprint>
) {
    /**
     * Принимает контекст юзера, прогоняет через все шаблоны, отбирает 1 лучший HERO-баннер
     * и Топ-N лучших уникальных каруселей.
     */
    fun generateDashboard(context: InterpreterContext, maxShelves: Int = DEFAULT_MAX_SHELVES): List<SemanticSegment> {
        val sortedSegments = blueprints
            .mapNotNull { it.evaluate(context) }
            .sortedByDescending { it.relevanceScore }

        val orchestratedSegments = mutableListOf<SemanticSegment>()
        sortedSegments.firstOrNull { it.visualLayout == SectionType.HERO }?.let { orchestratedSegments.add(it) }

        orchestrateNonHeroSegments(
            nonHeroSegments = sortedSegments.filter { it.visualLayout != SectionType.HERO },
            target = orchestratedSegments,
            maxShelves = maxShelves
        )
        return orchestratedSegments
    }
}

private fun orchestrateNonHeroSegments(
    nonHeroSegments: List<SemanticSegment>,
    target: MutableList<SemanticSegment>,
    maxShelves: Int
) {
    val usedGenres = mutableSetOf<String>()
    val usedCast = mutableSetOf<String>()
    val usedCrew = mutableSetOf<String>()

    for (segment in nonHeroSegments) {
        if (target.size >= maxShelves) break
        if (segment.relevanceScore >= 1.0 || !hasFocusConflict(segment, usedGenres, usedCast, usedCrew)) {
            target.add(segment)
            segment.queryParams["with_genres"]?.let(usedGenres::add)
            segment.queryParams["with_cast"]?.let(usedCast::add)
            segment.queryParams["with_crew"]?.let(usedCrew::add)
        }
    }
}

private fun hasFocusConflict(
    segment: SemanticSegment,
    usedGenres: Set<String>,
    usedCast: Set<String>,
    usedCrew: Set<String>
): Boolean {
    val genreParam = segment.queryParams["with_genres"]
    val castParam = segment.queryParams["with_cast"]
    val crewParam = segment.queryParams["with_crew"]
    return (genreParam != null && genreParam in usedGenres) ||
        (castParam != null && castParam in usedCast) ||
        (crewParam != null && crewParam in usedCrew)
}
