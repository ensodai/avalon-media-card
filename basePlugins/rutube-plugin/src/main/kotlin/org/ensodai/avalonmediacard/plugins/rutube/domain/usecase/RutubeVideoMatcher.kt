package org.ensodai.avalonmediacard.plugins.rutube.domain.usecase

import org.ensodai.avalonmediacard.contract.parsers.EpisodeMatcher
import org.ensodai.avalonmediacard.contract.parsers.MappingResult
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeOptionalInt
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeOptionalText
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeTextValue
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

internal sealed interface RutubeParsedEpisodeLookup {
    data class Matched(val parsed: ParsedRutubeEpisode) : RutubeParsedEpisodeLookup
    data object Unmatched : RutubeParsedEpisodeLookup
}

internal fun isStopWordTitle(titleLower: RutubeTextValue): Boolean =
    STOP_WORDS.any { titleLower.value.contains(it) } || OST_REVIEW_REGEX.containsMatchIn(titleLower.value)

internal fun isValidSeriesCandidate(item: RutubeVideoItem): Boolean =
    !isStopWordTitle(RutubeTextValue(item.title.value.lowercase())) &&
        item.durationSeconds >= MIN_EPISODE_DURATION_SECONDS

internal fun normalizeTitleForSearch(text: RutubeTextValue): RutubeTextValue = RutubeTextValue(
    text.value.lowercase()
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
)

internal fun extractSearchTitleKeywords(mainNormalizedTitle: RutubeTextValue): List<RutubeTextValue> =
    mainNormalizedTitle.value.split(" ")
        .map { it.trim() }
        .filter { it.length >= MIN_KEYWORD_LENGTH && it !in NOISE_TITLE_WORDS }
        .map(::RutubeTextValue)

internal fun matchesSeriesTitleKeywords(
    video: RutubeVideoItem,
    mainNorm: RutubeTextValue,
    origNorm: RutubeTextValue,
    mainWords: List<RutubeTextValue>
): Boolean {
    val titleNorm = normalizeTitleForSearch(video.title).value
    val authorRaw = when (val author = video.authorName) {
        is RutubeOptionalText.Present -> author.text
        RutubeOptionalText.Absent -> RutubeTextValue("")
    }
    val authorNorm = normalizeTitleForSearch(authorRaw).value

    val directMainMatch = mainNorm.value.isNotBlank() &&
        (titleNorm.contains(mainNorm.value) || authorNorm.contains(mainNorm.value))
    val directOrigMatch = origNorm.value.length >= MIN_KEYWORD_LENGTH &&
        (titleNorm.contains(origNorm.value) || authorNorm.contains(origNorm.value))
    val wordMatch = mainWords.count {
        titleNorm.contains(it.value) || authorNorm.contains(it.value)
    } >= MIN_MATCHED_KEYWORDS

    return directMainMatch || directOrigMatch || wordMatch
}

internal fun parseSeasonEpisodeCandidate(
    item: RutubeVideoItem,
    episodeMatcher: EpisodeMatcher,
    mainTitle: RutubeTextValue,
    targetSeasonHint: RutubeOptionalInt
): RutubeParsedEpisodeLookup {
    val fallbackSeason = when (targetSeasonHint) {
        is RutubeOptionalInt.Present -> targetSeasonHint.value
        RutubeOptionalInt.Absent -> DEFAULT_SEASON_NUMBER
    }
    return when (val match = episodeMatcher.parse(mainTitle.value, item.title.value)) {
        is MappingResult.Success -> buildMatchedEpisode(
            item = item,
            season = match.seasons.firstOrNull() ?: fallbackSeason,
            episode = match.episodes.firstOrNull()?.let(RutubeOptionalInt::Present) ?: RutubeOptionalInt.Absent
        )
        is MappingResult.Partial -> buildMatchedEpisode(
            item = item,
            season = fallbackSeason,
            episode = match.episodes.firstOrNull()?.let(RutubeOptionalInt::Present) ?: RutubeOptionalInt.Absent
        )
        is MappingResult.Failed -> parseFallbackEpisode(item, fallbackSeason)
    }
}

private fun buildMatchedEpisode(
    item: RutubeVideoItem,
    season: Int,
    episode: RutubeOptionalInt
): RutubeParsedEpisodeLookup = when (episode) {
    is RutubeOptionalInt.Present -> RutubeParsedEpisodeLookup.Matched(
        ParsedRutubeEpisode(item, season, episode.value)
    )
    RutubeOptionalInt.Absent -> RutubeParsedEpisodeLookup.Unmatched
}

internal fun isMatchingMovieCandidate(
    item: RutubeVideoItem,
    expectedRuntimeMinutes: RutubeOptionalInt
): Boolean {
    if (isStopWordTitle(RutubeTextValue(item.title.value.lowercase()))) return false

    val hasRuntime = expectedRuntimeMinutes is RutubeOptionalInt.Present && expectedRuntimeMinutes.value > 0
    val minSeconds = if (hasRuntime) {
        expectedRuntimeMinutes.value * SECONDS_PER_MINUTE * MIN_MOVIE_DURATION_RATIO
    } else {
        DEFAULT_MIN_MOVIE_SECONDS
    }
    val maxSeconds = if (hasRuntime) {
        expectedRuntimeMinutes.value * SECONDS_PER_MINUTE * MAX_MOVIE_DURATION_RATIO
    } else {
        DEFAULT_MAX_MOVIE_SECONDS
    }
    return item.durationSeconds in minSeconds..maxSeconds
}

internal fun isMatchingEpisodeCandidate(
    item: RutubeVideoItem,
    episodeMatcher: EpisodeMatcher,
    rootTitle: RutubeTextValue,
    targetSeason: Int,
    targetEpisode: Int
): Boolean {
    if (!isValidSeriesCandidate(item)) return false

    return when (val match = episodeMatcher.parse(rootTitle.value, item.title.value)) {
        is MappingResult.Success ->
            (targetSeason in match.seasons || match.seasons.isEmpty()) && targetEpisode in match.episodes
        is MappingResult.Partial -> targetEpisode in match.episodes
        is MappingResult.Failed -> {
            val epPattern = Regex("""(?<!\d)$targetEpisode\s*(?:серия|сер|эпизод|ep)""", RegexOption.IGNORE_CASE)
            epPattern.containsMatchIn(item.title.value)
        }
    }
}

private fun parseFallbackEpisode(item: RutubeVideoItem, fallbackSeason: Int): RutubeParsedEpisodeLookup {
    val seasonMatch = FALLBACK_SEASON_REGEX.find(item.title.value)
    val epMatch = FALLBACK_EPISODE_REGEX.find(item.title.value)
    val parsedSeason = seasonMatch?.groupValues?.get(1)?.toIntOrNull() ?: fallbackSeason
    val parsedEpisode = epMatch?.groupValues?.get(1)?.toIntOrNull()
    return when (parsedEpisode) {
        null -> RutubeParsedEpisodeLookup.Unmatched
        else -> RutubeParsedEpisodeLookup.Matched(ParsedRutubeEpisode(item, parsedSeason, parsedEpisode))
    }
}
