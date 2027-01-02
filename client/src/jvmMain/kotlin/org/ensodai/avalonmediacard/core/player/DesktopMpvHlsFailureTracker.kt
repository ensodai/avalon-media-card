package org.ensodai.avalonmediacard.core.player

internal data class HlsSegmentAbortSignal(
    val httpCode: Int?,
    val consecutiveFailures: Int
)

internal class DesktopMpvHlsFailureTracker(
    private val failureThreshold: Int
) {
    private var lastHttpErrorCode: Int? = null
    private var pendingSegmentOpen: Boolean = false
    private var lastOpenFailed: Boolean = false
    private var consecutiveSegmentFailures: Int = 0

    fun currentHttpErrorCode(): Int? = lastHttpErrorCode

    fun reset() {
        lastHttpErrorCode = null
        pendingSegmentOpen = false
        lastOpenFailed = false
        consecutiveSegmentFailures = 0
    }

    fun onLogMessage(text: String): HlsSegmentAbortSignal? {
        DesktopMpvStreamRecovery.parseHttpErrorCode(text)?.let { code ->
            lastHttpErrorCode = code
        }
        val openedUrl = HLS_SEGMENT_OPENING_REGEX.find(text)?.groupValues?.getOrNull(1)
        return when {
            openedUrl != null -> {
                onSegmentOpening(openedUrl)
                null
            }

            HLS_SEGMENT_SKIPPED_REGEX.containsMatchIn(text) -> onSegmentSkipped()
            HLS_SEGMENT_FAILED_REGEX.containsMatchIn(text) -> onSegmentFailed()
            else -> null
        }
    }

    private fun onSegmentOpening(openedUrl: String) {
        if (!isMediaSegmentUrl(openedUrl)) return
        if (pendingSegmentOpen && !lastOpenFailed) {
            consecutiveSegmentFailures = 0
            lastHttpErrorCode = null
        }
        pendingSegmentOpen = true
        lastOpenFailed = false
    }

    private fun onSegmentSkipped(): HlsSegmentAbortSignal {
        lastOpenFailed = true
        val failures = maxOf(consecutiveSegmentFailures, failureThreshold)
        return HlsSegmentAbortSignal(httpCode = lastHttpErrorCode, consecutiveFailures = failures)
    }

    private fun onSegmentFailed(): HlsSegmentAbortSignal? {
        lastOpenFailed = true
        consecutiveSegmentFailures++
        val code = lastHttpErrorCode
        val isPermanentHttpError = code != null && !DesktopMpvStreamRecovery.isTransientHttpError(code)
        return if (isPermanentHttpError || consecutiveSegmentFailures >= failureThreshold) {
            HlsSegmentAbortSignal(httpCode = code, consecutiveFailures = consecutiveSegmentFailures)
        } else {
            null
        }
    }

    internal companion object {
        const val DEFAULT_SEGMENT_FAILURE_THRESHOLD = 4
        private val HLS_SEGMENT_OPENING_REGEX = Regex(
            """hls:\s*Opening\s+'([^']+)'\s+for\s+reading""",
            RegexOption.IGNORE_CASE
        )
        private val HLS_SEGMENT_FAILED_REGEX = Regex(
            """hls:\s*Failed\s+to\s+open\s+segment(?:\s+\d+)?\s+of\s+playlist\s+\d+""",
            RegexOption.IGNORE_CASE
        )
        private val HLS_SEGMENT_SKIPPED_REGEX = Regex(
            """hls:\s*Segment\s+\d+\s+of\s+playlist\s+\d+\s+failed\s+too\s+many\s+times,\s*skipping""",
            RegexOption.IGNORE_CASE
        )

        private fun isMediaSegmentUrl(url: String): Boolean =
            !url.contains(".m3u8", ignoreCase = true) &&
                    !url.contains("init.mp4", ignoreCase = true)
    }
}
