package org.ensodai.avalonmediacard.plugin.recommendation.calculator

import org.ensodai.avalonmediacard.contract.model.AffinityVector
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.SemanticMoodClassifier
import kotlin.math.exp

private const val RECENT_WINDOW_DAYS = 2.0
private const val DEFAULT_KEYWORD_DF = 10
private const val TOTAL_CORPUS_DOCS = 1_000_000
private const val MAX_IDF_SCALE = 6.0
private const val GOLDEN_AGE_CUTOFF_YEAR = 1970
private const val DECADE_YEARS = 10
private const val TV_FAST_MAX_MINUTES = 30
private const val TV_MEDIUM_MAX_MINUTES = 50
private const val MOVIE_FAST_MAX_MINUTES = 90
private const val MOVIE_MEDIUM_MAX_MINUTES = 120
private const val MIN_VECTOR_WEIGHT = 0.01

internal class AffinityScoreAccumulator {
    private val rawScores: Map<TargetSpace, MutableMap<String, Double>> =
        TargetSpace.entries.associateWith { mutableMapOf() }
    private val recentKeywordCounts = mutableMapOf<String, Int>()

    fun projectPersonSignal(targetId: String, score: Double, daysAgo: Double) {
        val actorDecay = calculateTimeDecay(daysAgo, TargetSpace.ACTOR)
        addScore(TargetSpace.ACTOR, targetId, score * actorDecay)

        val dirDecay = calculateTimeDecay(daysAgo, TargetSpace.DIRECTOR)
        addScore(TargetSpace.DIRECTOR, targetId, score * dirDecay)
    }

    fun projectMediaSignal(
        mediaKey: MediaKey,
        mediaInfo: MediaMetadata,
        score: Double,
        daysAgo: Double
    ) {
        projectGenresAndCompanies(mediaInfo, score, daysAgo)
        projectKeywords(mediaInfo, score, daysAgo)
        projectCrewAndCast(mediaInfo, score, daysAgo)
        projectEraAndPacing(mediaKey.type, mediaInfo, score, daysAgo)

        val moodDecay = calculateTimeDecay(daysAgo, TargetSpace.MOOD)
        SemanticMoodClassifier.processMoodScores(
            keywords = mediaInfo.keywords,
            eventScore = score,
            moodDecay = moodDecay,
            targetMap = rawScores.getValue(TargetSpace.MOOD)
        )
    }

    fun toAffinityVector(
        recentWatchedIds: List<String>,
        sessionBingeVector: Map<String, Double>
    ): AffinityVector {
        val keywordWeights = rawScores.getValue(TargetSpace.KEYWORD)
            .mapValues { (kw, raw) ->
                val baseNorm = normalizeScore(raw, TargetSpace.KEYWORD)
                baseNorm * calculateSaturationMultiplier(recentKeywordCounts[kw] ?: 0)
            }
            .filterValues { it > MIN_VECTOR_WEIGHT }

        return AffinityVector(
            genreWeights = normalizeSpace(TargetSpace.GENRE),
            keywordWeights = keywordWeights,
            directorWeights = normalizeSpace(TargetSpace.DIRECTOR),
            actorWeights = normalizeSpace(TargetSpace.ACTOR),
            companyWeights = normalizeSpace(TargetSpace.COMPANY),
            pacingWeights = normalizeSpace(TargetSpace.PACING),
            eraWeights = normalizeSpace(TargetSpace.ERA),
            moodWeights = normalizeSpace(TargetSpace.MOOD),
            recentWatchedIds = recentWatchedIds,
            sessionBingeVector = sessionBingeVector
        )
    }

    private fun projectGenresAndCompanies(
        mediaInfo: MediaMetadata,
        score: Double,
        daysAgo: Double
    ) {
        val genreDecay = calculateTimeDecay(daysAgo, TargetSpace.GENRE)
        mediaInfo.genres.forEach { genre ->
            addScore(TargetSpace.GENRE, genre.id.toString(), score * genreDecay)
        }

        val companyDecay = calculateTimeDecay(daysAgo, TargetSpace.COMPANY)
        mediaInfo.productionCompanies.forEach { company ->
            addScore(TargetSpace.COMPANY, company.id.toString(), score * companyDecay)
        }
    }

