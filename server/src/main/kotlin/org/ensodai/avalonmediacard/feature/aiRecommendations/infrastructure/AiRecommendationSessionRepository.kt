package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure

import kotlin.uuid.Uuid
import kotlinx.serialization.SerializationException
import org.ensodai.avalonmediacard.contract.common.ContractJson
import org.ensodai.avalonmediacard.contract.model.AiRecommendationCardDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationInputItemDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSessionDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSessionStatus
import org.ensodai.avalonmediacard.contract.model.AiTargetMediaType
import org.ensodai.avalonmediacard.database.AiRecommendationSessionTable
import org.ensodai.avalonmediacard.database.dbQuery
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insertAndGetId
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.koin.core.annotation.Single
import org.slf4j.LoggerFactory

private const val MAX_SESSION_TITLE_LENGTH = 255
private const val DEFAULT_SESSION_LIST_LIMIT = 30
private val logger = LoggerFactory.getLogger(AiRecommendationSessionRepository::class.java)

@Single
class AiRecommendationSessionRepository {

    suspend fun createSession(
        userId: Uuid,
        title: String,
        targetMediaType: AiTargetMediaType,
        userNote: String?,
        inputItems: List<AiRecommendationInputItemDto>
    ): AiRecommendationSessionDto {
        val inputJson = ContractJson.encodeToString(inputItems)
        val createdId = dbQuery {
            AiRecommendationSessionTable.insertAndGetId {
                it[AiRecommendationSessionTable.userId] = userId
                it[AiRecommendationSessionTable.title] = title.take(MAX_SESSION_TITLE_LENGTH)
                it[AiRecommendationSessionTable.targetMediaType] = targetMediaType
                it[AiRecommendationSessionTable.userNote] = userNote
                it[AiRecommendationSessionTable.inputItemsJson] = inputJson
                it[AiRecommendationSessionTable.status] = AiRecommendationSessionStatus.RUNNING
                it[AiRecommendationSessionTable.isCollapsed] = false
            }.value
        }
        return getSession(userId, createdId)
            ?: throw NoSuchElementException("Created AI recommendation session $createdId not found")
    }

    suspend fun updateRedThread(
        sessionId: Uuid,
        redThreadSummary: String,
        latentProfileJson: String,
        sessionTitle: String? = null
    ) {
        val cleanTitle = sessionTitle?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_SESSION_TITLE_LENGTH)
        dbQuery<Unit> {
            AiRecommendationSessionTable.update({ AiRecommendationSessionTable.id eq sessionId }) {
                it[AiRecommendationSessionTable.redThreadSummary] = redThreadSummary
                it[AiRecommendationSessionTable.latentProfileJson] = latentProfileJson
                if (cleanTitle != null) {
                    it[AiRecommendationSessionTable.title] = cleanTitle
                }
            }
        }
    }

    suspend fun markCompleted(
        userId: Uuid,
        sessionId: Uuid,
        cards: List<AiRecommendationCardDto>
    ): AiRecommendationSessionDto {
        val resultsJson = ContractJson.encodeToString(cards)
        dbQuery<Unit> {
            AiRecommendationSessionTable.update({ AiRecommendationSessionTable.id eq sessionId }) {
                it[AiRecommendationSessionTable.resultsJson] = resultsJson
                it[AiRecommendationSessionTable.status] = AiRecommendationSessionStatus.COMPLETED
                it[AiRecommendationSessionTable.errorMessage] = null
            }
        }
        return getSession(userId, sessionId)
            ?: throw NoSuchElementException("Completed AI recommendation session $sessionId not found")
    }

    suspend fun markFailed(
        sessionId: Uuid,
        errorMessage: String
    ) {
        dbQuery<Unit> {
            AiRecommendationSessionTable.update({ AiRecommendationSessionTable.id eq sessionId }) {
                it[AiRecommendationSessionTable.status] = AiRecommendationSessionStatus.FAILED
                it[AiRecommendationSessionTable.errorMessage] = errorMessage
            }
        }
    }

    suspend fun markCancelled(sessionId: Uuid) {
        dbQuery<Unit> {
            AiRecommendationSessionTable.update({ AiRecommendationSessionTable.id eq sessionId }) {
                it[AiRecommendationSessionTable.status] = AiRecommendationSessionStatus.CANCELLED
            }
        }
    }

    suspend fun getSession(userId: Uuid, sessionId: Uuid): AiRecommendationSessionDto? = dbQuery {
        AiRecommendationSessionTable
            .selectAll()
            .where {
                (AiRecommendationSessionTable.id eq sessionId) and
                    (AiRecommendationSessionTable.userId eq userId)
            }
            .singleOrNull()
            ?.toSessionDto()
    }

    suspend fun listSessions(
        userId: Uuid,
        limit: Int = DEFAULT_SESSION_LIST_LIMIT
    ): List<AiRecommendationSessionDto> = dbQuery {
        AiRecommendationSessionTable
            .selectAll()
            .where { AiRecommendationSessionTable.userId eq userId }
            .orderBy(AiRecommendationSessionTable.createdAt to SortOrder.DESC)
            .limit(limit)
            .map { it.toSessionDto() }
    }

    suspend fun setCollapsed(userId: Uuid, sessionId: Uuid, collapsed: Boolean): Boolean = dbQuery {
        AiRecommendationSessionTable.update({
            (AiRecommendationSessionTable.id eq sessionId) and
                (AiRecommendationSessionTable.userId eq userId)
        }) {
            it[AiRecommendationSessionTable.isCollapsed] = collapsed
        } > 0
    }

    suspend fun deleteSession(userId: Uuid, sessionId: Uuid): Boolean = dbQuery {
        AiRecommendationSessionTable.deleteWhere {
            (AiRecommendationSessionTable.id eq sessionId) and
                (AiRecommendationSessionTable.userId eq userId)
        } > 0
    }
}

private fun ResultRow.toSessionDto(): AiRecommendationSessionDto {
    val inputItems = decodeJsonListOrEmpty(this[AiRecommendationSessionTable.inputItemsJson]) { raw ->
        ContractJson.decodeFromString<List<AiRecommendationInputItemDto>>(raw)
    }
    val cards = decodeJsonListOrEmpty(this[AiRecommendationSessionTable.resultsJson]) { raw ->
        ContractJson.decodeFromString<List<AiRecommendationCardDto>>(raw)
    }

    return AiRecommendationSessionDto(
        id = this[AiRecommendationSessionTable.id].value.toString(),
        title = this[AiRecommendationSessionTable.title],
        targetMediaType = this[AiRecommendationSessionTable.targetMediaType],
        userNote = this[AiRecommendationSessionTable.userNote],
        inputItems = inputItems,
        redThreadSummary = this[AiRecommendationSessionTable.redThreadSummary],
        cards = cards,
        status = this[AiRecommendationSessionTable.status],
        errorMessage = this[AiRecommendationSessionTable.errorMessage],
        isCollapsed = this[AiRecommendationSessionTable.isCollapsed],
        createdAtEpochMs = this[AiRecommendationSessionTable.createdAt].toEpochMilliseconds()
    )
}

private fun <T> decodeJsonListOrEmpty(raw: String?, decode: (String) -> List<T>): List<T> =
    if (raw.isNullOrBlank()) {
        emptyList()
    } else {
        try {
            decode(raw)
        } catch (e: SerializationException) {
            logger.warn("Failed to decode AI recommendation session JSON payload", e)
            emptyList()
        }
    }
