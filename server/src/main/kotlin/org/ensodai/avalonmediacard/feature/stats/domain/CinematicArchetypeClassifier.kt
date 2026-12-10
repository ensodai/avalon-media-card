package org.ensodai.avalonmediacard.feature.stats.domain

import org.ensodai.avalonmediacard.contract.model.ArchetypeDto
import org.ensodai.avalonmediacard.contract.model.ArchetypeType
import org.ensodai.avalonmediacard.contract.model.DecadeStatDto
import org.ensodai.avalonmediacard.contract.model.GenreStatDto
import org.koin.core.annotation.Single

private const val MAX_VINTAGE_DECADE_START = 1989
private const val PERCENT_SCALE = 100f
private const val VINTAGE_BONUS_WEIGHT = 0.5f

private val ARCHETYPE_GENRE_WEIGHTS: Map<ArchetypeType, Map<Int, Float>> = mapOf(
    ArchetypeType.SCIFI_VISIONARY to mapOf(878 to 1.3f, 14 to 0.9f),
    ArchetypeType.SUSPENSE_HUNTER to mapOf(53 to 1.1f, 27 to 1.2f, 9648 to 1.1f, 80 to 0.8f),
    ArchetypeType.DEEP_EMPATH to mapOf(18 to 1.0f, 10749 to 1.2f),
    ArchetypeType.DOPAMINE_SEEKER to mapOf(35 to 1.1f, 16 to 1.1f, 28 to 0.7f, 10751 to 0.9f),
    ArchetypeType.CURIOUS_VOYAGER to mapOf(99 to 1.5f, 36 to 1.2f, 10752 to 0.9f, 37 to 1.1f)
)

@Single
class CinematicArchetypeClassifier {

    /**
     * Вычисляет кинематографический архетип на основе распределения жанров и эпох.
     * Возвращает null при пустой библиотеке.
     */
    fun classify(
        genres: List<GenreStatDto>,
        decades: List<DecadeStatDto>
    ): ArchetypeDto? {
        if (genres.isEmpty()) return null

        val dominantGenreIds = genres.take(3).map { it.genreId.value }
        val genreScoreMap = genres.associate { it.genreId.value to it.percentage }
        val vintageBonus = calculateVintageBonus(decades)

        val scores = ArchetypeType.entries.map { type ->
            val genreScore = scoreGenres(genreScoreMap, ARCHETYPE_GENRE_WEIGHTS[type].orEmpty())
            val bonus = if (type == ArchetypeType.CURIOUS_VOYAGER) vintageBonus else 0f
            type to (genreScore + bonus)
        }

        val bestArchetype = scores.maxByOrNull { it.second }?.takeIf { it.second > 0f }?.first
            ?: ArchetypeType.CURIOUS_VOYAGER

        return ArchetypeDto(type = bestArchetype, dominantGenreIds = dominantGenreIds)
    }

    private fun scoreGenres(
        genreScoreMap: Map<Int, Float>,
        weights: Map<Int, Float>
    ): Float = weights.entries.sumOf { (genreId, weight) ->
        ((genreScoreMap[genreId] ?: 0f) * weight).toDouble()
    }.toFloat()

    private fun calculateVintageBonus(decades: List<DecadeStatDto>): Float {
        val totalWatchedInDecades = decades.sumOf { it.watchedCount }.coerceAtLeast(1)
        val vintageCount = decades.filter { it.startYear in 0..MAX_VINTAGE_DECADE_START }.sumOf { it.watchedCount }
        val vintagePercentage = (vintageCount.toFloat() / totalWatchedInDecades) * PERCENT_SCALE
        return vintagePercentage * VINTAGE_BONUS_WEIGHT
    }
}
