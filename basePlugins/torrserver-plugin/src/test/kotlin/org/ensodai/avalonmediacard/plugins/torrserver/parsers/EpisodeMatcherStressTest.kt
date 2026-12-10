package org.ensodai.avalonmediacard.plugins.torrserver.parsers

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.ensodai.avalonmediacard.contract.parsers.EpisodeMatcher
import org.ensodai.avalonmediacard.contract.parsers.MappingResult
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

@Serializable
data class TestCaseItem(
    val root: String = "",
    val path: String,
    val expectedSeasons: List<Int> = emptyList(),
    val expectedEpisodes: List<Int> = emptyList(),
    val isAbsolute: Boolean = false,
    val description: String = ""
)

class EpisodeMatcherStressTest {

    private val matcher = EpisodeMatcher()
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val scratchDir = File(System.getProperty("java.io.tmpdir"), "scratch")

    private fun runSuite(filename: String) {
        val file = File(scratchDir, filename)
        if (!file.exists()) {
            println("Test suite file ${file.absolutePath} not found yet, skipping.")
            return
        }

        val testCases = json.decodeFromString<List<TestCaseItem>>(file.readText())
        val failures = testCases.mapIndexedNotNull { index, tc ->
            val result = matcher.parseBatch(tc.root, listOf(tc.path))[tc.path]
            if (isTestCaseMatched(result, tc)) null else formatFailure(index, tc, result)
        }

        failures.take(15).forEach(::println)
        assertTrue(failures.isEmpty(), "Suite $filename had ${failures.size} failures out of ${testCases.size}")
    }

    @Test
    fun testSuite1SceneTorrents() = runSuite("tests_agent1_scene.json")

    @Test
    fun testSuite2RutubeVk() = runSuite("tests_agent2_rutube_vk.json")

    @Test
    fun testSuite3AnimeAsian() = runSuite("tests_agent3_anime_asian.json")

    @Test
    fun testSuite4TrickyTitles() = runSuite("tests_agent4_tricky_titles.json")
}

private fun isTestCaseMatched(result: MappingResult?, tc: TestCaseItem): Boolean = when (result) {
    is MappingResult.Success ->
        matchesListOrEmpty(result.seasons, tc.expectedSeasons) &&
            matchesListOrEmpty(result.episodes, tc.expectedEpisodes)
    is MappingResult.Partial ->
        (tc.expectedSeasons.isEmpty() || tc.isAbsolute) &&
            matchesListOrEmpty(result.episodes, tc.expectedEpisodes)
    is MappingResult.Failed, null -> tc.expectedEpisodes.isEmpty() && tc.expectedSeasons.isEmpty()
}

private fun matchesListOrEmpty(actual: List<Int>, expected: List<Int>): Boolean =
    expected.isEmpty() || actual.sorted() == expected.sorted()

private fun formatFailure(index: Int, tc: TestCaseItem, result: MappingResult?): String = """
    [FAIL #$index] '${tc.description}'
       Root:     '${tc.root}'
       Path:     '${tc.path}'
       Expected: S=${tc.expectedSeasons}, E=${tc.expectedEpisodes}, abs=${tc.isAbsolute}
       Actual:   $result
""".trimIndent()
