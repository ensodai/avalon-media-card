package org.ensodai.avalonmediacard.plugins.anilibria

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import kotlinx.coroutines.runBlocking
import org.ensodai.avalonmediacard.contract.plugins.DefaultPluginLogger
import org.ensodai.avalonmediacard.contract.plugins.PluginLogger
import org.ensodai.avalonmediacard.plugins.anilibria.data.network.AniLibriaApiClient
import org.ensodai.avalonmediacard.plugins.anilibria.data.repository.AniLibriaRepositoryImpl
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaDetailsLookup
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaOptionalInt
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaOptionalText
import org.ensodai.avalonmediacard.plugins.anilibria.domain.model.AniLibriaSearchQuery
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Ignore("Live network test against external AniLibria API")
class AniLibriaIntegrationTest {

    private val testLogger = DefaultPluginLogger("AniLibria Test")

    @Test
    fun testSearchAndGetReleaseDetails() = runBlocking {
        val client = HttpClient(CIO)
        val apiClient = AniLibriaApiClient(client, testLogger)
        val repository = AniLibriaRepositoryImpl(apiClient)

        // Поиск популярного релиза
        val releases = repository.searchReleases(AniLibriaSearchQuery("тиран"))
        println("Найдено релизов: ${releases.size}")
        assertTrue(releases.isNotEmpty(), "Поиск должен вернуть хотя бы 1 релиз")

        val first = releases.first()
        val firstEn = (first.names.titleEn as? AniLibriaOptionalText.Present)?.text?.value
        println("Первый релиз: id=${first.id}, titleRu=${first.names.titleRu.value}, titleEn=$firstEn")

        val details = (repository.getReleaseDetails(first.id) as? AniLibriaDetailsLookup.Found)?.details
        assertNotNull(details, "Детали релиза должны быть получены")
        assertTrue(details.episodes.isNotEmpty(), "У релиза должны быть эпизоды")

        val firstEp = details.episodes.first()
        val firstHls = (firstEp.bestHlsUrl as? AniLibriaOptionalText.Present)?.text?.value
        println("Первый эпизод: ordinal=${firstEp.ordinal}, hls=$firstHls, quality=${firstEp.bestQuality.value}")
        assertNotNull(firstHls, "У эпизода должен быть валидный HLS URL")
        assertTrue(firstHls.startsWith("http"), "HLS URL должен начинаться с http")

        client.close()
    }

    @Test
    fun testSearchNaruto() = runBlocking {
        val client = HttpClient(CIO)
        val apiClient = AniLibriaApiClient(client, testLogger)
        val repository = AniLibriaRepositoryImpl(apiClient)

        val queries = listOf("Наруто", "Naruto")
        for (q in queries) {
            println("\n=== ПОИСК АНИЛИБРИЯ: '$q' ===")
            val releases = repository.searchReleases(AniLibriaSearchQuery(q))
            println("Всего найдено релизов: ${releases.size}\n")

            for ((idx, release) in releases.withIndex()) {
                val enTitle = (release.names.titleEn as? AniLibriaOptionalText.Present)?.text?.value
                val year = (release.year as? AniLibriaOptionalInt.Present)?.value
                val total = (release.episodesTotal as? AniLibriaOptionalInt.Present)?.value
                println("--- Релиз #${idx + 1} ---")
                println("ID: ${release.id}")
                println("Название (RU): ${release.names.titleRu.value}")
                println("Название (EN): $enTitle")
                println("Год: $year")
                println("Заявлено серий (episodesTotal): $total")

                val details = (repository.getReleaseDetails(release.id) as? AniLibriaDetailsLookup.Found)?.details
                if (details != null) {
                    println("Доступно серий в базе (episodes.size): ${details.episodes.size}")
                    val first = details.episodes.firstOrNull()
                    val last = details.episodes.lastOrNull()
                    println("Диапазон серий: от ordinal=${first?.ordinal} до ordinal=${last?.ordinal}")
                }
                println()
            }
        }

        client.close()
    }
}
