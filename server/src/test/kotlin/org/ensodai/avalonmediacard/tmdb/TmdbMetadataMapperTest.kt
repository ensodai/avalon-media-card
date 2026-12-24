package org.ensodai.avalonmediacard.tmdb

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.ensodai.avalonmediacard.contract.classification.AnimeSubType
import org.ensodai.avalonmediacard.feature.catalog.domain.TmdbDetails
import org.ensodai.avalonmediacard.feature.catalog.domain.OptionalLanguage
import org.ensodai.avalonmediacard.feature.catalog.domain.TmdbLanguageCode
import org.ensodai.avalonmediacard.feature.catalog.domain.TmdbMediaId
import org.ensodai.avalonmediacard.feature.catalog.domain.TmdbMetadataMapper
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbCompanyResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbGenreResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbMovieDetailResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbNetworkResponse
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.responses.TmdbShowDetailResponse


class TmdbMetadataMapperTest {

    private val mapper = TmdbMetadataMapper()

    @Test
    fun testMapAnimeTvShowResponse() {
        val showResponse = TmdbShowDetailResponse(
            id = 85937,
            name = "Клинок, рассекающий демонов",
            originalName = "Kimetsu no Yaiba",
            overview = "История Танджиро...",
            genres = listOf(
                TmdbGenreResponse(id = 16, name = "Animation"),
                TmdbGenreResponse(id = 10759, name = "Action & Adventure")
            ),
            productionCompanies = listOf(
                TmdbCompanyResponse(id = 1, name = "ufotable"),
                TmdbCompanyResponse(id = 2, name = "Aniplex")
            ),
            originalLanguage = "ja",
            originCountry = listOf("JP"),
            networks = listOf(TmdbNetworkResponse(id = 1, name = "Tokyo MX"))
        )

        val details = TmdbDetails.Show(showResponse)
        val metadata = mapper.mapMediaDetails(
            mediaId = TmdbMediaId("tv:85937"),
            movie = details,
            recs = emptyList(),
            similar = emptyList(),
            language = OptionalLanguage.Explicit(TmdbLanguageCode("ru"))
        )

        assertEquals("Клинок, рассекающий демонов", metadata.title)
        assertEquals("Kimetsu no Yaiba", metadata.originalTitle)
        assertEquals(AnimeSubType.JAPANESE_ANIME, metadata.animeSubType)
        assertTrue(metadata.isAnime)
    }

    @Test
    fun testMapLiveActionJapaneseMovieResponse() {
        val movieResponse = TmdbMovieDetailResponse(
            id = 346,
            title = "Семь самураев",
            originalTitle = "七人の侍",
            overview = "Шедевр Куросавы...",
            genres = listOf(TmdbGenreResponse(id = 28, name = "Action"), TmdbGenreResponse(id = 18, name = "Drama")),
            productionCompanies = listOf(TmdbCompanyResponse(id = 1, name = "Toho")),
            originalLanguage = "ja",
            originCountry = listOf("JP")
        )

        val details = TmdbDetails.Movie(movieResponse)
        val metadata = mapper.mapMediaDetails(
            mediaId = TmdbMediaId("movie:346"),
            movie = details,
            recs = emptyList(),
            similar = emptyList(),
            language = OptionalLanguage.Explicit(TmdbLanguageCode("ru"))
        )

        assertEquals("Семь самураев", metadata.title)
        assertEquals(AnimeSubType.NOT_ANIME, metadata.animeSubType)
        assertFalse(metadata.isAnime)
    }

    @Test
    fun testMapChineseDonghuaResponse() {
        val showResponse = TmdbShowDetailResponse(
            id = 7046092,
            name = "Агент времени",
            originalName = "时光代理人",
            overview = "Фотоателье Время...",
            genres = listOf(
                TmdbGenreResponse(id = 16, name = "Animation"),
                TmdbGenreResponse(id = 9648, name = "Mystery")
            ),
            productionCompanies = listOf(
                TmdbCompanyResponse(id = 1, name = "bilibili"),
                TmdbCompanyResponse(id = 2, name = "Haoliners Animation League")
            ),
            originalLanguage = "zh",
            originCountry = listOf("CN"),
            networks = listOf(TmdbNetworkResponse(id = 1, name = "bilibili"))
        )

        val details = TmdbDetails.Show(showResponse)
        val metadata = mapper.mapMediaDetails(
            mediaId = TmdbMediaId("tv:7046092"),
            movie = details,
            recs = emptyList(),
            similar = emptyList(),
            language = OptionalLanguage.Explicit(TmdbLanguageCode("ru"))
        )

        assertEquals("Агент времени", metadata.title)
        assertEquals("时光代理人", metadata.originalTitle)
        assertEquals(AnimeSubType.CHINESE_DONGHUA, metadata.animeSubType)
        assertTrue(metadata.isAnime)
    }

    @Test
    fun testMapWesternAnimeInspiredResponse() {
        val showResponse = TmdbShowDetailResponse(
            id = 94605,
            name = "Аркейн",
            originalName = "Arcane",
            overview = "История сестёр...",
            genres = listOf(
                TmdbGenreResponse(id = 16, name = "Animation"),
                TmdbGenreResponse(id = 10765, name = "Sci-Fi & Fantasy")
            ),
            productionCompanies = listOf(
                TmdbCompanyResponse(id = 1, name = "Fortiche Production"),
                TmdbCompanyResponse(id = 2, name = "Riot Games")
            ),
            originalLanguage = "en",
            originCountry = listOf("US"),
            networks = listOf(TmdbNetworkResponse(id = 1, name = "Netflix"))
        )

        val details = TmdbDetails.Show(showResponse)
        val metadata = mapper.mapMediaDetails(
            mediaId = TmdbMediaId("tv:94605"),
            movie = details,
            recs = emptyList(),
            similar = emptyList(),
            language = OptionalLanguage.Explicit(TmdbLanguageCode("ru"))
        )

        assertEquals("Аркейн", metadata.title)
        assertEquals(AnimeSubType.ANIME_INSPIRED, metadata.animeSubType)
        assertTrue(metadata.isAnime)
    }
}
