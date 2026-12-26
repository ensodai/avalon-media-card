package org.ensodai.avalonmediacard.feature.aiRecommendations.infrastructure

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.AiRecommendationInputItemDto
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaImageType
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.model.TmdbMultiSearchDto
import org.ensodai.avalonmediacard.database.MediaImageTable
import org.ensodai.avalonmediacard.database.MediaTranslationTable
import org.ensodai.avalonmediacard.database.UserMovieTable
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.OptionalTmdbMediaType
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.TmdbEntityTypeLookup
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.TmdbMediaTypeRaw
import org.ensodai.avalonmediacard.feature.aiRecommendations.domain.parseTmdbEntityType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.select

private const val HIGH_RATING_THRESHOLD = 8
private const val RELEASE_YEAR_PREFIX_LENGTH = 4
private const val PREFERRED_TITLE_LANGUAGE = "ru"
private const val FALLBACK_TITLE_LANGUAGE = "en"

internal data class MediaMeta(
    val externalId: String,
    val entityType: EntityType,
    val releaseYear: Int?
)

internal fun recentWatchedCondition(userId: Uuid): Op<Boolean> =
    (UserMovieTable.userId eq userId) and
        (UserMovieTable.status inList listOf(MediaStatus.COMPLETED, MediaStatus.WATCHING))

internal fun highRatedCondition(userId: Uuid): Op<Boolean> =
    (UserMovieTable.userId eq userId) and
        (UserMovieTable.userRating greaterEq HIGH_RATING_THRESHOLD)

internal fun plannedCondition(userId: Uuid): Op<Boolean> =
    (UserMovieTable.userId eq userId) and
        (UserMovieTable.status eq MediaStatus.PLANNED)

internal fun loadTitles(mediaIds: List<Uuid>): Map<Uuid, String> {
    val rows = MediaTranslationTable
        .select(MediaTranslationTable.mediaId, MediaTranslationTable.language, MediaTranslationTable.title)
        .where { MediaTranslationTable.mediaId inList mediaIds }
        .toList()
    return rows
        .groupBy { it[MediaTranslationTable.mediaId].value }
        .mapValues { (_, translations) ->
            val preferred = translations.firstOrNull {
                it[MediaTranslationTable.language].startsWith(PREFERRED_TITLE_LANGUAGE, ignoreCase = true)
            }
            val fallback = translations.firstOrNull {
                it[MediaTranslationTable.language].startsWith(FALLBACK_TITLE_LANGUAGE, ignoreCase = true)
            }
            (preferred ?: fallback ?: translations.first())[MediaTranslationTable.title]
        }
}

internal fun loadPosters(mediaIds: List<Uuid>): Map<Uuid, String> {
    return MediaImageTable
        .select(MediaImageTable.mediaId, MediaImageTable.url)
        .where {
            (MediaImageTable.mediaId inList mediaIds) and
                (MediaImageTable.imageType eq MediaImageType.POSTER)
        }
        .toList()
        .groupBy { it[MediaImageTable.mediaId].value }
        .mapValues { (_, list) -> list.first()[MediaImageTable.url] }
}

internal fun toSearchInputItem(dto: TmdbMultiSearchDto): AiRecommendationInputItemDto? {
    val type = (parseTmdbEntityType(OptionalTmdbMediaType.Present(TmdbMediaTypeRaw(dto.mediaType)))
        as? TmdbEntityTypeLookup.Supported)?.type ?: return null
    val title = dto.title ?: dto.name ?: dto.originalTitle ?: dto.originalName ?: "#${dto.id}"
    val year = (dto.releaseDate ?: dto.firstAirDate)?.take(RELEASE_YEAR_PREFIX_LENGTH)?.toIntOrNull()
    return AiRecommendationInputItemDto(
        mediaId = dto.id.toString(),
        mediaType = type,
        title = title,
        posterPath = dto.posterPath,
        releaseYear = year
    )
}

