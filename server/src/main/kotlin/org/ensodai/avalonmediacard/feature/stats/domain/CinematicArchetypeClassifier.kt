package org.ensodai.avalonmediacard.feature.stats.domain

import org.ensodai.avalonmediacard.contract.model.ArchetypeDto
import org.ensodai.avalonmediacard.contract.model.ArchetypeType
import org.ensodai.avalonmediacard.contract.model.DecadeStatDto
import org.ensodai.avalonmediacard.contract.model.GenreStatDto
import org.koin.core.annotation.Single

private const val MAX_VINTAGE_DECADE_START = 1989
private const val DOMINANT_GENRES_LIMIT = 3
private const val PERCENT_SCALE = 100f
private const val VINTAGE_BONUS_WEIGHT = 0.5f

private const val GENRE_SCIFI = 878
private const val GENRE_FANTASY = 14
private const val GENRE_THRILLER = 53
private const val GENRE_HORROR = 27
private const val GENRE_MYSTERY = 9648
private const val GENRE_CRIME = 80
private const val GENRE_DRAMA = 18
private const val GENRE_ROMANCE = 10749
private const val GENRE_COMEDY = 35
private const val GENRE_ANIMATION = 16
private const val GENRE_ACTION = 28
private const val GENRE_FAMILY = 10751
private const val GENRE_DOCUMENTARY = 99
private const val GENRE_HISTORY = 36
private const val GENRE_WAR = 10752
private const val GENRE_WESTERN = 37

private const val WEIGHT_0_7 = 0.7f
private const val WEIGHT_0_8 = 0.8f
private const val WEIGHT_0_9 = 0.9f
private const val WEIGHT_1_0 = 1.0f
private const val WEIGHT_1_1 = 1.1f
private const val WEIGHT_1_2 = 1.2f
private const val WEIGHT_1_3 = 1.3f
private const val WEIGHT_1_5 = 1.5f

private val ARCHETYPE_GENRE_WEIGHTS: Map<ArchetypeType, Map<Int, Float>> = mapOf(
    ArchetypeType.SCIFI_VISIONARY to mapOf(GENRE_SCIFI to WEIGHT_1_3, GENRE_FANTASY to WEIGHT_0_9),
    ArchetypeType.SUSPENSE_HUNTER to mapOf(
        GENRE_THRILLER to WEIGHT_1_1,
        GENRE_HORROR to WEIGHT_1_2,
        GENRE_MYSTERY to WEIGHT_1_1,
        GENRE_CRIME to WEIGHT_0_8
    ),
    ArchetypeType.DEEP_EMPATH to mapOf(GENRE_DRAMA to WEIGHT_1_0, GENRE_ROMANCE to WEIGHT_1_2),
    ArchetypeType.DOPAMINE_SEEKER to mapOf(
        GENRE_COMEDY to WEIGHT_1_1,
        GENRE_ANIMATION to WEIGHT_1_1,
        GENRE_ACTION to WEIGHT_0_7,
        GENRE_FAMILY to WEIGHT_0_9
    ),
    ArchetypeType.CURIOUS_VOYAGER to mapOf(
        GENRE_DOCUMENTARY to WEIGHT_1_5,
        GENRE_HISTORY to WEIGHT_1_2,
        GENRE_WAR to WEIGHT_0_9,
        GENRE_WESTERN to WEIGHT_1_1
    )
)

sealed interface ArchetypeClassification {
    data class Classified(val archetype: ArchetypeDto) : ArchetypeClassification
    data object EmptyLibrary : ArchetypeClassification
}

@Single
class CinematicArchetypeClassifier {

    /**
     * Вычисляет кинематографический архетип на основе распределения жанров и эпох.
     */
    fun classify(
        genres: List<GenreStatDto>,
        decades: List<DecadeStatDto>
    ): ArchetypeClassification {
        if (genres.isEmpty()) return ArchetypeClassification.EmptyLibrary

        val dominantGenreIds = genres.take(DOMINANT_GENRES_LIMIT).map { it.genreId.value }
        val genreScoreMap = genres.associate { it.genreId.value to it.percentage }
        val vintageBonus = calculateVintageBonus(decades)

        val scores = ArchetypeType.entries.map { type ->
            val genreScore = scoreGenres(genreScoreMap, ARCHETYPE_GENRE_WEIGHTS[type].orEmpty())
            val bonus = if (type == ArchetypeType.CURIOUS_VOYAGER) vintageBonus else 0f
            type to (genreScore + bonus)
        }

        val bestArchetype = scores.maxByOrNull { it.second }?.takeIf { it.second > 0f }?.first
            ?: ArchetypeType.CURIOUS_VOYAGER

        return ArchetypeClassification.Classified(
            ArchetypeDto(type = bestArchetype, dominantGenreIds = dominantGenreIds)
        )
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
