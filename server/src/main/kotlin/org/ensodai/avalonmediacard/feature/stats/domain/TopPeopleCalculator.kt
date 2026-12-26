package org.ensodai.avalonmediacard.feature.stats.domain

import kotlin.math.roundToLong
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.common.PersonId
import org.ensodai.avalonmediacard.contract.model.PersonStatDto
import org.ensodai.avalonmediacard.contract.model.TopPeopleStatsDto


internal data class PersonCreditGroup(
    val personUuid: Uuid,
    val tmdbPersonId: TmdbPersonId,
    val credits: List<PersonMediaCredit>
)

internal sealed interface OptionalAverageRating {
    data object Absent : OptionalAverageRating
    data class Present(val value: Double) : OptionalAverageRating
}

internal data class RankedPersonCandidate(
    val personUuid: Uuid,
    val tmdbPersonId: TmdbPersonId,
    val watchedCount: Int,
    val averageRating: OptionalAverageRating
)

/**
 * Чистый расчётчик лидерборда режиссёров и актёров без обращений к БД.
 */
internal object TopPeopleCalculator {
    const val ROLE_DIRECTOR = "Director"
    const val ROLE_ACTOR = "Actor"

    private const val LARGE_LIBRARY_THRESHOLD = 10
    private const val MIN_COUNT_LARGE_LIBRARY = 2
    private const val MIN_COUNT_SMALL_LIBRARY = 1
    private const val TOP_DIRECTORS_LIMIT = 5
    private const val ACTOR_CANDIDATES_POOL_LIMIT = 25
    private const val TOP_ACTORS_LIMIT = 10
    private const val RATING_ROUND_FACTOR = 10.0

    fun minCountThreshold(totalWatchedCount: Int): Int =
        if (totalWatchedCount > LARGE_LIBRARY_THRESHOLD) MIN_COUNT_LARGE_LIBRARY else MIN_COUNT_SMALL_LIBRARY

    fun rankDirectors(
        directorCredits: List<PersonMediaCredit>,
        totalWatchedCount: Int,
        movieRatingMap: Map<Uuid, Int>
    ): List<RankedPersonCandidate> {
        val threshold = minCountThreshold(totalWatchedCount)
        val groups = groupByPerson(directorCredits)
        return rankGroups(groups, threshold, movieRatingMap, TOP_DIRECTORS_LIMIT)
    }

    fun selectActorPreCandidates(
        actorCredits: List<PersonMediaCredit>,
        totalWatchedCount: Int
    ): List<PersonCreditGroup> {
        val threshold = minCountThreshold(totalWatchedCount)
        return groupByPerson(actorCredits)
            .filter { group -> group.credits.distinctBy { it.mediaId }.size >= threshold }
            .sortedByDescending { group -> group.credits.distinctBy { it.mediaId }.size }
            .take(ACTOR_CANDIDATES_POOL_LIMIT)
    }

    fun rankActors(
        actorGroups: List<PersonCreditGroup>,
        selfCreditIds: Set<Uuid>,
        totalWatchedCount: Int,
        movieRatingMap: Map<Uuid, Int>
    ): List<RankedPersonCandidate> {
        val threshold = minCountThreshold(totalWatchedCount)
        val cleanedGroups = actorGroups.map { group ->
            group.copy(credits = group.credits.filterNot { it.creditId in selfCreditIds })
        }
        return rankGroups(cleanedGroups, threshold, movieRatingMap, TOP_ACTORS_LIMIT)
    }

    fun buildTopPeopleStats(
        directors: List<RankedPersonCandidate>,
        actors: List<RankedPersonCandidate>,
        namesMap: Map<Uuid, String>,
        photosMap: Map<Uuid, String>
    ): TopPeopleStatsDto = TopPeopleStatsDto(
        directors = directors.toStatDtos(namesMap, photosMap),
        actors = actors.toStatDtos(namesMap, photosMap)
    )

    private fun groupByPerson(credits: List<PersonMediaCredit>): List<PersonCreditGroup> =
        credits
            .groupBy { it.personUuid to it.tmdbPersonId }
            .map { (key, personCredits) ->
                PersonCreditGroup(
                    personUuid = key.first,
                    tmdbPersonId = key.second,
                    credits = personCredits
                )
            }

    private fun rankGroups(
        groups: List<PersonCreditGroup>,
        minCount: Int,
        movieRatingMap: Map<Uuid, Int>,
        limit: Int
    ): List<RankedPersonCandidate> = groups
        .mapNotNull { group ->
            val distinctMediaIds = group.credits.map { it.mediaId }.distinct()
            if (distinctMediaIds.size < minCount) {
                null
            } else {
                val ratings = distinctMediaIds.mapNotNull { movieRatingMap[it] }
                val avgRating = if (ratings.isNotEmpty()) {
                    OptionalAverageRating.Present(
                        (ratings.average() * RATING_ROUND_FACTOR).roundToLong() / RATING_ROUND_FACTOR
                    )
                } else {
                    OptionalAverageRating.Absent
                }
                RankedPersonCandidate(
                    personUuid = group.personUuid,
                    tmdbPersonId = group.tmdbPersonId,
                    watchedCount = distinctMediaIds.size,
                    averageRating = avgRating
                )
            }
        }
        .sortedWith(
            compareByDescending<RankedPersonCandidate> { it.watchedCount }
                .thenByDescending { (it.averageRating as? OptionalAverageRating.Present)?.value ?: 0.0 }
        )
        .take(limit)

    private fun List<RankedPersonCandidate>.toStatDtos(
        namesMap: Map<Uuid, String>,
        photosMap: Map<Uuid, String>
    ): List<PersonStatDto> = mapNotNull { candidate ->
        val name = namesMap[candidate.personUuid] ?: return@mapNotNull null
        PersonStatDto(
            personId = PersonId.of(candidate.tmdbPersonId.value),
            name = name,
            photoUrl = photosMap[candidate.personUuid],
            watchedCount = candidate.watchedCount,
            averageRating = (candidate.averageRating as? OptionalAverageRating.Present)?.value
        )
    }
}
