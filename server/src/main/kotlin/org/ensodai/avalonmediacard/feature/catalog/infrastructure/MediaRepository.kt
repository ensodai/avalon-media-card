package org.ensodai.avalonmediacard.feature.catalog.infrastructure

import kotlin.time.Instant
import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaMetadata
import org.ensodai.avalonmediacard.contract.plugins.GenreDictionaryProvider
import org.ensodai.avalonmediacard.contract.slot.EpisodeItem
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.media.MediaMetadataStore
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.media.MediaPersonStore
import org.ensodai.avalonmediacard.feature.catalog.infrastructure.media.MediaSeasonStore
import org.koin.core.annotation.Single


/**
 * Метаданные закешированного сезона из локальной базы данных.
 *
 * @property episodes Список эпизодов сезона, загруженных из локальной БД.
 * @property updatedAt Временная метка последнего сохранения/обновления сезона в БД (используется для SWR).
 * @property expectedCount Ожидаемое общее количество эпизодов в сезоне из метаданных сериала.
 */
data class CachedSeasonDetails(
    val episodes: List<EpisodeItem>,
    val updatedAt: Instant?,
    val expectedCount: Int?
)

/**
 * Кандидат из таблицы `media` для одноразового дозаполнения стран производства из TMDB.
 */
data class CountryBackfillTarget(
    val mediaId: Uuid,
    val mediaType: EntityType,
    val externalId: String
)

/**
 * Фасад репозитория метаданных каталога медиа, сезонов, эпизодов и персон.
 */
@Single
class MediaRepository(
    private val genreDictionaryProvider: GenreDictionaryProvider
) {
    private val personStore = MediaPersonStore()
    private val seasonStore = MediaSeasonStore()
    private val metadataStore = MediaMetadataStore(personStore, seasonStore)

    suspend fun upsertMetadata(
        catalogId: String,
        externalId: String,
        mediaType: String,
        metadata: MediaMetadata,
        language: String
    ) = metadataStore.upsertMetadata(catalogId, externalId, mediaType, metadata, language)

    suspend fun getMetadataBatch(
        catalogId: String,
        externalIds: List<String>,
        language: String = DEFAULT_LANGUAGE,
        mediaType: String? = null
    ): Map<String, MediaMetadata> =
        metadataStore.getMetadataBatch(catalogId, externalIds, language, genreDictionaryProvider, mediaType)

    suspend fun getMetadataBatchByTypedIds(
        catalogId: String,
        typedIds: List<Pair<String, String>>,
        language: String = DEFAULT_LANGUAGE
    ): Map<Pair<String, String>, MediaMetadata> =
        metadataStore.getMetadataBatchByTypedIds(catalogId, typedIds, language, genreDictionaryProvider)

    suspend fun getMetadata(
        catalogId: String,
        externalId: String,
        language: String = DEFAULT_LANGUAGE,
        mediaType: String? = null
    ): MediaMetadata? = getMetadataBatch(catalogId, listOf(externalId), language, mediaType)[externalId]

    /**
     * Безопасно сохраняет или обновляет информацию о сезоне и сериях (in-place upsert),
     * сохраняя пользовательский прогресс просмотра эпизодов.
     */
    suspend fun upsertSeasonDetails(
        catalogId: String,
        externalId: String,
        language: String,
        seasonNumber: Int,
        episodes: List<EpisodeItem>
    ) = seasonStore.upsertSeasonDetails(catalogId, externalId, language, seasonNumber, episodes)

    /**
     * Загружает закешированные данные сезона из локальной базы данных без проблемы N+1.
     */
    suspend fun getSeasonDetails(
        catalogId: String,
        externalId: String,
        language: String,
        seasonNumber: Int
    ): CachedSeasonDetails? = seasonStore.getSeasonDetails(catalogId, externalId, language, seasonNumber)

    /**
     * Возвращает все TMDB-записи без заполненных стран производства
     * (пользовательские списки и просмотры в приоритете).
     */
    suspend fun getTmdbMediaWithoutCountries(): List<CountryBackfillTarget> =
        metadataStore.getTmdbMediaWithoutCountries()

    /**
     * Обновляет список стран производства для указанной записи `media` (если список не пуст).
     */
    suspend fun saveProductionCountries(mediaId: Uuid, countries: List<String>) =
        metadataStore.saveProductionCountries(mediaId, countries)

    suspend fun markCountriesBackfilled(mediaId: Uuid): Unit =
        metadataStore.markCountriesBackfilled(mediaId)

    suspend fun count(): Long = metadataStore.count()

    suspend fun clearAll(): Int = metadataStore.clearAll()

    private companion object {
        const val DEFAULT_LANGUAGE = "ru"
    }
}
