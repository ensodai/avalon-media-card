package org.ensodai.avalonmediacard.plugins.torrserver.parsers

import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrFilePath
import org.ensodai.avalonmediacard.plugins.torrserver.domain.model.TorrOptionalEpisodeItem
import org.ensodai.avalonmediacard.plugins.torrserver.domain.usecase.torrent.EpisodeAligner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class EpisodeAlignerTest {

    private fun ep(num: Int, name: String, runtime: Int = 44): EpisodeItem = EpisodeItem(
        id = "ep_$num",
        episodeNumber = num,
        name = name,
        overview = null,
        stillUrl = "https://image.tmdb.org/t/p/w500/ep_$num.jpg",
        airDate = null,
        voteAverage = null,
        runtime = runtime
    )

    @Test
    fun `test star trek enterprise season 1 gap alignment`() {
        val files = buildEnterpriseSeason1Files()
        val aligned = EpisodeAligner.alignSeason(1, files, buildEnterpriseRu(), buildEnterpriseEn())
        assertEquals(25, aligned.size)

        val res1 = aligned[TorrFilePath(enterpriseFilename(1, "Broken.Bow.Part.1.2"))]
        assertNotNull(res1)
        assertEquals(1, res1.episodeNumber)
        assertEquals("Разорванный круг", (res1.matchedEpisode as? TorrOptionalEpisodeItem.Found)?.item?.name)

        val res2 = aligned[TorrFilePath(enterpriseFilename(2, "Fight.or.Flight"))]
        assertNotNull(res2)
        assertEquals(3, res2.episodeNumber)
        assertEquals("Бежать или сражаться", (res2.matchedEpisode as? TorrOptionalEpisodeItem.Found)?.item?.name)

        val res3 = aligned[TorrFilePath(enterpriseFilename(3, "Strange.New.World"))]
        assertNotNull(res3)
        assertEquals(4, res3.episodeNumber)
        assertEquals("Этот странный новый мир…", (res3.matchedEpisode as? TorrOptionalEpisodeItem.Found)?.item?.name)

        val res25 = aligned[TorrFilePath(enterpriseFilename(25, "Shockwave.Part.1"))]
        assertNotNull(res25)
        assertEquals(26, res25.episodeNumber)
        assertEquals("Ударная волна (часть 1)", (res25.matchedEpisode as? TorrOptionalEpisodeItem.Found)?.item?.name)
    }

    private fun enterpriseFilename(epNum: Int, slug: String): String =
        "Star.Trek.Enterprise.S01E%02d.$slug.WEB-DL.Rus.Eng.Subs.CasStudio.mkv".format(epNum)

    private fun buildEnterpriseSeason1Files(): List<EpisodeAligner.FileInput> = listOf(
        "Broken.Bow.Part.1.2", "Fight.or.Flight", "Strange.New.World", "Unexpected", "Terra.Nova",
        "The.Andorian.Incident", "Breaking.the.Ice", "Civilization", "Fortunate.Son", "Cold.Front",
        "Silent.Enemy", "Dear.Doctor", "Sleeping.Dogs", "Shadows.of.PJem", "Shuttlepod.One",
        "Fusion", "Rogue.Planet", "Acquisition", "Oasis", "Detained",
        "Vox.Sola", "Fallen.Hero", "Desert.Crossing", "Two.Days.and.Two.Nights", "Shockwave.Part.1"
    ).mapIndexed { idx, slug ->
        val num = idx + 1
        EpisodeAligner.FileInput(TorrFilePath(enterpriseFilename(num, slug)), 1, listOf(num), isManual = false)
    }

    private fun buildEnterpriseRu(): List<EpisodeItem> = listOf(
        ep(1, "Разорванный круг", 86), ep(3, "Бежать или сражаться"), ep(4, "Этот странный новый мир…"),
        ep(5, "Неожиданность"), ep(6, "Терра Нова"), ep(7, "Андорианский инцидент"),
        ep(8, "Взламывая льды"), ep(9, "Цивилизация"), ep(10, "Сын Фортуны"),
        ep(11, "Холодный фронт"), ep(12, "Молчаливый враг"), ep(13, "Дорогой доктор"),
        ep(14, "Спящие псы"), ep(15, "Тени Пи’Джем"), ep(16, "Шаттл один", 45),
        ep(17, "Слияние"), ep(18, "Блуждающая планета"), ep(19, "Приобретение"),
        ep(20, "Оазис"), ep(21, "Задержанные"), ep(22, "Vox Sola"),
        ep(23, "Падший герой"), ep(24, "Пересечение пустыни"), ep(25, "Два дня и две ночи"),
        ep(26, "Ударная волна (часть 1)")
    )

    private fun buildEnterpriseEn(): List<EpisodeItem> = listOf(
        ep(1, "Broken Bow", 86), ep(3, "Fight or Flight"), ep(4, "Strange New World"),
        ep(5, "Unexpected"), ep(6, "Terra Nova"), ep(7, "The Andorian Incident"),
        ep(8, "Breaking the Ice"), ep(9, "Civilization"), ep(10, "Fortunate Son"),
        ep(11, "Cold Front"), ep(12, "Silent Enemy"), ep(13, "Dear Doctor"),
        ep(14, "Sleeping Dogs"), ep(15, "Shadows of P'Jem"), ep(16, "Shuttlepod One", 45),
        ep(17, "Fusion"), ep(18, "Rogue Planet"), ep(19, "Acquisition"),
        ep(20, "Oasis"), ep(21, "Detained"), ep(22, "Vox Sola"),
        ep(23, "Fallen Hero"), ep(24, "Desert Crossing"), ep(25, "Two Days and Two Nights"),
        ep(26, "Shockwave (1)")
    )

    @Test
    fun `test anonymous filenames sequence gap alignment`() {
        val files = (1..25).map { epNum ->
            EpisodeAligner.FileInput(
                TorrFilePath("Show.S01E%02d.mkv".format(epNum)),
                1,
                listOf(epNum),
                isManual = false
            )
        }
        val tmdbEpisodes = (listOf(1) + (3..26).toList()).map { ep(it, "Episode $it") }
        val aligned = EpisodeAligner.alignSeason(1, files, tmdbEpisodes, emptyList())

        assertEquals(25, aligned.size)
        assertEquals(1, aligned[TorrFilePath("Show.S01E01.mkv")]?.episodeNumber)
        assertEquals(3, aligned[TorrFilePath("Show.S01E02.mkv")]?.episodeNumber)
        assertEquals(4, aligned[TorrFilePath("Show.S01E03.mkv")]?.episodeNumber)
        assertEquals(26, aligned[TorrFilePath("Show.S01E25.mkv")]?.episodeNumber)
    }

    @Test
    fun `test standard series 1-to-1 matching`() {
        val files = (1..5).map { epNum ->
            EpisodeAligner.FileInput(
                TorrFilePath("Breaking.Bad.S01E%02d.mkv".format(epNum)),
                1,
                listOf(epNum),
                isManual = false
            )
        }
        val aligned = EpisodeAligner.alignSeason(1, files, (1..5).map { ep(it, "BB Ep $it") }, emptyList())
        for (i in 1..5) {
            assertEquals(i, aligned[TorrFilePath("Breaking.Bad.S01E%02d.mkv".format(i))]?.episodeNumber)
        }
    }

    @Test
    fun `test manual mapping preservation`() {
        val files = listOf(
            EpisodeAligner.FileInput(TorrFilePath("FileA.mkv"), 1, listOf(5), isManual = true),
            EpisodeAligner.FileInput(TorrFilePath("FileB.mkv"), 1, listOf(2), isManual = false)
        )
        val tmdb = listOf(ep(1, "Ep 1"), ep(2, "Ep 2"), ep(5, "Ep 5"))
        val aligned = EpisodeAligner.alignSeason(1, files, tmdb, emptyList())

        assertEquals(5, aligned[TorrFilePath("FileA.mkv")]?.episodeNumber)
        assertEquals(true, files[0].isManual)
    }
}
