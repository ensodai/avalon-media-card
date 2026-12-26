package org.ensodai.avalonmediacard.recommendation

import kotlin.uuid.Uuid
import org.ensodai.avalonmediacard.contract.model.AffinityVector
import org.ensodai.avalonmediacard.contract.model.ClickstreamTargetType
import org.ensodai.avalonmediacard.contract.model.DynamicSection
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.SectionType
import org.ensodai.avalonmediacard.contract.plugins.AffinityVectorStore
import org.ensodai.avalonmediacard.contract.plugins.GenreDictionaryProvider
import org.ensodai.avalonmediacard.contract.plugins.RecommendationEngine
import org.ensodai.avalonmediacard.database.UserClickstreamTable
import org.ensodai.avalonmediacard.database.dbQuery
import org.ensodai.avalonmediacard.repository.UserSettingsRepository
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.koin.core.annotation.Single

private const val RECENT_CLICKSTREAM_LIMIT = 10
private const val TOP_GENRE_LIMIT = 3
private const val DEFAULT_GENRE_WEIGHT = 0.5
private const val HERO_SECTION_WEIGHT = 100.0
private const val TOP_GENRE_INITIAL_WEIGHT = 90.0
private const val SECTION_WEIGHT_STEP = 10.0
private const val EXPLORE_SECTION_WEIGHT = 50.0
private const val TAB_CAROUSEL_WEIGHT = 90.0
private const val TAB_EXPLORE_WEIGHT = 80.0

@Single(binds = [DefaultRecommendationEngine::class])
class DefaultRecommendationEngine(
    private val affinityStore: AffinityVectorStore,
    private val genreDictionaryProvider: GenreDictionaryProvider,
    private val userSettingsRepository: UserSettingsRepository
) : RecommendationEngine {

    override suspend fun getAffinityVector(userId: Uuid): AffinityVector {
        affinityStore.getVector(userId)?.let { return it }

        return dbQuery {
            val recentGenres = UserClickstreamTable
                .selectAll()
                .where {
                    (UserClickstreamTable.userId eq userId) and
                        (UserClickstreamTable.targetType eq ClickstreamTargetType.GENRE)
                }
                .orderBy(UserClickstreamTable.createdAt to SortOrder.DESC)
                .limit(RECENT_CLICKSTREAM_LIMIT)
                .mapNotNull { it[UserClickstreamTable.targetId] }
                .distinct()

            AffinityVector(genreWeights = recentGenres.associateWith { DEFAULT_GENRE_WEIGHT })
        }
    }

    override suspend fun generateDashboard(userId: Uuid, language: String): List<DynamicSection> {
        val locale = language.ifBlank { userSettingsRepository.getUserLocale(userId) }
        val isEn = locale.startsWith("en", ignoreCase = true)
        val vector = getAffinityVector(userId)
        val genres = genreDictionaryProvider.getLocalizedGenres(locale)

        val sections = buildList {
            add(
                DynamicSection(
                    id = "DEFAULT_HERO",
                    title = if (isEn) "Popular Now" else "Популярное сейчас",
                    type = SectionType.HERO,
                    targetType = EntityType.MOVIE,
                    weight = HERO_SECTION_WEIGHT,
                    queryParams = mapOf("sort_by" to "popularity.desc")
                )
            )
            addAll(buildGenreDashboardSections(vector, genres, isEn))
            add(
                DynamicSection(
                    id = "EXPLORE_NEW",
                    title = if (isEn) "Time for Discovery" else "Время открытий",
                    type = SectionType.EXPLORATION,
                    targetType = EntityType.MOVIE,
                    weight = EXPLORE_SECTION_WEIGHT,
                    queryParams = mapOf("sort_by" to "vote_average.desc", "vote_count.gte" to "1000")
                )
            )
        }
        return sections.sortedByDescending { it.weight }
    }

    private fun buildGenreDashboardSections(
        vector: AffinityVector,
        genres: Map<String, String>,
        isEn: Boolean
    ): List<DynamicSection> {
        val topGenres = vector.genreWeights.entries.sortedByDescending { it.value }.take(TOP_GENRE_LIMIT)
        return topGenres.mapIndexed { index, (genreId, _) ->
            val genreName = genres[genreId] ?: if (isEn) "Genre $genreId" else "Жанр $genreId"
            val title = if (isEn) "Because you like $genreName" else "Потому что вы любите $genreName"
            DynamicSection(
                id = "GENRE_$genreId",
                title = title,
                type = SectionType.CAROUSEL_POSTERS,
                targetType = EntityType.MOVIE,
                weight = TOP_GENRE_INITIAL_WEIGHT - (index * SECTION_WEIGHT_STEP),
                queryParams = mapOf("with_genres" to genreId, "sort_by" to "popularity.desc")
            )
        }
    }

    override suspend fun generateTab(userId: Uuid, scope: String, language: String): List<DynamicSection> {
        val locale = language.ifBlank { userSettingsRepository.getUserLocale(userId) }
        val isEn = locale.startsWith("en", ignoreCase = true)
        val normalizedScope = scope.lowercase()
        val targetType = if (normalizedScope in setOf("tv_shows", "tvshows", "tv")) {
            EntityType.TV
        } else {
            EntityType.MOVIE
        }

        return listOf(
            DynamicSection(
                id = "DEFAULT_${scope.uppercase()}_HERO",
                title = resolveTabHeroTitle(normalizedScope, isEn),
                type = SectionType.HERO,
                targetType = targetType,
                weight = HERO_SECTION_WEIGHT,
                queryParams = mapOf("sort_by" to "popularity.desc")
            ),
            DynamicSection(
                id = "DEFAULT_${scope.uppercase()}_CAROUSEL",
                title = if (isEn) "Audience Choice" else "Выбор зрителей",
                type = SectionType.CAROUSEL_POSTERS,
                targetType = targetType,
                weight = TAB_CAROUSEL_WEIGHT,
                queryParams = mapOf("sort_by" to "vote_average.desc", "vote_count.gte" to "500")
            ),
            DynamicSection(
                id = "DEFAULT_${scope.uppercase()}_EXPLORE",
                title = if (isEn) "Explore Section" else "Исследовать раздел",
                type = SectionType.EXPLORATION,
                targetType = targetType,
                weight = TAB_EXPLORE_WEIGHT,
                queryParams = mapOf("sort_by" to "popularity.desc")
            )
        )
    }

    private fun resolveTabHeroTitle(normalizedScope: String, isEn: Boolean): String = when (normalizedScope) {
        "movies", "movie" -> pickLocale(isEn, "Popular Movies", "Популярные фильмы")
        "tv_shows", "tvshows", "tv" -> pickLocale(isEn, "Popular TV Shows", "Популярные сериалы")
        "trends", "trend" -> pickLocale(isEn, "Trending This Week", "Тренды недели")
        else -> pickLocale(isEn, "Popular", "Популярное")
    }

    private fun pickLocale(isEn: Boolean, en: String, ru: String): String = if (isEn) en else ru
}
