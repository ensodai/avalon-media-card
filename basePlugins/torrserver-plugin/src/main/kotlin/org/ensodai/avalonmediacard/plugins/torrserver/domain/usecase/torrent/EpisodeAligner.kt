package org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.torrent

import org.ensodai.avalonmediacard.contract.parsers.GarbageCollector
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrFilePath
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalEpisodeItem
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrText

private const val MIN_MATCH_TITLE_LENGTH = 3
private const val MIN_PREFIX_MATCH_LENGTH = 4
private const val MIN_CONTAINS_MATCH_LENGTH = 5

data class AlignedEpisodeResult(
    val episodeNumber: Int,
    val matchedEpisode: TorrOptionalEpisodeItem
)

object EpisodeAligner {

    data class FileInput(
        val filePath: TorrFilePath,
        val parsedSeason: Int,
        val parsedEpisodes: List<Int>,
        val isManual: Boolean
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

    fun extractTitleCandidate(filePath: TorrFilePath): TorrText {
        val fileName = filePath.value.substringAfterLast('/').substringAfterLast('\\')
        var name = fileName.substringBeforeLast('.')
        name = TECH_TAGS_REGEX.replace(name, " ")
        name = GarbageCollector.cleanHeavy(name)
        val epMatch = SEASON_EP_MARKER_REGEX.find(name)
        if (epMatch != null) {
            name = name.substring(epMatch.range.last + 1)
        }
        return TorrText(name.trim(' ', '-', '.', '_'))
    }

    fun normalize(text: TorrText): TorrText = TorrText(text.value.lowercase().replace(CLEAN_ALPHANUM_REGEX, ""))

    private fun isTitleMatch(fileTitleNorm: TorrText, tmdbTitleNorm: TorrText): Boolean {
        val validLength = fileTitleNorm.value.length >= MIN_MATCH_TITLE_LENGTH &&
            tmdbTitleNorm.value.length >= MIN_MATCH_TITLE_LENGTH
        return validLength && (
            fileTitleNorm.value == tmdbTitleNorm.value ||
                matchesWithMinLength(fileTitleNorm, tmdbTitleNorm, MIN_PREFIX_MATCH_LENGTH) { left, right ->
                    left.value.startsWith(right.value)
                } ||
                matchesWithMinLength(fileTitleNorm, tmdbTitleNorm, MIN_CONTAINS_MATCH_LENGTH) { left, right ->
                    left.value.contains(right.value)
                }
            )
    }

    private inline fun matchesWithMinLength(
        first: TorrText,
        second: TorrText,
        minOtherLen: Int,
        predicate: (TorrText, TorrText) -> Boolean
    ): Boolean = (predicate(first, second) && second.value.length >= minOtherLen) ||
        (predicate(second, first) && first.value.length >= minOtherLen)

    fun alignSeason(
        season: Int,
        files: List<FileInput>,
        tmdbEpisodesRu: List<EpisodeItem>,
        tmdbEpisodesEn: List<EpisodeItem>
    ): Map<TorrFilePath, AlignedEpisodeResult> {
        val seasonFiles = files.filter { it.parsedSeason == season }
        return when {
            seasonFiles.isEmpty() -> emptyMap()
            tmdbEpisodesRu.isEmpty() && tmdbEpisodesEn.isEmpty() -> seasonFiles.associate { file ->
                file.filePath to AlignedEpisodeResult(
                    episodeNumber = file.parsedEpisodes.firstOrNull() ?: 1,
                    matchedEpisode = TorrOptionalEpisodeItem.Missing
                )
            }
            else -> alignSeasonWithMetadata(seasonFiles, tmdbEpisodesRu, tmdbEpisodesEn)
        }
    }

    private fun alignSeasonWithMetadata(
        seasonFiles: List<FileInput>,
        tmdbEpisodesRu: List<EpisodeItem>,
        tmdbEpisodesEn: List<EpisodeItem>
    ): Map<TorrFilePath, AlignedEpisodeResult> {
        val allTmdb = (tmdbEpisodesRu + tmdbEpisodesEn).distinctBy { it.episodeNumber }.sortedBy { it.episodeNumber }
        val enByNum = tmdbEpisodesEn.associateBy { it.episodeNumber }
        val ruByNum = tmdbEpisodesRu.associateBy { it.episodeNumber }
        val sortedFiles = seasonFiles.sortedWith(
            compareBy({ it.parsedEpisodes.firstOrNull() ?: 0 }, { it.filePath.value })
        )
        val result = mutableMapOf<TorrFilePath, AlignedEpisodeResult>()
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
        result: MutableMap<TorrFilePath, AlignedEpisodeResult>,
        claimed: MutableSet<Int>
    ) {
        for (file in sortedFiles) {
            if (file.isManual && file.parsedEpisodes.isNotEmpty()) {
                val manualEpNum = file.parsedEpisodes.first()
                val episodeOpt = (ruByNum[manualEpNum] ?: enByNum[manualEpNum])
                    ?.let(TorrOptionalEpisodeItem::Found)
                    ?: TorrOptionalEpisodeItem.Missing
                result[file.filePath] = AlignedEpisodeResult(manualEpNum, episodeOpt)
                claimed.add(manualEpNum)
            }
        }
    }

    private fun applyTitleMatching(
        sortedFiles: List<FileInput>,
        allTmdb: List<EpisodeItem>,
        ruByNum: Map<Int, EpisodeItem>,
        enByNum: Map<Int, EpisodeItem>,
        result: MutableMap<TorrFilePath, AlignedEpisodeResult>,
        claimed: MutableSet<Int>
    ) {
        for (file in sortedFiles.filter { it.filePath !in result }) {
            val candidateNorm = normalize(extractTitleCandidate(file.filePath))
            if (candidateNorm.value.length >= MIN_MATCH_TITLE_LENGTH) {
                val found = findMatchingEpisode(candidateNorm, allTmdb, claimed, enByNum, ruByNum)
                if (found is TorrOptionalEpisodeItem.Found) {
                    val primaryEp = ruByNum[found.item.episodeNumber] ?: found.item
                    result[file.filePath] = AlignedEpisodeResult(
                        found.item.episodeNumber,
                        TorrOptionalEpisodeItem.Found(primaryEp)
                    )
                    claimed.add(found.item.episodeNumber)
                }
            }
        }
    }

    private fun findMatchingEpisode(
        candidateNorm: TorrText,
        allTmdb: List<EpisodeItem>,
        claimed: Set<Int>,
        enByNum: Map<Int, EpisodeItem>,
        ruByNum: Map<Int, EpisodeItem>
    ): TorrOptionalEpisodeItem {
        val match = allTmdb.firstOrNull { ep ->
            ep.episodeNumber !in claimed && (
                isTitleMatch(candidateNorm, normalize(TorrText(ep.name))) ||
                    isTitleMatch(candidateNorm, normalize(TorrText(enByNum[ep.episodeNumber]?.name.orEmpty()))) ||
                    isTitleMatch(candidateNorm, normalize(TorrText(ruByNum[ep.episodeNumber]?.name.orEmpty())))
                )
        }
        return match?.let(TorrOptionalEpisodeItem::Found) ?: TorrOptionalEpisodeItem.Missing
    }

    private fun applySequentialOrNumberFallback(
        sortedFiles: List<FileInput>,
        allTmdb: List<EpisodeItem>,
        ruByNum: Map<Int, EpisodeItem>,
        enByNum: Map<Int, EpisodeItem>,
        result: MutableMap<TorrFilePath, AlignedEpisodeResult>,
        claimed: MutableSet<Int>
    ) {
        val remaining = sortedFiles.filter { it.filePath !in result }
        if (remaining.isEmpty()) return
        val availableTmdb = allTmdb.filter { it.episodeNumber !in claimed }
        if (remaining.size == availableTmdb.size) {
            for (i in remaining.indices) {
                val ep = availableTmdb[i]
                result[remaining[i].filePath] = AlignedEpisodeResult(
                    ep.episodeNumber,
                    TorrOptionalEpisodeItem.Found(ruByNum[ep.episodeNumber] ?: ep)
                )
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
        result: MutableMap<TorrFilePath, AlignedEpisodeResult>
    ) {
        val parsedNum = file.parsedEpisodes.firstOrNull() ?: 1
        val chosen = availableTmdb.firstOrNull { it.episodeNumber == parsedNum && it.episodeNumber !in claimed }
            ?: availableTmdb.firstOrNull { it.episodeNumber >= parsedNum && it.episodeNumber !in claimed }
            ?: availableTmdb.firstOrNull { it.episodeNumber !in claimed }
        if (chosen != null) {
            result[file.filePath] = AlignedEpisodeResult(
                chosen.episodeNumber,
                TorrOptionalEpisodeItem.Found(ruByNum[chosen.episodeNumber] ?: chosen)
            )
            claimed.add(chosen.episodeNumber)
        } else {
            val fallbackOpt = (ruByNum[parsedNum] ?: enByNum[parsedNum])
                ?.let(TorrOptionalEpisodeItem::Found)
                ?: TorrOptionalEpisodeItem.Missing
            result[file.filePath] = AlignedEpisodeResult(parsedNum, fallbackOpt)
        }
    }
}
