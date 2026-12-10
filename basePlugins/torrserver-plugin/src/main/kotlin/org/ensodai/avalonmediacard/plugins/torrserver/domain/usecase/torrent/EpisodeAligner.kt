package org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.torrent

import org.ensodai.avalonmediacard.contract.parsers.GarbageCollector
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem

private const val MIN_MATCH_TITLE_LENGTH = 3
private const val MIN_PREFIX_MATCH_LENGTH = 4
private const val MIN_CONTAINS_MATCH_LENGTH = 5

data class AlignedEpisodeResult(
    val episodeNumber: Int,
    val matchedEpisode: EpisodeItem?
)

object EpisodeAligner {

    data class FileInput(
        val filePath: String,
        val parsedSeason: Int,
        val parsedEpisodes: List<Int>,
        val isManual: Boolean = false
    )

    private val TECH_TAGS_REGEX = Regex(
        """\b(?:web-dl|webdl|bluray|bdrip|hevc|h264|x265|x264|dvdrip|rus|eng|subs?|dub|""" +
            """multi|casstudio|1080p|720p|2160p|4k|dd5\.1|ac3|aac|dts|remux|hdtv|hdtvrip)\b""",
        RegexOption.IGNORE_CASE
    )

    private val SEASON_EP_MARKER_REGEX = Regex(
        """(?i)(?:[Ss]\d{1,2}[._\-\s]*[Ee]\d{1,3}(?:[._\-\s]*[Ee]\d{1,3})?|""" +
            """\b\d{1,2}[xXхХ]\d{1,3}\b|(?:сезон\s*\d+\s*)?(?:серия|эпизод|выпуск)\s*\d+)"""
    )

    private val CLEAN_ALPHANUM_REGEX = Regex("""[^a-z0-9а-яё]""")

    fun extractTitleCandidate(filePath: String): String {
        val fileName = filePath.substringAfterLast('/').substringAfterLast('\\')
        var name = fileName.substringBeforeLast('.')
        name = TECH_TAGS_REGEX.replace(name, " ")
        name = GarbageCollector.cleanHeavy(name)
        val epMatch = SEASON_EP_MARKER_REGEX.find(name)
        if (epMatch != null) {
            name = name.substring(epMatch.range.last + 1)
        }
        return name.trim(' ', '-', '.', '_')
    }

    fun normalize(s: String): String = s.lowercase().replace(CLEAN_ALPHANUM_REGEX, "")

    private fun isTitleMatch(fileTitleNorm: String, tmdbTitleNorm: String): Boolean {
        val validLength = fileTitleNorm.length >= MIN_MATCH_TITLE_LENGTH &&
            tmdbTitleNorm.length >= MIN_MATCH_TITLE_LENGTH
        return validLength && (
            fileTitleNorm == tmdbTitleNorm ||
                matchesWithMinLength(fileTitleNorm, tmdbTitleNorm, MIN_PREFIX_MATCH_LENGTH) { x, y ->
                    x.startsWith(y)
                } ||
                matchesWithMinLength(fileTitleNorm, tmdbTitleNorm, MIN_CONTAINS_MATCH_LENGTH) { x, y ->
                    x.contains(y)
                }
            )
    }

    private inline fun matchesWithMinLength(
        a: String,
        b: String,
        minOtherLen: Int,
        predicate: (String, String) -> Boolean
    ): Boolean = (predicate(a, b) && b.length >= minOtherLen) || (predicate(b, a) && a.length >= minOtherLen)

    fun alignSeason(
        season: Int,
        files: List<FileInput>,
        tmdbEpisodesRu: List<EpisodeItem>,
        tmdbEpisodesEn: List<EpisodeItem> = emptyList()
    ): Map<String, AlignedEpisodeResult> {
        val seasonFiles = files.filter { it.parsedSeason == season }
        return when {
            seasonFiles.isEmpty() -> emptyMap()
            tmdbEpisodesRu.isEmpty() && tmdbEpisodesEn.isEmpty() -> seasonFiles.associate { file ->
                file.filePath to AlignedEpisodeResult(file.parsedEpisodes.firstOrNull() ?: 1, null)
            }
            else -> alignSeasonWithMetadata(seasonFiles, tmdbEpisodesRu, tmdbEpisodesEn)
        }
    }

    private fun alignSeasonWithMetadata(
        seasonFiles: List<FileInput>,
        tmdbEpisodesRu: List<EpisodeItem>,
        tmdbEpisodesEn: List<EpisodeItem>
    ): Map<String, AlignedEpisodeResult> {
        val allTmdb = (tmdbEpisodesRu + tmdbEpisodesEn).distinctBy { it.episodeNumber }.sortedBy { it.episodeNumber }
        val enByNum = tmdbEpisodesEn.associateBy { it.episodeNumber }
        val ruByNum = tmdbEpisodesRu.associateBy { it.episodeNumber }
        val sortedFiles = seasonFiles.sortedWith(compareBy({ it.parsedEpisodes.firstOrNull() ?: 0 }, { it.filePath }))
        val result = mutableMapOf<String, AlignedEpisodeResult>()
        val claimed = mutableSetOf<Int>()

        applyManualMappings(sortedFiles, ruByNum, enByNum, result, claimed)
        applyTitleMatching(sortedFiles, allTmdb, ruByNum, enByNum, result, claimed)
        applySequentialOrNumberFallback(sortedFiles, allTmdb, ruByNum, enByNum, result, claimed)
        return result
    }

