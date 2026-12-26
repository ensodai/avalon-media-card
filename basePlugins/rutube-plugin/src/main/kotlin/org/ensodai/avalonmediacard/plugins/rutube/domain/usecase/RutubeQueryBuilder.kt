package org.ensodai.avalonmediacard.plugins.rutube.domain.usecase

import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeOptionalInt
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeOptionalText
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeQuery
import org.ensodai.avalonmediacard.plugins.rutube.domain.model.RutubeTextValue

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
    fun buildMovieQueries(
        mainTitle: RutubeTextValue,
        originalTitle: RutubeOptionalText,
        year: RutubeOptionalInt
    ): List<RutubeQuery> = buildList {
        addTitleWithOptionalYear(mainTitle, year)
        if (originalTitle is RutubeOptionalText.Present && originalTitle.text.value != mainTitle.value) {
            addTitleWithOptionalYear(originalTitle.text, year)
        }
    }.distinct()

    fun buildSpecificEpisodeQueries(
        mainTitle: RutubeTextValue,
        originalTitle: RutubeOptionalText,
        season: Int,
        episode: Int
    ): List<RutubeQuery> = buildList {
        if (mainTitle.value.isNotBlank()) {
            add(RutubeQuery("${mainTitle.value} $season сезон $episode серия"))
            add(RutubeQuery("${mainTitle.value} S${season}E$episode"))
            add(RutubeQuery("${mainTitle.value} $episode серия"))
        }
        if (originalTitle is RutubeOptionalText.Present &&
            originalTitle.text.value.isNotBlank() &&
            originalTitle.text.value != mainTitle.value
        ) {
            add(RutubeQuery("${originalTitle.text.value} S${season}E$episode"))
            add(RutubeQuery("${originalTitle.text.value} Season $season Episode $episode"))
        }
    }.distinct()

    fun buildBroadSeriesQueries(
        mainTitle: RutubeTextValue,
        originalTitle: RutubeOptionalText,
        targetSeasonHint: RutubeOptionalInt
    ): List<RutubeQuery> = buildList {
        if (mainTitle.value.isNotBlank()) {
            if (targetSeasonHint is RutubeOptionalInt.Present && targetSeasonHint.value > 0) {
                add(RutubeQuery("${mainTitle.value} ${targetSeasonHint.value} сезон"))
            }
            add(RutubeQuery("${mainTitle.value} сериал"))
            addHybridLetterQueries(mainTitle, originalTitle, targetSeasonHint)
        }
        addOriginalTitleQueries(mainTitle, originalTitle, targetSeasonHint)
    }.distinct()

    private fun MutableList<RutubeQuery>.addTitleWithOptionalYear(
        title: RutubeTextValue,
        year: RutubeOptionalInt
    ) {
        if (title.value.isBlank()) return
        if (year is RutubeOptionalInt.Present && year.value > 0) {
            add(RutubeQuery("${title.value} ${year.value}"))
        }
        add(RutubeQuery(title.value))
    }

    private fun MutableList<RutubeQuery>.addHybridLetterQueries(
        mainTitle: RutubeTextValue,
        originalTitle: RutubeOptionalText,
        targetSeasonHint: RutubeOptionalInt
    ) {
        if (originalTitle !is RutubeOptionalText.Present) return
        val orig = originalTitle.text.value
        if (orig.length != 1 || !orig.first().isLetter()) return
        val origLetter = orig.first().uppercaseChar()
        val mainFirst = mainTitle.value.first().uppercaseChar()
        if (PHONETIC_LATIN_TO_CYRILLIC[origLetter] != mainFirst) return

        val hybridTitle = "$origLetter" + mainTitle.value.drop(1)
        if (targetSeasonHint is RutubeOptionalInt.Present && targetSeasonHint.value > 0) {
            add(RutubeQuery("$hybridTitle ${targetSeasonHint.value} сезон"))
        }
        add(RutubeQuery("$hybridTitle сериал"))
    }

    private fun MutableList<RutubeQuery>.addOriginalTitleQueries(
        mainTitle: RutubeTextValue,
        originalTitle: RutubeOptionalText,
        targetSeasonHint: RutubeOptionalInt
    ) {
        if (originalTitle !is RutubeOptionalText.Present) return
        val orig = originalTitle.text.value
        if (orig.isBlank() || orig.equals(mainTitle.value, ignoreCase = true)) return
        if (orig.length < MIN_DIRECT_ORIGINAL_LENGTH) {
            add(RutubeQuery("$orig сериал"))
            if (targetSeasonHint is RutubeOptionalInt.Present && targetSeasonHint.value > 0) {
                add(RutubeQuery("$orig ${targetSeasonHint.value} season"))
            }
        } else {
            if (targetSeasonHint is RutubeOptionalInt.Present && targetSeasonHint.value > 0) {
                add(RutubeQuery("$orig Season ${targetSeasonHint.value}"))
            }
            add(RutubeQuery(orig))
        }
    }
}
