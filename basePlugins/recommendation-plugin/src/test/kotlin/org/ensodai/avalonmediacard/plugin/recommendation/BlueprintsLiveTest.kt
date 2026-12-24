package org.ensodai.avalonmediacard.plugin.recommendation

import org.ensodai.avalonmediacard.contract.model.AffinityVector
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.InterpreterBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.InterpreterContext
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.SemanticSegment
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.ActorMoodSynergyBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.AestheticAuteurThemesBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.AestheticBlackAndWhiteBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.AestheticDecadeNostalgiaBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.AestheticForeignGemsBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.AestheticIndieDarlingsBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.AestheticStudioVibeBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.BingeWatchingWeekendBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.DirectorStudioSynergyBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.EchoChamberBreakerBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.ExploitActorBingeBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.ExploitBecauseYouWatchedBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.ExploitCurrentObsessionBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.ExploitDirectorDeepDiveBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.ExploitGenreMastersBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.MicroNicheExplorationBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.MoodAdrenalineSpikeBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.MoodClaustrophobiaBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.MoodDarkComedyMixBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.MoodHeartwarmingBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.MoodMindBenderBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.MoodUnapologeticGritBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.NostalgiaTriggerBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.SerendipityActorPivotBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.SerendipityAnimationTrapBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.SerendipityBlindSpotBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.SerendipityDecadeSwapBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.SerendipityGenreBendBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.SerendipityTropeIsolationBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.SocialCriticsChoiceBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.SocialFranchiseBingeBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.SocialGuiltyPleasureBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.SocialHiddenGemsBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.SocialTrendingNowBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.SocialUpcomingHypeBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.TempAfterWorkDecompressBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.TempLunchBreakBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.TempMidnightMelancholyBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.TempMorningRushBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.TempSundayCozyBlueprint
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.blueprints.TempWeekendEpicBingeBlueprint
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BlueprintsLiveTest {

    private val allBlueprints = listOf(
        SerendipityTropeIsolationBlueprint,
        TempAfterWorkDecompressBlueprint,
        TempMorningRushBlueprint,
        TempLunchBreakBlueprint,
        TempMidnightMelancholyBlueprint,
        TempSundayCozyBlueprint,
        TempWeekendEpicBingeBlueprint,
        BingeWatchingWeekendBlueprint,
        AestheticStudioVibeBlueprint,
        AestheticAuteurThemesBlueprint,
        AestheticDecadeNostalgiaBlueprint,
        AestheticIndieDarlingsBlueprint,
        AestheticBlackAndWhiteBlueprint,
        AestheticForeignGemsBlueprint,
        MoodDarkComedyMixBlueprint,
        MoodClaustrophobiaBlueprint,
        MoodMindBenderBlueprint,
        MoodUnapologeticGritBlueprint,
        MoodHeartwarmingBlueprint,
        MoodAdrenalineSpikeBlueprint,
        DirectorStudioSynergyBlueprint,
        NostalgiaTriggerBlueprint,
        ActorMoodSynergyBlueprint,
        SerendipityActorPivotBlueprint,
        SerendipityGenreBendBlueprint,
        SerendipityDecadeSwapBlueprint,
        SerendipityAnimationTrapBlueprint,
        SerendipityBlindSpotBlueprint,
        EchoChamberBreakerBlueprint,
        MicroNicheExplorationBlueprint,
        SocialHiddenGemsBlueprint,
        SocialTrendingNowBlueprint,
        SocialUpcomingHypeBlueprint,
        SocialCriticsChoiceBlueprint,
        SocialGuiltyPleasureBlueprint,
        SocialFranchiseBingeBlueprint,
        ExploitBecauseYouWatchedBlueprint,
        ExploitCurrentObsessionBlueprint,
        ExploitActorBingeBlueprint,
        ExploitDirectorDeepDiveBlueprint,
        ExploitGenreMastersBlueprint
    )

    @Test
    fun testAllBlueprintsGenerateValidTmdbQueries() {
        val token = resolveTmdbToken()
        if (token.isBlank()) {
            println("Skipping BlueprintsLiveTest: TMDB_READ_TOKEN not found in environment or .env")
            return
        }

        val failedBlueprints = mutableListOf<String>()
        var successCount = 0

        for (blueprint in allBlueprints) {
            val segment = evaluateInAnyTimeCondition(blueprint)
            assertNotNull(
                segment,
                "Blueprint ${blueprint.blueprintId} could not be evaluated with saturated vector in any time condition"
            )
            if (verifyDiscoverRequest(blueprint.blueprintId, segment, token)) {
                successCount++
            } else {
                failedBlueprints.add(blueprint.blueprintId)
            }
        }

        println("TMDB Live Test Complete. Success: $successCount, Failed: ${failedBlueprints.size}")
        assertTrue(failedBlueprints.isEmpty(), "Some blueprints generated invalid TMDB parameters: $failedBlueprints")
    }
}

