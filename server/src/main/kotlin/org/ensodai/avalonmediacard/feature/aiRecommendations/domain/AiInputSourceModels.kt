package org.ensodai.avalonmediacard.feature.aiRecommendations.domain

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.AiInputSourceKind
import org.koin.core.annotation.Single

private const val WIRE_RECENT_WATCHED = "builtin:recent_watched"
private const val WIRE_HIGH_RATED = "builtin:high_rated"
private const val WIRE_PLANNED = "builtin:planned"
private const val WIRE_CUSTOM_PREFIX = "custom:"

/**
 * Типизированный идентификатор источника входных элементов для AI-подбора.
 * Преобразует внешний строковый wire-ID контракта ровно один раз на RPC-границе.
 */
sealed interface AiInputSourceId {
    fun toWireId(): String

    data object RecentWatched : AiInputSourceId {
        override fun toWireId(): String = WIRE_RECENT_WATCHED
    }

    data object HighRated : AiInputSourceId {
        override fun toWireId(): String = WIRE_HIGH_RATED
    }

    data object Planned : AiInputSourceId {
        override fun toWireId(): String = WIRE_PLANNED
    }

    data class CustomList(val listId: Uuid) : AiInputSourceId {
        override fun toWireId(): String = "$WIRE_CUSTOM_PREFIX$listId"
    }

    companion object {
        fun parse(raw: String): AiInputSourceId? = when {
            raw == WIRE_RECENT_WATCHED -> RecentWatched
            raw == WIRE_HIGH_RATED -> HighRated
            raw == WIRE_PLANNED -> Planned
            raw.startsWith(WIRE_CUSTOM_PREFIX) ->
                Uuid.parseOrNull(raw.removePrefix(WIRE_CUSTOM_PREFIX))?.let(::CustomList)
            else -> null
        }
    }
}

/**
 * Резолвер отображаемых заголовков встроенных источников входных элементов по [AiInputSourceKind].
 */
@Single
class AiInputSourceTitleResolver {
    private val titlesByKind: Map<AiInputSourceKind, String> = mapOf(
        AiInputSourceKind.RECENT_WATCHED to "Recent watched",
        AiInputSourceKind.HIGH_RATED to "High rated (8+)",
        AiInputSourceKind.PLANNED to "Planned"
    )

    fun resolve(kind: AiInputSourceKind): String =
        titlesByKind[kind].orEmpty()
}
