package org.ensodai.avalonmediacard.mockgen

import io.ktor.server.testing.testApplication
import java.io.File
import kotlinx.serialization.json.Json
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaCatalog
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.module
import org.junit.Ignore
import org.junit.Test
import org.koin.ktor.ext.getKoin

/**
 * Утилита для выгрузки реальных метаданных из TMDB в JSON-моки для тестов рекомендаций.
 */
class MockDataGenerator {

    private suspend fun fetchAndSaveBatch(
        catalog: MediaCatalog,
        json: Json,
        outputDir: File,
        entityType: EntityType,
        filePrefix: String,
        ids: Set<String>
    ) {
        for (id in ids) {
            try {
                val key = MediaKey(MediaProvider.Tmdb, entityType, id)
                val metadata = catalog.getMediaDetails(key, requireSeasons = false, requireVideos = false)
                File(outputDir, "${filePrefix}_$id.json").writeText(json.encodeToString(metadata))
            } catch (e: Exception) {
                println("Failed to fetch $entityType $id: ${e.message}")
            }
        }
    }

    @Test
    @Ignore("Live network data generator")
    fun generateMocks() = testApplication {
        application {
            module()
            val catalog = getKoin().get<MediaCatalog>()
            val moviesToFetch = mutableSetOf<String>().apply {
                addAll(catalog.getTopRated(1).map { it.id.toString() })
                addAll(catalog.getTopRated(2).map { it.id.toString() })
                addAll(catalog.getTrending(1).map { it.id.toString() })
            }
            val showsToFetch = catalog.getPopularShows(1).map { it.id.toString() }.toSet()

            val json = Json { prettyPrint = true }
            val outputDir = File("движок рекомендаций мок данные/metadata").apply {
                if (!exists()) mkdirs()
            }
            fetchAndSaveBatch(catalog, json, outputDir, EntityType.MOVIE, "movie", moviesToFetch)
            fetchAndSaveBatch(catalog, json, outputDir, EntityType.TV, "tv", showsToFetch)
        }
    }
}
