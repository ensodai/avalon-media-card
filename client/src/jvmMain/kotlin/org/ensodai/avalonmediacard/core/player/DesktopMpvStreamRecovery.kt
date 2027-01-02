package org.ensodai.avalonmediacard.core.player

import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.logging.AppLogging

private val recoveryLogger = AppLogging.logger("DesktopMpvStreamRecovery")
private val HTTP_ERROR_CODE_REGEX = Regex("HTTP error (\\d{3})", RegexOption.IGNORE_CASE)

internal class DesktopMpvStreamRecovery(
    private val scope: CoroutineScope,
    private val retryDelayMs: Long,
    private val onReloadStream: (url: String, positionSec: Double) -> Unit
) {
    private var activeUrl: String = ""
    private var isRecoverableStream: Boolean = false
    private var retryCount: Int = 0
    private var lastRecoveryPosSec: Double? = null
    private var pendingJob: Job? = null

    fun onNewStream(url: String) {
        pendingJob?.cancel()
        pendingJob = null
        activeUrl = url
        isRecoverableStream = StreamUrlResolver.isGstStream(url) || url.contains(".m3u8", ignoreCase = true)
        retryCount = 0
        lastRecoveryPosSec = null
    }

    fun onPlaybackProgress(currentTimeSec: Double) {
        val lastPos = lastRecoveryPosSec ?: return
        if (retryCount > 0 && abs(currentTimeSec - lastPos) >= STABLE_PLAYBACK_RESET_SEC) {
            retryCount = 0
            lastRecoveryPosSec = null
        }
    }

    fun tryRecoverAfterError(currentTimeSec: Double, httpCode: Int? = null): Boolean {
        val url = activeUrl
        val resumePos = currentTimeSec.coerceAtLeast(0.0)
        val prevPos = lastRecoveryPosSec
        val isRepeatedAtSameSpot = prevPos != null && abs(resumePos - prevPos) < SAME_POS_EPSILON_SEC
        val canRetry = isRecoverableStream &&
            url.isNotBlank() &&
            isTransientHttpError(httpCode) &&
            !isRepeatedAtSameSpot &&
            retryCount < MAX_RECOVERY_RETRIES
        if (!canRetry) return false

        retryCount++
        lastRecoveryPosSec = resumePos
        recoveryLogger.w {
            "[MPV Recovery] Attempt $retryCount/$MAX_RECOVERY_RETRIES " +
                "at ${resumePos}s (http=${httpCode ?: 0}) for $url"
        }
        pendingJob?.cancel()
        pendingJob = scope.launch {
            delay(retryDelayMs.milliseconds)
            onReloadStream(url, resumePos)
        }
        return true
    }

    fun cancel() {
        pendingJob?.cancel()
        pendingJob = null
        retryCount = 0
        lastRecoveryPosSec = null
    }

    internal companion object {
        const val MAX_RECOVERY_RETRIES = 3
        const val DEFAULT_RECOVERY_RETRY_DELAY_MS = 1_500L
        const val SAME_POS_EPSILON_SEC = 10.0
        const val STABLE_PLAYBACK_RESET_SEC = 15.0
        private const val HTTP_ERROR_MIN = 400
        private const val HTTP_ERROR_MAX = 599
        private const val EOS_TAIL_WINDOW_SEC = 45.0
        private const val EOS_TAIL_MAX_RATIO = 0.25
        private val SESSION_RECOVERY_HTTP_CODES = setOf(404, 502, 503, 504)

        fun parseHttpErrorCode(logText: String): Int? =
            HTTP_ERROR_CODE_REGEX.find(logText)
                ?.groupValues
                ?.getOrNull(1)
                ?.toIntOrNull()
                ?.takeIf { it in HTTP_ERROR_MIN..HTTP_ERROR_MAX }

        fun isTransientHttpError(httpCode: Int?): Boolean =
            httpCode == null || httpCode in SESSION_RECOVERY_HTTP_CODES

        fun isNearVodEndOfStream(currentTimeSec: Double, durationSec: Double): Boolean {
            if (durationSec <= 0.0) return false
            val tailWindowSec = minOf(EOS_TAIL_WINDOW_SEC, durationSec * EOS_TAIL_MAX_RATIO)
            return (durationSec - currentTimeSec) <= tailWindowSec
        }

        fun formatPlaybackError(httpCode: Int?): String = if (httpCode != null) {
            "Источник недоступен (ошибка $httpCode). Пожалуйста, выберите другой источник."
        } else {
            "Источник недоступен (сбой загрузки потока). Пожалуйста, выберите другой источник."
        }
    }
}
