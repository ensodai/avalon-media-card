package org.ensodai.avalonmediacard.plugin.recommendation.calculator

import org.ensodai.avalonmediacard.contract.model.ClickstreamContext
import org.ensodai.avalonmediacard.contract.model.ClickstreamEventType
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.pow

/**
 * Пространства метаданных TMDB, на которые проецируется интерес пользователя.
 */
enum class TargetSpace {
    GENRE,
    KEYWORD,
    DIRECTOR,
    ACTOR,
    COMPANY,
    PACING,
    ERA,
    MOOD
}

/**
 * Фундаментальные константы детерминированной математической модели.
 */
object RecSysConstants {
    val SIGMOID_PARAMS = mapOf(
        TargetSpace.GENRE to (15.0 to 0.12),
        TargetSpace.KEYWORD to (5.0 to 0.25),
        TargetSpace.DIRECTOR to (4.0 to 0.35),
        TargetSpace.ACTOR to (6.0 to 0.20),
        TargetSpace.COMPANY to (5.0 to 0.25),
        TargetSpace.PACING to (10.0 to 0.15),
        TargetSpace.ERA to (15.0 to 0.10),
        TargetSpace.MOOD to (4.0 to 0.30)
    )

    val HALF_LIVES_DAYS = mapOf(
        TargetSpace.GENRE to 180.0,
        TargetSpace.KEYWORD to 7.0,
        TargetSpace.DIRECTOR to 90.0,
        TargetSpace.ACTOR to 90.0,
        TargetSpace.COMPANY to 90.0,
        TargetSpace.PACING to 14.0,
        TargetSpace.ERA to 180.0,
        TargetSpace.MOOD to 3.0
    )

    val EVENT_WEIGHTS = mapOf(
        ClickstreamEventType.SEARCH to 3.0,
        ClickstreamEventType.CLICK to 1.0,
        ClickstreamEventType.PAGE_VIEW to 0.5,
        ClickstreamEventType.SCROLL to 0.5,
        ClickstreamEventType.IMPRESSION_BATCH to -0.1,
        ClickstreamEventType.PLAYBACK_STOP to 1.0
    )

    val CONTEXT_WEIGHTS = mapOf(
        ClickstreamContext.SEARCH_PAGE to 2.5,
        ClickstreamContext.CAROUSEL_DETAILS_SIMILAR to 2.0,
        ClickstreamContext.CAROUSEL_DETAILS_RECOMMENDATIONS to 1.8,
        ClickstreamContext.CAROUSEL_PERSON to 1.5,
        ClickstreamContext.CAROUSEL_DISCOVER to 1.2,
        ClickstreamContext.DETAILS_PAGE to 1.0,
        ClickstreamContext.CAROUSEL_CONTINUE to 0.8,
        ClickstreamContext.HERO_BANNER to 0.5,
        ClickstreamContext.HOME_PAGE to 0.5
    )

    const val POSITION_BETA = 0.5
    const val BOUNCE_THRESHOLD_SEC = 10.0
    const val MAX_DWELL_SEC = 120.0
    const val MAX_BOUNCE_PENALTY = 2.0
    const val CAST_DECAY_LAMBDA = 0.4
    const val DEFAULT_HALF_LIFE_DAYS = 30.0
    const val DWELL_BASE_WEIGHT = 0.1
    const val DWELL_SPAN_WEIGHT = 0.9
    const val MILLIS_PER_SECOND = 1000.0
    const val TRASH_TAG_DF_CUTOFF = 0.05
    const val IDF_SMOOTHING = 0.5
    const val NEGATIVE_IDF_POWER = 1.5
    const val MIN_SATURATION_MULTIPLIER = 0.4
    const val SATURATION_DECAY_STEP = 0.12
    const val SERENDIPITY_AGGRESSIVENESS = 4.0
    const val SERENDIPITY_GENRE_THRESHOLD = 0.5
}

/**
 * 1. Компенсация позиционного смещения (Position Bias Multiplier)
 */
