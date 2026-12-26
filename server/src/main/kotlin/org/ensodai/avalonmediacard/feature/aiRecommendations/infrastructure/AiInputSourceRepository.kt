package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.AiInputSourceDto
import org.ensodai.avalonmediacard.contract.model.AiInputSourceKind
import org.ensodai.avalonmediacard.contract.model.AiRecommendationInputItemDto
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaType
import org.ensodai.avalonmediacard.database.MediaTable
import org.ensodai.avalonmediacard.database.UserCustomListItemTable
import org.ensodai.avalonmediacard.database.UserCustomListTable
import org.ensodai.avalonmediacard.database.UserMovieTable
import org.ensodai.avalonmediacard.database.dbQuery
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiInputSourceId
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.AiInputSourceTitleResolver
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.OptionalTmdbMediaType
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.TmdbEntityTypeLookup
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.TmdbMediaTypeRaw
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.parseTmdbEntityType
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.TmdbApi
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.searchMulti
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.koin.core.annotation.Single

private const val MAX_SOURCE_ITEMS = 40
private const val MAX_PREVIEW_POSTERS = 3
private const val MAX_SEARCH_ITEMS = 12
private const val MIN_SEARCH_QUERY_LENGTH = 2
private const val DEFAULT_TMDB_SEARCH_LANGUAGE = "ru"