    private fun applyManualMappings(
        sortedFiles: List<FileInput>,
        ruByNum: Map<Int, EpisodeItem>,
        enByNum: Map<Int, EpisodeItem>,
        result: MutableMap<String, AlignedEpisodeResult>,
        claimed: MutableSet<Int>
    ) {
        for (file in sortedFiles) {
            if (file.isManual && file.parsedEpisodes.isNotEmpty()) {
                val manualEpNum = file.parsedEpisodes.first()
                result[file.filePath] = AlignedEpisodeResult(manualEpNum, ruByNum[manualEpNum] ?: enByNum[manualEpNum])
                claimed.add(manualEpNum)
            }
        }
    }

    private fun applyTitleMatching(
        sortedFiles: List<FileInput>,
        allTmdb: List<EpisodeItem>,
        ruByNum: Map<Int, EpisodeItem>,
        enByNum: Map<Int, EpisodeItem>,
        result: MutableMap<String, AlignedEpisodeResult>,
        claimed: MutableSet<Int>
    ) {
        for (file in sortedFiles.filter { it.filePath !in result }) {
            val candidateNorm = normalize(extractTitleCandidate(file.filePath))
            if (candidateNorm.length >= MIN_MATCH_TITLE_LENGTH) {
                findMatchingEpisode(candidateNorm, allTmdb, claimed, enByNum, ruByNum)?.let { match ->
                    val primaryEp = ruByNum[match.episodeNumber] ?: match
                    result[file.filePath] = AlignedEpisodeResult(match.episodeNumber, primaryEp)
                    claimed.add(match.episodeNumber)
                }
            }
        }
    }

    private fun findMatchingEpisode(
        candidateNorm: String,
        allTmdb: List<EpisodeItem>,
        claimed: Set<Int>,
        enByNum: Map<Int, EpisodeItem>,
        ruByNum: Map<Int, EpisodeItem>
    ): EpisodeItem? = allTmdb.firstOrNull { ep ->
        ep.episodeNumber !in claimed && (
            isTitleMatch(candidateNorm, normalize(ep.name)) ||
                isTitleMatch(candidateNorm, normalize(enByNum[ep.episodeNumber]?.name.orEmpty())) ||
                isTitleMatch(candidateNorm, normalize(ruByNum[ep.episodeNumber]?.name.orEmpty()))
            )
    }

    private fun applySequentialOrNumberFallback(
        sortedFiles: List<FileInput>,
        allTmdb: List<EpisodeItem>,
        ruByNum: Map<Int, EpisodeItem>,
        enByNum: Map<Int, EpisodeItem>,
        result: MutableMap<String, AlignedEpisodeResult>,
        claimed: MutableSet<Int>
    ) {
        val remaining = sortedFiles.filter { it.filePath !in result }
        if (remaining.isEmpty()) return
        val availableTmdb = allTmdb.filter { it.episodeNumber !in claimed }
        if (remaining.size == availableTmdb.size) {
            for (i in remaining.indices) {
                val ep = availableTmdb[i]
                result[remaining[i].filePath] = AlignedEpisodeResult(ep.episodeNumber, ruByNum[ep.episodeNumber] ?: ep)
                claimed.add(ep.episodeNumber)
            }
        } else {
            for (file in remaining) {
                mapRemainingFileByNumber(file, availableTmdb, claimed, ruByNum, enByNum, result)
            }
        }
    }

    private fun mapRemainingFileByNumber(
        file: FileInput,
        availableTmdb: List<EpisodeItem>,
        claimed: MutableSet<Int>,
        ruByNum: Map<Int, EpisodeItem>,
        enByNum: Map<Int, EpisodeItem>,
        result: MutableMap<String, AlignedEpisodeResult>
    ) {
        val parsedNum = file.parsedEpisodes.firstOrNull() ?: 1
        val chosen = availableTmdb.firstOrNull { it.episodeNumber == parsedNum && it.episodeNumber !in claimed }
            ?: availableTmdb.firstOrNull { it.episodeNumber >= parsedNum && it.episodeNumber !in claimed }
            ?: availableTmdb.firstOrNull { it.episodeNumber !in claimed }
        if (chosen != null) {
            result[file.filePath] = AlignedEpisodeResult(chosen.episodeNumber, ruByNum[chosen.episodeNumber] ?: chosen)
            claimed.add(chosen.episodeNumber)
        } else {
            result[file.filePath] = AlignedEpisodeResult(parsedNum, ruByNum[parsedNum] ?: enByNum[parsedNum])
        }
    }
}