fun calculatePositionMultiplier(positionIndex: Int?): Double =
    if (positionIndex == null || positionIndex < 0) {
        1.0
    } else {
        1.0 + RecSysConstants.POSITION_BETA * log2(positionIndex.toDouble() + 1.0)
    }

/**
 * 2. Функция Dwell Time и Bounce Penalty
 */
fun calculateDwellTimeMultiplier(dwellTimeMs: Long?): Double {
    if (dwellTimeMs == null || dwellTimeMs == 0L) return 1.0

    val t = dwellTimeMs.toDouble() / RecSysConstants.MILLIS_PER_SECOND
    val tBounce = RecSysConstants.BOUNCE_THRESHOLD_SEC
    val tMax = RecSysConstants.MAX_DWELL_SEC
    return if (t < tBounce) {
        0.0
    } else {
        val progress = log10(t - tBounce + 1.0) / log10(tMax - tBounce + 1.0)
        (RecSysConstants.DWELL_BASE_WEIGHT + RecSysConstants.DWELL_SPAN_WEIGHT * progress).coerceAtMost(1.0)
    }
}

/**
 * 3. Функция экспоненциального затухания (Time Decay)
 */
fun calculateTimeDecay(daysAgo: Double, space: TargetSpace): Double {
    val halfLife = RecSysConstants.HALF_LIVES_DAYS[space] ?: RecSysConstants.DEFAULT_HALF_LIFE_DAYS
    return 2.0.pow(-daysAgo / halfLife)
}

/**
 * 4. Смещенная Сигмоида (Shifted Sigmoid Normalization)
 */
fun normalizeScore(rawScore: Double, space: TargetSpace): Double {
    val params = RecSysConstants.SIGMOID_PARAMS[space]
    return if (rawScore <= 0.0 || params == null) {
        0.0
    } else {
        val (x0, k) = params
        val sigRaw = 1.0 / (1.0 + exp(-k * (rawScore - x0)))
        val sigZero = 1.0 / (1.0 + exp(-k * (0.0 - x0)))
        ((sigRaw - sigZero) / (1.0 - sigZero)).coerceIn(0.0, 1.0)
    }
}

/**
 * 5. Температурное масштабирование (Разрушение эхо-комнаты)
 */
fun applyTemperatureScaling(affinity: Double, temperature: Double): Double =
    if (affinity <= 0.0 || temperature <= 0.0) {
        0.0
    } else {
        affinity.pow(1.0 / temperature).coerceIn(0.0, 1.0)
    }

/**
 * Байесовская инвертированная частота (Bayesian BM25 IDF) с жестким отсечением (Trash Tag Cutoff).
 */
fun calculateBayesianIdf(documentFrequency: Int, totalDocuments: Int): Double {
    val df = documentFrequency.toDouble()
    val n = totalDocuments.toDouble()
    return if (df > RecSysConstants.TRASH_TAG_DF_CUTOFF * n) {
        0.0
    } else {
        max(0.0, log10((n - df + RecSysConstants.IDF_SMOOTHING) / (df + RecSysConstants.IDF_SMOOTHING)))
    }
}

/**
 * Асимметричная атрибуция негативного фидбека.
 */
fun projectScoreWithAsymmetricPenalty(score: Double, normalizedIdf: Double): Double =
    if (score >= 0.0) {
        score * normalizedIdf
    } else {
        score * normalizedIdf.pow(RecSysConstants.NEGATIVE_IDF_POWER)
    }

/**
 * Индекс пресыщения (Saturation Penalty).
 */
fun calculateSaturationMultiplier(recentOccurrences: Int): Double =
    max(
        RecSysConstants.MIN_SATURATION_MULTIPLIER,
        1.0 - (recentOccurrences * RecSysConstants.SATURATION_DECAY_STEP)
    )

/**
 * Множитель кросс-опыления (Serendipity Boost).
 */
fun calculateSerendipityMultiplier(maxGenreAffinity: Double, maxKeywordAffinity: Double): Double =
    1.0 + max(0.0, RecSysConstants.SERENDIPITY_GENRE_THRESHOLD - maxGenreAffinity) *
        maxKeywordAffinity * RecSysConstants.SERENDIPITY_AGGRESSIVENESS
