package org.ensodai.avalonmediacard.plugins.torrserver.parsers

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.ensodai.avalonmediacard.contract.parsers.EpisodeMatcher
import org.ensodai.avalonmediacard.contract.parsers.MappingResult
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import kotlin.test.Ignore
import kotlin.test.Test

private data class TmdbOffsetEpisode(val episodeNumber: Int, val name: String)
private val tmdbJsonParser = Json { ignoreUnknownKeys = true }

@Ignore
class MappingOffsetTest {

    @Test
    fun `test ds9 mapping and save to file`() = runBlocking {
        val m3uFile = File("basePlugins/torrserver-plugin/ds9.m3u")
        val token = System.getenv("TMDB_READ_TOKEN").orEmpty()
        if (!m3uFile.exists() || token.isBlank()) {
            println("Skipping manual test: missing ds9.m3u or TMDB_READ_TOKEN")
            return@runBlocking
        }

        val videoFiles = m3uFile.readLines()
            .filter { it.startsWith("#EXTINF") }
            .map { it.substringAfterLast(",").trim() }
        val parseResults = EpisodeMatcher().parseBatch("Deep Space Nine [960p]", videoFiles)
        val sortedMappings = videoFiles.mapNotNull { file ->
            (parseResults[file] as? MappingResult.Success)?.let { file to it }
        }

        writeOffsetMappingReport(sortedMappings, token)
    }
}

private fun fetchTmdbSeason(
    seasonCache: MutableMap<Int, List<TmdbOffsetEpisode>>,
    season: Int,
    token: String
): List<TmdbOffsetEpisode> = seasonCache.getOrPut(season) {
    val connection = URI("https://api.themoviedb.org/3/tv/580/season/$season?language=en-US").toURL().openConnection()
        as HttpURLConnection
    connection.requestMethod = "GET"
    connection.setRequestProperty("Authorization", "Bearer $token")
    connection.setRequestProperty("Accept", "application/json")

    val tmdbResponse = try {
        connection.inputStream.bufferedReader().use { it.readText() }
    } catch (e: Exception) {
        println("Skipping TMDB season $season fetch (${e.message})")
        "{}"
    }

    val tmdbJson = tmdbJsonParser.parseToJsonElement(tmdbResponse).jsonObject
    val tmdbEpisodesArray = tmdbJson["episodes"]?.jsonArray ?: buildJsonArray {}
    tmdbEpisodesArray.map { epElement ->
        val epObj = epElement.jsonObject
        val epNum = epObj["episode_number"]?.jsonPrimitive?.int ?: 0
        val epName = epObj["name"]?.jsonPrimitive?.content ?: "UNKNOWN"
        TmdbOffsetEpisode(epNum, epName)
    }
}

private fun writeOffsetMappingReport(
    sortedMappings: List<Pair<String, MappingResult.Success>>,
    token: String
) {
    val seasonCache = mutableMapOf<Int, List<TmdbOffsetEpisode>>()
    val seasonOffsets = mutableMapOf<Int, Int>()
    val outputFile = File("build/mapping_result_full.txt")
    outputFile.parentFile.mkdirs()

    outputFile.bufferedWriter().use { writer ->
        writer.write("--- ПОЛНЫЙ РЕЗУЛЬТАТ МАППИНГА ВСЕХ СЕЗОНОВ ---\n\n")
        for ((fileName, result) in sortedMappings) {
            val season = result.seasons.firstOrNull()
            val episode = result.episodes.firstOrNull()
            if (season == null || episode == null) continue

            val currentOffset = seasonOffsets.getOrDefault(season, 0)
            val targetTmdbEpisode = episode - currentOffset
            val matchedTmdb = fetchTmdbSeason(seasonCache, season, token).find { it.episodeNumber == targetTmdbEpisode }
            val tmdbName = matchedTmdb?.name ?: "UNKNOWN (NOT FOUND)"

            writer.write("Файл: $fileName\n")
            writer.write("  -> Распарсен массив серий: ${result.episodes} для сезона $season\n")
            writer.write("  -> Сдвиг для сезона $season: $currentOffset\n")
            writer.write("  -> РЕЗУЛЬТАТ СКЛЕЙКИ: TMDB -> [S${season}E${targetTmdbEpisode}] $tmdbName\n\n")
            seasonOffsets[season] = currentOffset + (result.episodes.size - 1)
        }
    }
}
