package org.ensodai.avalonmediacard.plugins.rutube.domain.usecase

import org.ensodai.avalonmediacard.contract.parsers.EpisodeMatcher
import org.ensodai.avalonmediacard.contract.parsers.MappingResult
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeVideoItem

internal const val MIN_EPISODE_DURATION_SECONDS = 300.0
private const val MIN_MOVIE_DURATION_RATIO = 0.75
private const val MAX_MOVIE_DURATION_RATIO = 1.30
private const val DEFAULT_MIN_MOVIE_SECONDS = 3600.0
private const val DEFAULT_MAX_MOVIE_SECONDS = 18000.0
private const val SECONDS_PER_MINUTE = 60
private const val MIN_KEYWORD_LENGTH = 3
private const val MIN_MATCHED_KEYWORDS = 1
private const val DEFAULT_SEASON_NUMBER = 1

private val STOP_WORDS = listOf(
    "трейлер", "trailer", "тизер", "teaser", "премьера",
    "нарезка", "отрывок", "клип", "саундтрек", "реакция", "разбор",
    "shorts", "tiktok", "тикток", "факты", "смешные моменты",
    "аудиокнига", "audiobook", "прохождение", "gameplay", "геймплей", "кампания", "collecta"
)

private val NOISE_TITLE_WORDS = setOf(
    "сезон", "серия", "сериал", "season", "series", "episode", "фильм", "мир", "the", "world"
)

private val OST_REVIEW_REGEX = Regex("""\b(?:ost|обзор)\b""")
private val LATIN_CYRILLIC_PREFIX_REGEX = Regex("""\b[a-z](?=[а-яё])""")
private val NON_WORD_REGEX = Regex("""[^\p{L}\p{Nd}\s]""")
private val WHITESPACE_REGEX = Regex("""\s+""")
private val FALLBACK_SEASON_REGEX = Regex("""(?<!\d)(\d{1,2})\s*(?:сезон|season|s)""", RegexOption.IGNORE_CASE)
private val FALLBACK_EPISODE_REGEX = Regex("""(?<!\d)(\d{1,3})\s*(?:серия|сер|эпизод|ep|e)""", RegexOption.IGNORE_CASE)

internal data class ParsedRutubeEpisode(
    val video: RutubeVideoItem,
    val season: Int,
    val episode: Int
)

internal fun isStopWordTitle(titleLower: String): Boolean =
    STOP_WORDS.any { titleLower.contains(it) } || OST_REVIEW_REGEX.containsMatchIn(titleLower)

internal fun isValidSeriesCandidate(item: RutubeVideoItem): Boolean =
    !isStopWordTitle(item.title.lowercase()) && item.durationSeconds >= MIN_EPISODE_DURATION_SECONDS

internal fun normalizeTitleForSearch(text: String): String =
    text.lowercase()
        .replace('ё', 'е')
        .replace(LATIN_CYRILLIC_PREFIX_REGEX) { match ->
            when (match.value) {
                "v", "w" -> "в"
                "z" -> "з"
                "x" -> "х"
                "s", "c" -> "с"
                "k" -> "к"
                else -> match.value
            }
        }
        .replace(NON_WORD_REGEX, " ")
        .replace(WHITESPACE_REGEX, " ")
        .trim()

internal fun extractSearchTitleKeywords(mainNormalizedTitle: String): List<String> =
    mainNormalizedTitle.split(" ")
        .map { it.trim() }
        .filter { it.length >= MIN_KEYWORD_LENGTH && it !in NOISE_TITLE_WORDS }

internal fun matchesSeriesTitleKeywords(
    video: RutubeVideoItem,
    mainNorm: String,
    origNorm: String,
    mainWords: List<String>
): Boolean {
    val titleNorm = normalizeTitleForSearch(video.title)
    val authorNorm = normalizeTitleForSearch(video.authorName ?: "")

    val directMainMatch = mainNorm.isNotBlank() && (titleNorm.contains(mainNorm) || authorNorm.contains(mainNorm))
    val directOrigMatch = origNorm.length >= MIN_KEYWORD_LENGTH &&
        (titleNorm.contains(origNorm) || authorNorm.contains(origNorm))
    val wordMatch = mainWords.count { titleNorm.contains(it) || authorNorm.contains(it) } >= MIN_MATCHED_KEYWORDS

    return directMainMatch || directOrigMatch || wordMatch
}

internal fun parseSeasonEpisodeCandidate(
    item: RutubeVideoItem,
    episodeMatcher: EpisodeMatcher,
    mainTitle: String,
    targetSeasonHint: Int?
): ParsedRutubeEpisode? {
    val fallbackSeason = targetSeasonHint ?: DEFAULT_SEASON_NUMBER
    return when (val match = episodeMatcher.parse(mainTitle, item.title)) {
        is MappingResult.Success -> match.episodes.firstOrNull()?.let { ep ->
            ParsedRutubeEpisode(item, match.seasons.firstOrNull() ?: fallbackSeason, ep)
        }
        is MappingResult.Partial -> match.episodes.firstOrNull()?.let { ep ->
            ParsedRutubeEpisode(item, fallbackSeason, ep)
        }
        is MappingResult.Failed -> parseFallbackEpisode(item, fallbackSeason)
    }
}

internal fun isMatchingMovieCandidate(item: RutubeVideoItem, expectedRuntimeMinutes: Int?): Boolean {
    if (isStopWordTitle(item.title.lowercase())) return false

    val hasRuntime = expectedRuntimeMinutes != null && expectedRuntimeMinutes > 0
    val minSeconds = if (hasRuntime) {
        expectedRuntimeMinutes * SECONDS_PER_MINUTE * MIN_MOVIE_DURATION_RATIO
    } else {
        DEFAULT_MIN_MOVIE_SECONDS
    }
    val maxSeconds = if (hasRuntime) {
        expectedRuntimeMinutes * SECONDS_PER_MINUTE * MAX_MOVIE_DURATION_RATIO
    } else {
        DEFAULT_MAX_MOVIE_SECONDS
    }
    return item.durationSeconds in minSeconds..maxSeconds
}

internal fun isMatchingEpisodeCandidate(
    item: RutubeVideoItem,
    episodeMatcher: EpisodeMatcher,
    rootTitle: String,
    targetSeason: Int,
    targetEpisode: Int
): Boolean {
    if (!isValidSeriesCandidate(item)) return false

    return when (val match = episodeMatcher.parse(rootTitle, item.title)) {
        is MappingResult.Success ->
            (targetSeason in match.seasons || match.seasons.isEmpty()) && targetEpisode in match.episodes
        is MappingResult.Partial -> targetEpisode in match.episodes
        is MappingResult.Failed -> {
            val epPattern = Regex("""(?<!\d)$targetEpisode\s*(?:серия|сер|эпизод|ep)""", RegexOption.IGNORE_CASE)
            epPattern.containsMatchIn(item.title)
        }
    }
}

private fun parseFallbackEpisode(item: RutubeVideoItem, fallbackSeason: Int): ParsedRutubeEpisode? {
    val seasonMatch = FALLBACK_SEASON_REGEX.find(item.title)
    val epMatch = FALLBACK_EPISODE_REGEX.find(item.title)
    val parsedSeason = seasonMatch?.groupValues?.get(1)?.toIntOrNull() ?: fallbackSeason
    val parsedEpisode = epMatch?.groupValues?.get(1)?.toIntOrNull()
    return parsedEpisode?.let { ep -> ParsedRutubeEpisode(item, parsedSeason, ep) }
}
