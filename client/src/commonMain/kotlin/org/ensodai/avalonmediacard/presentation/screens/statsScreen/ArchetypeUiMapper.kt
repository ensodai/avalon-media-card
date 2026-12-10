package org.ensodai.avalonmediacard.presentation.screens.statsScreen

import androidx.compose.ui.graphics.Color
import org.ensodai.avalonmediacard.contract.model.ArchetypeType

private const val SCIFI_START_HEX = 0xFF6A11CB
private const val SCIFI_END_HEX = 0xFF2575FC
private const val SUSPENSE_START_HEX = 0xFF8E0E00
private const val SUSPENSE_END_HEX = 0xFF1F1C18
private const val EMPATH_START_HEX = 0xFFE55D87
private const val EMPATH_END_HEX = 0xFF5FC3E4
private const val DOPAMINE_START_HEX = 0xFFF7971E
private const val DOPAMINE_END_HEX = 0xFFFFD200
private const val VOYAGER_START_HEX = 0xFF11998E
private const val VOYAGER_END_HEX = 0xFF38EF7D
private const val DEFAULT_START_HEX = 0xFF2C3E50
private const val DEFAULT_END_HEX = 0xFF34495E

object ArchetypeUiMapper {

    fun getGradientColors(type: ArchetypeType?): List<Color> {
        return when (type) {
            ArchetypeType.SCIFI_VISIONARY -> listOf(Color(SCIFI_START_HEX), Color(SCIFI_END_HEX))
            ArchetypeType.SUSPENSE_HUNTER -> listOf(Color(SUSPENSE_START_HEX), Color(SUSPENSE_END_HEX))
            ArchetypeType.DEEP_EMPATH -> listOf(Color(EMPATH_START_HEX), Color(EMPATH_END_HEX))
            ArchetypeType.DOPAMINE_SEEKER -> listOf(Color(DOPAMINE_START_HEX), Color(DOPAMINE_END_HEX))
            ArchetypeType.CURIOUS_VOYAGER -> listOf(Color(VOYAGER_START_HEX), Color(VOYAGER_END_HEX))
            null -> listOf(Color(DEFAULT_START_HEX), Color(DEFAULT_END_HEX))
        }
    }
}