private fun resolveTmdbToken(): String {
    val fromEnv = System.getenv("TMDB_READ_TOKEN")?.trim()?.removeSurrounding("\"").orEmpty()
    val fromFile = if (fromEnv.isEmpty()) {
        listOf(File(".env"), File("../../.env"), File("../../../.env"))
            .firstOrNull { it.exists() }
            ?.readLines()
            ?.firstOrNull { it.startsWith("TMDB_READ_TOKEN=") }
            ?.substringAfter("=")
            ?.trim()
            ?.removeSurrounding("\"")
            .orEmpty()
    } else {
        ""
    }
    return fromEnv.ifEmpty { fromFile }
}

private fun evaluateInAnyTimeCondition(blueprint: InterpreterBlueprint): SemanticSegment? =
    evaluateForWeekendFlag(blueprint, isWeekend = true) ?: evaluateForWeekendFlag(blueprint, isWeekend = false)

private fun evaluateForWeekendFlag(blueprint: InterpreterBlueprint, isWeekend: Boolean): SemanticSegment? {
    val levels = listOf(1.0 to 1.0, 0.5 to 1.0, 1.0 to 0.5, 0.3 to 0.3, 1.0 to 0.1)
    val vectors = levels.flatMap { (gLevel, kLevel) ->
        listOf(0.1, 0.9).flatMap { fLevel ->
            listOf(0.1, 0.9).map { aLevel -> buildSaturatedVector(gLevel, kLevel, fLevel, aLevel) }
        }
    }
    return vectors.asSequence()
        .flatMap { vector ->
            (0..23).asSequence().mapNotNull { hour ->
                blueprint.evaluate(
                    InterpreterContext(
                        affinityVector = vector,
                        topGenres = listOf("878", "28", "12", "18"),
                        topKeywords = listOf("123", "456", "789"),
                        localHour = hour,
                        localizedGenres = mapOf("878" to "Фантастика", "18" to "Драма"),
                        isWeekend = isWeekend
                    )
                )
            }
        }
        .firstOrNull()
}

private fun buildSaturatedVector(
    genreLevel: Double,
    keywordLevel: Double,
    fastPacingLevel: Double,
    aLevel: Double
): AffinityVector {
    val allGenres = (1..1000).associate { it.toString() to genreLevel }.toMutableMap()
    allGenres["16"] = aLevel
    val allKeywords = (1..5000).associate { it.toString() to keywordLevel }
    val allEntities = (1..5000).associate { it.toString() to genreLevel }
    val allPacing = mapOf(
        "slow_epic" to genreLevel,
        "fast_paced" to genreLevel,
        "fast" to fastPacingLevel,
        "slow" to (1.0 - fastPacingLevel)
    )
    val allEras = mapOf("1990s" to genreLevel, "2000s" to genreLevel, "2010s" to genreLevel, "2020s" to genreLevel)
    val moodWeights = listOf("laugh", "tension", "dark", "joy", "intellectual", "adrenaline")
        .associateWith { keywordLevel }

    return AffinityVector(
        genreWeights = allGenres,
        keywordWeights = allKeywords,
        directorWeights = allEntities,
        actorWeights = allEntities,
        companyWeights = allEntities,
        pacingWeights = allPacing,
        eraWeights = allEras,
        moodWeights = moodWeights + allKeywords,
        recentWatchedIds = listOf("1", "2", "3"),
        sessionBingeVector = mapOf("878" to 0.8)
    )
}

private fun verifyDiscoverRequest(blueprintId: String, segment: SemanticSegment, token: String): Boolean {
    val typeStr = if (segment.targetType == EntityType.TV) "tv" else "movie"
    val querySuffix = segment.queryParams.entries.joinToString("") { (k, v) ->
        "&$k=${URLEncoder.encode(v, "UTF-8")}"
    }
    val urlString = "https://api.themoviedb.org/3/discover/$typeStr?language=ru-RU$querySuffix"
    return try {
        val connection = URI(urlString).toURL().openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.setRequestProperty("Authorization", "Bearer $token")
        connection.setRequestProperty("Accept", "application/json")
        val responseCode = connection.responseCode
        if (responseCode == 200) {
            println("[OK] $blueprintId: $urlString")
            true
        } else {
            val errorStream = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            println("[ERROR] $blueprintId returned $responseCode: $errorStream (URL: $urlString)")
            false
        }
    } catch (e: Exception) {
        println("[ERROR] $blueprintId network exception: ${e.message}")
        false
    }
}
