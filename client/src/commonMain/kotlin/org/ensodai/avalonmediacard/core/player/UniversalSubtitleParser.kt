package org.ensodai.avalonmediacard.core.player

private const val TIMESTAMP_HMS_PARTS = 3
private const val TIMESTAMP_MS_PARTS = 2
private const val MS_PER_HOUR = 3_600_000L
private const val MS_PER_MINUTE = 60_000L
private const val MS_PER_SECOND = 1_000L

data class SubtitleCue(
    val id: Long,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val rawStyle: String? = null
)

object UniversalSubtitleParser {

    fun parseSubtitle(content: String): List<SubtitleCue> {
        if (content.contains("[Script Info]", ignoreCase = true) || content.contains("[Events]", ignoreCase = true)) {
            return AssSubtitleParser.parseAss(content)
        }
        return parseSrtOrVtt(content)
    }

    fun parseSrtOrVtt(content: String): List<SubtitleCue> {
        val lines = content.replace("\r\n", "\n").replace("\r", "\n").lines()
        val cues = mutableListOf<SubtitleCue>()
        var index = 0
        var currentId = 0L

        while (index < lines.size) {
            val line = lines[index].trim()
            if (isSkippableHeaderOrBlank(line)) {
                index++
            } else {
                if (line.all { it.isDigit() }) {
                    currentId = line.toLongOrNull() ?: currentId
                    index++
                }
                if (index < lines.size) {
                    val parsed = parseCueAt(lines, index, currentId)
                    parsed.first?.let {
                        cues.add(it)
                        currentId++
                    }
                    index = parsed.second
                }
            }
        }
        return cues.sortedBy { it.startMs }
    }

    private fun isSkippableHeaderOrBlank(line: String): Boolean =
        line.isEmpty() || line.startsWith("WEBVTT") || line.startsWith("NOTE")

    private fun parseCueAt(lines: List<String>, startIndex: Int, cueId: Long): Pair<SubtitleCue?, Int> {
        var index = startIndex
        val timecodeLine = lines[index].trim()
        val times = if (timecodeLine.contains("-->")) timecodeLine.split("-->") else emptyList()
        if (times.size != TIMESTAMP_MS_PARTS) return null to (index + 1)

        val startMs = parseTimestamp(times[0].trim())
        val endMs = parseTimestamp(times[1].trim().split(" ")[0])
        index++
        val textBuilder = StringBuilder()
        while (index < lines.size && lines[index].trim().isNotEmpty()) {
            if (textBuilder.isNotEmpty()) textBuilder.append("\n")
            textBuilder.append(lines[index].trim())
            index++
        }
        val cue = SubtitleCue(
            id = cueId,
            startMs = startMs,
            endMs = endMs,
            text = SubtitleSanitizer.sanitize(textBuilder.toString())
        )
        return cue to (index + 1)
    }

    private fun parseTimestamp(timeStr: String): Long {
        val parts = timeStr.replace(',', '.').split(":")
        var hours = 0L
        var minutes = 0L
        var seconds = 0.0

        if (parts.size == TIMESTAMP_HMS_PARTS) {
            hours = parts[0].toLongOrNull() ?: 0L
            minutes = parts[1].toLongOrNull() ?: 0L
            seconds = parts[2].toDoubleOrNull() ?: 0.0
        } else if (parts.size == TIMESTAMP_MS_PARTS) {
            minutes = parts[0].toLongOrNull() ?: 0L
            seconds = parts[1].toDoubleOrNull() ?: 0.0
        }

        return (hours * MS_PER_HOUR) + (minutes * MS_PER_MINUTE) + (seconds * MS_PER_SECOND).toLong()
    }

    fun binarySearchActiveCues(cues: List<SubtitleCue>, currentTimeMs: Long): List<SubtitleCue> {
        val matchIndex = if (cues.isEmpty()) -1 else findContainingCueIndex(cues, currentTimeMs)
        if (matchIndex == -1) return emptyList()

        val result = mutableListOf<SubtitleCue>()
        var i = matchIndex
        while (i >= 0 && currentTimeMs <= cues[i].endMs) {
            if (currentTimeMs >= cues[i].startMs) result.add(cues[i])
            i--
        }
        i = matchIndex + 1
        while (i < cues.size && currentTimeMs >= cues[i].startMs) {
            if (currentTimeMs <= cues[i].endMs) result.add(cues[i])
            i++
        }
        return result
    }

    private fun findContainingCueIndex(cues: List<SubtitleCue>, currentTimeMs: Long): Int {
        var low = 0
        var high = cues.size - 1
        var matchIndex = -1
        while (low <= high && matchIndex == -1) {
            val mid = (low + high) ushr 1
            val cue = cues[mid]
            when {
                currentTimeMs in cue.startMs..cue.endMs -> matchIndex = mid
                cue.startMs > currentTimeMs -> high = mid - 1
                else -> low = mid + 1
            }
        }
        return matchIndex
    }
}
