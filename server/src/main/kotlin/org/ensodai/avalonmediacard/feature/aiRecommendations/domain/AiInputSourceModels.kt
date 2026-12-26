package org.ensodai.avalonmediacard.feature.aiRecommendations.domain

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.AiInputSourceKind
import org.koin.core.annotation.Single

private const val WIRE_RECENT_WATCHED = "builtin:recent_watched"
private const val WIRE_HIGH_RATED = "builtin:high_rated"
private const val WIRE_PLANNED = "builtin:planned"
private const val WIRE_CUSTOM_PREFIX = "custom:"

@JvmInline
value class AiInputSourceWireId(val value: String)

@JvmInline
value class AiInputSourceTitle(val value: String)

sealed interface AiInputSourceParseResult {
    data class Parsed(val sourceId: AiInputSourceId) : AiInputSourceParseResult
    data object Unknown : AiInputSourceParseResult
}

/**
 * Типизированный идентификатор источника входных элементов для AI-подбора.
 * Преобразует внешний строковый wire-ID контракта ровно один раз на RPC-границе.
 */
sealed interface AiInputSourceId {
    fun toWireId(): AiInputSourceWireId

    data object RecentWatched : AiInputSourceId {
        override fun toWireId(): AiInputSourceWireId = AiInputSourceWireId(WIRE_RECENT_WATCHED)
    }

    data object HighRated : AiInputSourceId {
        override fun toWireId(): AiInputSourceWireId = AiInputSourceWireId(WIRE_HIGH_RATED)
    }

    data object Planned : AiInputSourceId {
        override fun toWireId(): AiInputSourceWireId = AiInputSourceWireId(WIRE_PLANNED)
    }

    data class CustomList(val listId: Uuid) : AiInputSourceId {
        override fun toWireId(): AiInputSourceWireId = AiInputSourceWireId("$WIRE_CUSTOM_PREFIX$listId")
    }

    companion object {
        fun parse(raw: AiInputSourceWireId): AiInputSourceParseResult {
            val text = raw.value
            val parsed = when {
                text == WIRE_RECENT_WATCHED -> RecentWatched
                text == WIRE_HIGH_RATED -> HighRated
                text == WIRE_PLANNED -> Planned
                text.startsWith(WIRE_CUSTOM_PREFIX) ->
                    Uuid.parseOrNull(text.removePrefix(WIRE_CUSTOM_PREFIX))?.let(::CustomList)
                else -> null
            }
            return parsed?.let(AiInputSourceParseResult::Parsed) ?: AiInputSourceParseResult.Unknown
        }
    }
}

/**
 * Резолвер отображаемых заголовков встроенных источников входных элементов по [AiInputSourceKind].
 */
@Single
class AiInputSourceTitleResolver {
    private val titlesByKind: Map<AiInputSourceKind, AiInputSourceTitle> = mapOf(
        AiInputSourceKind.RECENT_WATCHED to AiInputSourceTitle("Recent watched"),
        AiInputSourceKind.HIGH_RATED to AiInputSourceTitle("High rated (8+)"),
        AiInputSourceKind.PLANNED to AiInputSourceTitle("Planned")
    )

    fun resolve(kind: AiInputSourceKind): AiInputSourceTitle =
        titlesByKind[kind] ?: AiInputSourceTitle("")
}