@Single
class AiInputSourceRepository(
    private val tmdbApi: TmdbApi,
    private val titleResolver: AiInputSourceTitleResolver
) {
    suspend fun getInputSources(userId: Uuid): List<AiInputSourceDto> = dbQuery {
        val builtIn = listOf(
            buildBuiltinSource(userId, AiInputSourceId.RecentWatched, AiInputSourceKind.RECENT_WATCHED),
            buildBuiltinSource(userId, AiInputSourceId.HighRated, AiInputSourceKind.HIGH_RATED),
            buildBuiltinSource(userId, AiInputSourceId.Planned, AiInputSourceKind.PLANNED)
        ).filter { it.itemCount > 0 }

        builtIn + loadCustomSources(userId)
    }

    suspend fun getInputSourceItems(
        userId: Uuid,
        sourceId: AiInputSourceId
    ): List<AiRecommendationInputItemDto> = dbQuery {
        val mediaRows = when (sourceId) {
            AiInputSourceId.RecentWatched -> loadUserMovies(recentWatchedCondition(userId))
            AiInputSourceId.HighRated -> loadUserMovies(highRatedCondition(userId))
            AiInputSourceId.Planned -> loadUserMovies(plannedCondition(userId))
            is AiInputSourceId.CustomList -> loadCustomListItems(userId, sourceId.listId)
        }
        enrichMediaRows(mediaRows)
    }

    suspend fun searchMediaForInput(
        query: String,
        language: String = DEFAULT_TMDB_SEARCH_LANGUAGE
    ): List<AiRecommendationInputItemDto> {
        val trimmed = query.trim()
        return if (trimmed.length < MIN_SEARCH_QUERY_LENGTH) {
            emptyList()
        } else {
            tmdbApi.searchMulti(trimmed, page = 1, language = language)
                .mapNotNull(::toSearchInputItem)
                .take(MAX_SEARCH_ITEMS)
        }
    }

    private fun buildBuiltinSource(
        userId: Uuid,
        sourceId: AiInputSourceId,
        kind: AiInputSourceKind
    ): AiInputSourceDto {
        val condition = when (sourceId) {
            AiInputSourceId.RecentWatched -> recentWatchedCondition(userId)
            AiInputSourceId.HighRated -> highRatedCondition(userId)
            AiInputSourceId.Planned -> plannedCondition(userId)
            is AiInputSourceId.CustomList ->
                throw IllegalArgumentException("Custom list is not a built-in source: $sourceId")
        }
        val count = UserMovieTable.selectAll().where { condition }.count().toInt()
        val previewMediaIds = UserMovieTable
            .select(UserMovieTable.mediaId)
            .where { condition }
            .orderBy(UserMovieTable.lastWatchedAt to SortOrder.DESC)
            .limit(MAX_PREVIEW_POSTERS)
            .map { it[UserMovieTable.mediaId].value }
        val postersById = loadPosters(previewMediaIds)
        val previewPosters = previewMediaIds.mapNotNull { postersById[it] }
        return AiInputSourceDto(
            id = sourceId.toWireId().value,
            title = titleResolver.resolve(kind).value,
            kind = kind,
            itemCount = count,
            previewPosterPaths = previewPosters
        )
    }

    private fun loadCustomSources(userId: Uuid): List<AiInputSourceDto> {
        val lists = UserCustomListTable
            .selectAll()
            .where { UserCustomListTable.userId eq userId }
            .orderBy(UserCustomListTable.updatedAt to SortOrder.DESC)
            .toList()
        if (lists.isEmpty()) return emptyList()
        val listIds = lists.map { it[UserCustomListTable.id].value }
        val itemRows = UserCustomListItemTable
            .select(UserCustomListItemTable.listId, UserCustomListItemTable.mediaId)
            .where { UserCustomListItemTable.listId inList listIds }
            .orderBy(UserCustomListItemTable.rank to SortOrder.ASC)
            .toList()
        val realCounts = itemRows.groupingBy { it[UserCustomListItemTable.listId] }.eachCount()
        val previewIdsByList = itemRows
            .groupBy { it[UserCustomListItemTable.listId] }
            .mapValues { (_, rows) -> rows.take(MAX_PREVIEW_POSTERS).map { it[UserCustomListItemTable.mediaId].value } }
        val postersById = loadPosters(previewIdsByList.values.flatten().distinct())
        return lists.map { row ->
            val listUuid = row[UserCustomListTable.id].value
            val sourceId = AiInputSourceId.CustomList(listUuid)
            AiInputSourceDto(
                id = sourceId.toWireId().value,
                title = row[UserCustomListTable.name],
                kind = AiInputSourceKind.CUSTOM_LIST,
                itemCount = realCounts[listUuid] ?: 0,
                previewPosterPaths = previewIdsByList[listUuid].orEmpty().mapNotNull { postersById[it] }
            )
        }
    }

    private fun loadCustomListItems(userId: Uuid, listUuid: Uuid): List<Pair<Uuid, MediaMeta>> {
        val ownsList = UserCustomListTable.selectAll()
            .where { (UserCustomListTable.id eq listUuid) and (UserCustomListTable.userId eq userId) }
            .empty()
            .not()
        if (!ownsList) return emptyList()

        return (UserCustomListItemTable innerJoin MediaTable)
            .select(MediaTable.id, MediaTable.externalId, MediaTable.mediaType, MediaTable.releaseYear)
            .where { UserCustomListItemTable.listId eq listUuid }
            .orderBy(UserCustomListItemTable.rank to SortOrder.ASC)
            .limit(MAX_SOURCE_ITEMS)
            .map { row ->
                val entityType = (
                    parseTmdbEntityType(
                        OptionalTmdbMediaType.Present(TmdbMediaTypeRaw(row[MediaTable.mediaType].lowercase()))
                    ) as? TmdbEntityTypeLookup.Supported
                    )?.type ?: EntityType.MOVIE
                row[MediaTable.id].value to MediaMeta(
                    externalId = row[MediaTable.externalId],
                    entityType = entityType,
                    releaseYear = row[MediaTable.releaseYear]
                )
            }
    }

    private fun loadUserMovies(condition: Op<Boolean>): List<Pair<Uuid, MediaMeta>> {
        return (UserMovieTable innerJoin MediaTable)
            .select(MediaTable.id, MediaTable.externalId, UserMovieTable.mediaType, MediaTable.releaseYear)
            .where { condition }
            .orderBy(UserMovieTable.lastWatchedAt to SortOrder.DESC)
            .limit(MAX_SOURCE_ITEMS)
            .map { row ->
                val entityType = if (row[UserMovieTable.mediaType] == MediaType.TV) {
                    EntityType.TV
                } else {
                    EntityType.MOVIE
                }
                row[MediaTable.id].value to MediaMeta(
                    externalId = row[MediaTable.externalId],
                    entityType = entityType,
                    releaseYear = row[MediaTable.releaseYear]
                )
            }
    }

    private fun enrichMediaRows(mediaRows: List<Pair<Uuid, MediaMeta>>): List<AiRecommendationInputItemDto> {
        if (mediaRows.isEmpty()) return emptyList()
        val mediaIds = mediaRows.map { it.first }
        val titlesByMediaId = loadTitles(mediaIds)
        val postersByMediaId = loadPosters(mediaIds)

        return mediaRows.map { (mediaUuid, meta) ->
            AiRecommendationInputItemDto(
                mediaId = meta.externalId,
                mediaType = meta.entityType,
                title = titlesByMediaId[mediaUuid] ?: meta.externalId,
                posterPath = postersByMediaId[mediaUuid],
                releaseYear = meta.releaseYear
            )
        }
    }
}
