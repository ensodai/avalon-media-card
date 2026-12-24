package org.ensodai.avalonmediacard.plugin.recommendation

import org.ensodai.avalonmediacard.contract.model.AffinityVector
import org.ensodai.avalonmediacard.plugin.recommendation.interpreter.InterpreterContext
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
import kotlin.test.Test
import kotlin.test.assertTrue

class RelevanceMathTest {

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

    // Вспомогательный метод для симуляции профиля
    private fun evaluatePersona(
        vector: AffinityVector,
        hour: Int,
        isWeekend: Boolean
    ): List<String> {
        val context = InterpreterContext(
            affinityVector = vector,
            topGenres = listOf("878", "28"), // Фантастика, Боевик
            topKeywords = emptyList(),
            localHour = hour,
            localizedGenres = emptyMap(),
            isWeekend = isWeekend
        )

        // Прогоняем карусельные блюпринты (исключая HERO баннер) и сортируем по скору
        return allBlueprints
            .filter { it != ExploitCurrentObsessionBlueprint }
            .mapNotNull { it.evaluate(context) }
            .sortedByDescending { it.relevanceScore }
            .map { it.blueprintId }
    }

    @Test
    fun `test Time Multiplier pushes temporal blueprints to the top`() {
        // Базовый любитель фантастики
        val vector = AffinityVector(
            genreWeights = mapOf("878" to 0.9, "18" to 0.5),
            pacingWeights = mapOf("slow" to 0.9), // Любит медленное кино
            recentWatchedIds = emptyList()
        )

        // Днем на выходных побеждают обычные или дневные блюпринты
        assertTrue(evaluatePersona(vector, hour = 14, isWeekend = true).isNotEmpty())

        // Ночью (23:00) ночной меланхоличный блюпринт должен взлететь в топ благодаря темпу и множителю
        val nightTop = evaluatePersona(vector, hour = 23, isWeekend = false)

        assertTrue(
            nightTop.take(3).contains("TEMP_MIDNIGHT_MELANCHOLY"),
            "Математика времени не сработала: ночные блюпринты не пробились в ТОП-3 ночью. Топ: ${nightTop.take(5)}"
        )
    }

    @Test
    fun `test Serendipity Multiplier breaks the comfort zone`() {
        // Эстет: любит тяжелые жанры, но ненавидит мультики
        val vector = AffinityVector(
            genreWeights = mapOf("53" to 0.9, "878" to 0.9, "18" to 0.8, "16" to 0.0),
            recentWatchedIds = emptyList()
        )

        val topBlueprints = evaluatePersona(vector, hour = 20, isWeekend = false)

        // Проверяем: блюпринт "Ловушка для взрослых" (взрослая анимация) должен сработать, 
        // получить свой serendipityMultiplier = 1.9 и выскочить в ТОП-3
        assertTrue(
            topBlueprints.take(3).contains("SERENDIPITY_ANIMATION_TRAP"),
            "Математика выхода из зоны комфорта не сработала: серендипность не вытянула блюпринт"
        )
    }
}
