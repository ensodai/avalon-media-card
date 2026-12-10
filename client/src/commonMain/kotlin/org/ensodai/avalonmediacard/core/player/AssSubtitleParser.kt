package org.ensodai.avalonmediacard.core.player

private const val DEFAULT_START_COLUMN = 1
private const val DEFAULT_END_COLUMN = 2
private const val DEFAULT_TEXT_COLUMN = 9
private const val ASS_TIMESTAMP_PARTS = 3
private const val CENTISECOND_DIGITS = 2
private const val MS_PER_HOUR = 3_600_000L
private const val MS_PER_MINUTE = 60_000L
private const val MS_PER_SECOND = 1_000L
private const val MS_PER_CENTISECOND = 10L

private data class AssColumns(
    val startIdx: Int = DEFAULT_START_COLUMN,
    val endIdx: Int = DEFAULT_END_COLUMN,
    val textIdx: Int = DEFAULT_TEXT_COLUMN
)

object AssSubtitleParser {

    fun parseAss(content: String): List<SubtitleCue> {
        val lines = content.replace("\r\n", "\n").replace("\r", "\n").lines()
        val cues = mutableListOf<SubtitleCue>()
        var inEventsSection = false
        var currentId = 0L
        var columns = AssColumns()

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val dialogue = processAssLine(
                trimmed = trimmed,
                inEventsSection = inEventsSection,
                columns = columns,
                currentId = currentId,
                onSectionChange = { inEventsSection = it },
                onColumnsChange = { columns = it }
            )
            if (dialogue != null) {
                cues.add(dialogue)
                currentId++
            }
        }
        return cues.sortedBy { it.startMs }
    }

    @Suppress("LongParameterList")
    private fun processAssLine(
        trimmed: String,
        inEventsSection: Boolean,
        columns: AssColumns,
        currentId: Long,
        onSectionChange: (Boolean) -> Unit,
        onColumnsChange: (AssColumns) -> Unit
    ): SubtitleCue? = when {
        trimmed.equals("[Events]", ignoreCase = true) -> null.also { onSectionChange(true) }
        isSectionHeader(trimmed) -> null.also { onSectionChange(false) }
        !inEventsSection -> null
        trimmed.startsWith("Format:", ignoreCase = true) ->
            null.also { onColumnsChange(parseFormatColumns(trimmed)) }
        trimmed.startsWith("Dialogue:", ignoreCase = true) ->
            parseDialogueLine(trimmed, columns, currentId)
        else -> null
    }

    private fun isSectionHeader(line: String): Boolean =
        line.startsWith("[") && line.endsWith("]")

    private fun parseFormatColumns(line: String): AssColumns {
        val formatParts = line.substringAfter("Format:").split(",").map { it.trim() }
        fun indexOfCol(name: String, fallback: Int): Int =
            formatParts.indexOfFirst { it.equals(name, ignoreCase = true) }.takeIf { it != -1 } ?: fallback
        return AssColumns(
            startIdx = indexOfCol("Start", DEFAULT_START_COLUMN),
            endIdx = indexOfCol("End", DEFAULT_END_COLUMN),
            textIdx = indexOfCol("Text", DEFAULT_TEXT_COLUMN)
        )
    }

    private fun parseDialogueLine(line: String, columns: AssColumns, cueId: Long): SubtitleCue? {
        val payload = line.substringAfter("Dialogue:").trim()
        val parts = payload.split(",", limit = columns.textIdx + 1)
        if (parts.size <= columns.textIdx) return null
        val startMs = parseAssTimestamp(parts[columns.startIdx].trim())
        val endMs = parseAssTimestamp(parts[columns.endIdx].trim())
        val rawText = parts[columns.textIdx]
        val cleanText = SubtitleSanitizer.sanitize(rawText)
        return if (cleanText.isNotEmpty() && endMs > startMs) {
            SubtitleCue(
                id = cueId,
                startMs = startMs,
                endMs = endMs,
                text = cleanText,
                rawStyle = rawText
            )
        } else {
            null
        }
    }

    private fun parseAssTimestamp(timestamp: String): Long {
        val parts = timestamp.split(":")
        if (parts.size != ASS_TIMESTAMP_PARTS) return 0L
        val hours = parts[0].toLongOrNull() ?: 0L
        val minutes = parts[1].toLongOrNull() ?: 0L
        val secondsParts = parts[2].split(".")
        val seconds = secondsParts[0].toLongOrNull() ?: 0L
        val cs = if (secondsParts.size > 1) {
            secondsParts[1].padEnd(CENTISECOND_DIGITS, '0').take(CENTISECOND_DIGITS).toLongOrNull() ?: 0L
        } else {
            0L
        }
        return (hours * MS_PER_HOUR) + (minutes * MS_PER_MINUTE) + (seconds * MS_PER_SECOND) + (cs * MS_PER_CENTISECOND)
    }
}
