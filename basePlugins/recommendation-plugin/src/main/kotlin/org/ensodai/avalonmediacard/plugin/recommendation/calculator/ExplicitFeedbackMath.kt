package org.ensodai.avalonmediacard.plugin.recommendation.calculator

import org.ensodai.avalonmediacard.contract.model.MediaStatus

private const val WEIGHT_COMPLETED = 10.0
private const val WEIGHT_WATCHING = 5.0
private const val WEIGHT_PLANNED = 3.0
private const val WEIGHT_DROPPED = -5.0
private const val WEIGHT_COLLECTION = 5.0

private const val RATING_MAX_WEIGHT = 15.0
private const val RATING_NEUTRAL_OFFSET = 5.5
private const val RATING_HALF_SPAN = 4.5
private const val RATING_MIN = 1
private const val RATING_MAX = 10

private const val PROGRESS_MAX_WEIGHT = 10.0
private const val PROGRESS_BOUNCE_PENALTY = 5.0
private const val PROGRESS_BOUNCE_THRESHOLD = 0.1
private const val PROGRESS_PLATEAU_THRESHOLD = 0.8

/**
 * 6. Оценка явного статуса (MediaStatus)
 */
fun getStatusWeight(status: MediaStatus?): Double = when (status) {
    MediaStatus.COMPLETED -> WEIGHT_COMPLETED
    MediaStatus.WATCHING -> WEIGHT_WATCHING
    MediaStatus.PLANNED -> WEIGHT_PLANNED
    MediaStatus.DROPPED -> WEIGHT_DROPPED
    MediaStatus.NONE, null -> 0.0
}

/**
 * 7. Преобразование оценки пользователя (1-10)
 */
fun calculateRatingWeight(userRating: Int?): Double {
    val valid = userRating != null && userRating in RATING_MIN..RATING_MAX
    return if (!valid) {
        0.0
    } else {
        ((userRating - RATING_NEUTRAL_OFFSET) / RATING_HALF_SPAN) * RATING_MAX_WEIGHT
    }
}

/**
 * 8. Расчет прогресса просмотра (Piecewise-функция)
 */
fun calculateWatchProgressWeightFromRatio(p: Double): Double {
    val clamped = p.coerceIn(0.0, 1.0)
    return when {
        clamped < PROGRESS_BOUNCE_THRESHOLD -> {
            -PROGRESS_BOUNCE_PENALTY * (1.0 - (clamped / PROGRESS_BOUNCE_THRESHOLD))
        }
        clamped < PROGRESS_PLATEAU_THRESHOLD -> {
            val range = PROGRESS_PLATEAU_THRESHOLD - PROGRESS_BOUNCE_THRESHOLD
            PROGRESS_MAX_WEIGHT * ((clamped - PROGRESS_BOUNCE_THRESHOLD) / range)
        }
        else -> PROGRESS_MAX_WEIGHT
    }
}

fun calculateWatchProgressWeight(progressSeconds: Long, durationSeconds: Long): Double =
    if (durationSeconds <= 0) {
        0.0
    } else {
        calculateWatchProgressWeightFromRatio(progressSeconds.toDouble() / durationSeconds)
    }

/**
 * 9. Оценка наличия в коллекции
 */
fun getCollectionWeight(inCollection: Boolean): Double =
    if (inCollection) WEIGHT_COLLECTION else 0.0
