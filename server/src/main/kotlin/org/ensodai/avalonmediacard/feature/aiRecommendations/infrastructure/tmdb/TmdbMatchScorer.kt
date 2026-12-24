package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure.tmdb

import java.util.Locale
import kotlin.math.abs
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.RawLlmCandidate
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.TmdbPopularityTier

private const val DEEP_CUT_MAX_VOTES = 1_500
private const val CULT_MAX_VOTES = 6_000
private const val MATCH_SCORE_THRESHOLD = 75
private const val MATCH_LEAD_MARGIN = 20
private const val EXACT_TITLE_SCORE = 35
private const val PARTIAL_TITLE_SCORE = 22
private const val EXACT_YEAR_SCORE = 20
private const val ONE_YEAR_DELTA = 1
private const val ONE_YEAR_DELTA_SCORE = 15
private const val TWO_YEAR_DELTA = 2
private const val TWO_YEAR_DELTA_SCORE = 8
private const val DIRECTOR_MATCH_SCORE = 35
private const val LEAD_ACTOR_MATCH_SCORE = 15
private const val ISO_YEAR_PREFIX_LENGTH = 4

private val NON_ALPHANUMERIC_REGEX = Regex("[^\\p{L}\\p{Nd}]")
private val WHITESPACE_REGEX = Regex("\\s+")

internal data class CandidateMatchProfile(
    val titles: List<String>,
    val releaseYear: Int?,
    val creators: List<String>,
    val cast: List<String>
)

internal data class ScoredCandidate<T>(
    val score: Int,
    val item: T
)

internal object TmdbMatchScorer {

    fun normalizeTitle(value: String): String =
        value.lowercase(Locale.ROOT)
            .replace(NON_ALPHANUMERIC_REGEX, "")

    fun parseYear(date: String?): Int? =
        date?.take(ISO_YEAR_PREFIX_LENGTH)?.toIntOrNull()

    fun classifyPopularity(voteCount: Int): TmdbPopularityTier = when {
        voteCount < DEEP_CUT_MAX_VOTES -> TmdbPopularityTier.DEEP_CUT
        voteCount <= CULT_MAX_VOTES -> TmdbPopularityTier.CULT_MID_TIER
        else -> TmdbPopularityTier.MAINSTREAM
    }

    fun computeMatchScore(profile: CandidateMatchProfile, raw: RawLlmCandidate): Int =
        titleScore(profile.titles, raw) +
            yearScore(profile.releaseYear, raw.releaseYear) +
            directorScore(profile.creators, raw.director.value) +
            castScore(profile.cast, raw.leadActors.map { it.value })

    fun <T> selectBestMatch(scored: List<ScoredCandidate<T>>): T? {
        val sorted = scored.sortedByDescending { it.score }
        val best = sorted.firstOrNull() ?: return null
        val secondScore = sorted.getOrNull(1)?.score ?: 0
        val hasLeadMargin = sorted.size == 1 || best.score - secondScore >= MATCH_LEAD_MARGIN
        val accepted = best.score >= MATCH_SCORE_THRESHOLD && hasLeadMargin
        return if (accepted) best.item else null
    }

    private fun titleScore(candidateTitles: List<String>, raw: RawLlmCandidate): Int {
        val targetOriginal = normalizeTitle(raw.originalTitle.value)
        val targetEnglish = normalizeTitle(raw.englishTitle.value)
        val normalized = candidateTitles.map(::normalizeTitle).filter { it.isNotEmpty() }
        return when {
            normalized.any { it == targetOriginal || it == targetEnglish } -> EXACT_TITLE_SCORE
            normalized.any {
                it.contains(targetOriginal) || targetOriginal.contains(it) ||
                    it.contains(targetEnglish) || targetEnglish.contains(it)
            } -> PARTIAL_TITLE_SCORE
            else -> 0
        }
    }

    private fun yearScore(candidateYear: Int?, targetYear: Int): Int {
        if (candidateYear == null) return 0
        return when (abs(candidateYear - targetYear)) {
            0 -> EXACT_YEAR_SCORE
            ONE_YEAR_DELTA -> ONE_YEAR_DELTA_SCORE
            TWO_YEAR_DELTA -> TWO_YEAR_DELTA_SCORE
            else -> 0
        }
    }

    private fun directorScore(candidateCreators: List<String>, rawDirector: String): Int {
        val directorLastName = extractLastName(rawDirector)
        val matched = directorLastName.isNotEmpty() && candidateCreators.any { creator ->
            extractLastName(creator) == directorLastName ||
                creator.contains(directorLastName, ignoreCase = true)
        }
        return if (matched) DIRECTOR_MATCH_SCORE else 0
    }

    private fun castScore(candidateCast: List<String>, rawLeadActors: List<String>): Int {
        val rawLastNames = rawLeadActors.map(::extractLastName).filter { it.isNotEmpty() }.toSet()
        val matched = rawLastNames.isNotEmpty() && candidateCast.any { extractLastName(it) in rawLastNames }
        return if (matched) LEAD_ACTOR_MATCH_SCORE else 0
    }

    private fun extractLastName(fullName: String): String =
        fullName.trim()
            .lowercase(Locale.ROOT)
            .split(WHITESPACE_REGEX)
            .lastOrNull()
            .orEmpty()
}