    private fun projectKeywords(
        mediaInfo: MediaMetadata,
        score: Double,
        daysAgo: Double
    ) {
        val isRecent = daysAgo <= RECENT_WINDOW_DAYS
        val keywordDecay = calculateTimeDecay(daysAgo, TargetSpace.KEYWORD)

        mediaInfo.keywords.forEach { kw ->
            val kwKey = kw.id.toString()
            if (isRecent) {
                recentKeywordCounts[kwKey] = (recentKeywordCounts[kwKey] ?: 0) + 1
            }

            val df = if (kw.documentFrequency > 0) kw.documentFrequency else DEFAULT_KEYWORD_DF
            val idf = calculateBayesianIdf(df, TOTAL_CORPUS_DOCS)
            if (idf > 0.0) {
                val projectedScore = projectScoreWithAsymmetricPenalty(score, idf / MAX_IDF_SCALE)
                addScore(TargetSpace.KEYWORD, kwKey, projectedScore * keywordDecay)
            }
        }
    }

    private fun projectCrewAndCast(
        mediaInfo: MediaMetadata,
        score: Double,
        daysAgo: Double
    ) {
        val director = mediaInfo.director
        if (director != null) {
            val dirDecay = calculateTimeDecay(daysAgo, TargetSpace.DIRECTOR)
            val directorKey = mediaInfo.directorId ?: director
            addScore(TargetSpace.DIRECTOR, directorKey, score * dirDecay)
        }

        val actorDecay = calculateTimeDecay(daysAgo, TargetSpace.ACTOR)
        mediaInfo.cast.forEachIndexed { index, actor ->
            val castWeight = exp(-RecSysConstants.CAST_DECAY_LAMBDA * index)
            val actorKey = actor.id ?: actor.name
            addScore(TargetSpace.ACTOR, actorKey, score * actorDecay * castWeight)
        }
    }

    private fun projectEraAndPacing(
        entityType: EntityType,
        mediaInfo: MediaMetadata,
        score: Double,
        daysAgo: Double
    ) {
        val releaseYear = mediaInfo.releaseDate?.substringBefore("-")?.toIntOrNull()
        if (releaseYear != null) {
            val eraKey = resolveEraKey(releaseYear)
            val eraDecay = calculateTimeDecay(daysAgo, TargetSpace.ERA)
            addScore(TargetSpace.ERA, eraKey, score * eraDecay)
        }

        val runtime = mediaInfo.runtime ?: 0
        if (runtime > 0) {
            val pacingKey = resolvePacingKey(entityType, runtime)
            val pacingDecay = calculateTimeDecay(daysAgo, TargetSpace.PACING)
            addScore(TargetSpace.PACING, pacingKey, score * pacingDecay)
        }
    }

    private fun normalizeSpace(space: TargetSpace): Map<String, Double> =
        rawScores.getValue(space)
            .mapValues { normalizeScore(it.value, space) }
            .filterValues { it > MIN_VECTOR_WEIGHT }

    private fun addScore(space: TargetSpace, key: String, delta: Double) {
        val spaceMap = rawScores.getValue(space)
        spaceMap[key] = (spaceMap[key] ?: 0.0) + delta
    }
}

private fun resolveEraKey(releaseYear: Int): String =
    if (releaseYear < GOLDEN_AGE_CUTOFF_YEAR) {
        "Golden Age (<$GOLDEN_AGE_CUTOFF_YEAR)"
    } else {
        "${(releaseYear / DECADE_YEARS) * DECADE_YEARS}s"
    }

private fun resolvePacingKey(entityType: EntityType, runtimeMinutes: Int): String {
    val (fastLimit, mediumLimit) = if (entityType == EntityType.TV) {
        TV_FAST_MAX_MINUTES to TV_MEDIUM_MAX_MINUTES
    } else {
        MOVIE_FAST_MAX_MINUTES to MOVIE_MEDIUM_MAX_MINUTES
    }
    return when {
        runtimeMinutes < fastLimit -> "fast"
        runtimeMinutes <= mediumLimit -> "medium"
        else -> "slow_epic"
    }
}
