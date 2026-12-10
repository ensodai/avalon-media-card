package org.ensodai.avalonmediacard.plugins.rutube.domain.usecase

private const val MIN_DIRECT_ORIGINAL_LENGTH = 3

private val PHONETIC_LATIN_TO_CYRILLIC = mapOf(
    'V' to 'В',
    'W' to 'В',
    'Z' to 'З',
    'X' to 'Х',
    'S' to 'С',
    'C' to 'С',
    'K' to 'К'
)

internal object RutubeQueryBuilder {
    fun buildMovieQueries(mainTitle: String, originalTitle: String?, year: Int?): List<String> = buildList {
        if (mainTitle.isNotBlank()) {
            if (year != null && year > 0) add("$mainTitle $year")
            add(mainTitle)
        }
        if (!originalTitle.isNullOrBlank() && originalTitle != mainTitle) {
            if (year != null && year > 0) add("$originalTitle $year")
            add(originalTitle)
        }
    }.distinct()

    fun buildSpecificEpisodeQueries(
        mainTitle: String,
        originalTitle: String?,
        season: Int,
        episode: Int
    ): List<String> = buildList {
        if (mainTitle.isNotBlank()) {
            add("$mainTitle $season сезон $episode серия")
            add("$mainTitle S${season}E$episode")
            add("$mainTitle $episode серия")
        }
        if (!originalTitle.isNullOrBlank() && originalTitle != mainTitle) {
            add("$originalTitle S${season}E$episode")
            add("$originalTitle Season $season Episode $episode")
        }
    }.distinct()

    fun buildBroadSeriesQueries(
        mainTitle: String,
        originalTitle: String?,
        targetSeasonHint: Int?
    ): List<String> = buildList {
        if (mainTitle.isNotBlank()) {
            if (targetSeasonHint != null && targetSeasonHint > 0) {
                add("$mainTitle $targetSeasonHint сезон")
            }
            add("$mainTitle сериал")
            addHybridLetterQueries(mainTitle, originalTitle, targetSeasonHint)
        }
        addOriginalTitleQueries(mainTitle, originalTitle, targetSeasonHint)
    }.distinct()

    private fun MutableList<String>.addHybridLetterQueries(
        mainTitle: String,
        originalTitle: String?,
        targetSeasonHint: Int?
    ) {
        if (originalTitle == null || originalTitle.length != 1 || !originalTitle.first().isLetter()) return
        val origLetter = originalTitle.first().uppercaseChar()
        val mainFirst = mainTitle.first().uppercaseChar()
        if (PHONETIC_LATIN_TO_CYRILLIC[origLetter] != mainFirst) return

        val hybridTitle = "$origLetter" + mainTitle.drop(1)
        if (targetSeasonHint != null && targetSeasonHint > 0) {
            add("$hybridTitle $targetSeasonHint сезон")
        }
        add("$hybridTitle сериал")
    }

    private fun MutableList<String>.addOriginalTitleQueries(
        mainTitle: String,
        originalTitle: String?,
        targetSeasonHint: Int?
    ) {
        if (originalTitle.isNullOrBlank() || originalTitle.equals(mainTitle, ignoreCase = true)) return
        if (originalTitle.length < MIN_DIRECT_ORIGINAL_LENGTH) {
            add("$originalTitle сериал")
            if (targetSeasonHint != null && targetSeasonHint > 0) {
                add("$originalTitle $targetSeasonHint season")
            }
        } else {
            if (targetSeasonHint != null && targetSeasonHint > 0) {
                add("$originalTitle Season $targetSeasonHint")
            }
            add(originalTitle)
        }
    }
}
