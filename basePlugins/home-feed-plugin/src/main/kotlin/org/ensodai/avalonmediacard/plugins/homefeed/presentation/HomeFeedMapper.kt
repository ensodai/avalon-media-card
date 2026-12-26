package org.ensodai.avalonmediacard.plugins.homefeed.presentation

import org.ensodai.avalonmediacard.contract.model.ClickstreamContext
import org.ensodai.avalonmediacard.contract.model.DynamicSection
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.model.SectionType
import org.ensodai.avalonmediacard.contract.model.SidebarItem
import org.ensodai.avalonmediacard.contract.model.SidebarItemType
import org.ensodai.avalonmediacard.contract.model.TitleDisplayMode
import org.ensodai.avalonmediacard.contract.model.TmdbMovieDto
import org.ensodai.avalonmediacard.contract.model.TmdbMultiSearchDto
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.slot.LayoutNode
import org.ensodai.avalonmediacard.contract.slot.MovieCarouselItem
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.contract.utils.toProxyImageUrl
import org.ensodai.avalonmediacard.plugins.homefeed.LoadMoreDynamicSection

private const val POSTER_SIZE_CAROUSEL = "w342"
private const val POSTER_SIZE_SEARCH = "w500"
private const val BACKDROP_SIZE = "w1280"
private const val FALLBACK_UNTITLED = "Без названия"
internal const val HERO_MERGED_NODE_ID = "hero_merged"
internal const val ONBOARDING_BANNER_NODE_ID = "onboarding_banner"
internal const val SEARCH_RESULTS_NODE_ID = "search_results"

internal fun TmdbMovieDto.toCarouselItem(
    titleMode: TitleDisplayMode = TitleDisplayMode.LOCALIZED
): MovieCarouselItem {
    val poster = posterPath.toProxyImageUrl(POSTER_SIZE_CAROUSEL)
    val backdrop = backdropPath.toProxyImageUrl(BACKDROP_SIZE)
    val rawTitle = displayTitle(titleMode).ifBlank { title ?: name ?: FALLBACK_UNTITLED }
    val entityType = if (title != null) EntityType.MOVIE else EntityType.TV
    return MovieCarouselItem(
        key = MediaKey(MediaProvider.Tmdb, entityType, id.toString()),
        title = rawTitle,
        posterUrl = poster,
        backdropUrl = backdrop
    )
}

internal fun TmdbMultiSearchDto.toSearchGridItem(
    titleMode: TitleDisplayMode,
    typeBadge: String
): MovieCarouselItem {
    val rawTitle = displayTitle(titleMode).ifBlank { (title ?: name).orEmpty() }
    val entityType = if (mediaType == "tv") EntityType.TV else EntityType.MOVIE
    return MovieCarouselItem(
        key = MediaKey(MediaProvider.Tmdb, entityType, id.toString()),
        title = rawTitle,
        posterUrl = posterPath.toProxyImageUrl(POSTER_SIZE_SEARCH),
        badges = listOf(typeBadge)
    )
}

internal fun DynamicSection.toSlotId(): SlotId = when (type) {
    SectionType.CAROUSEL_BACKDROPS -> SlotId.CarouselBackdrops
    SectionType.EXPLORATION -> SlotId.Exploration
    SectionType.CAROUSEL_POSTERS,
    SectionType.CAROUSEL_AVATARS,
    SectionType.HERO -> SlotId.Carousels
}

internal fun buildSectionLayoutNodes(
    hasHero: Boolean,
    otherSections: List<DynamicSection>
): List<LayoutNode> = buildList {
    if (hasHero) add(LayoutNode(HERO_MERGED_NODE_ID, SlotId.HeroBanner))
    otherSections.forEach { section -> add(LayoutNode(section.id, section.toSlotId())) }
}

internal fun buildSectionSlotData(
    section: DynamicSection,
    items: List<MovieCarouselItem>,
    page: Int
): SlotData {
    val loadMore = if (section.mediaIds.isNotEmpty() || items.isEmpty()) {
        null
    } else {
        LoadMoreDynamicSection(section.id, page + 1)
    }
    val telemetry = ClickstreamContext.CAROUSEL_DISCOVER

    return when (section.type) {
        SectionType.CAROUSEL_BACKDROPS -> SlotData.CarouselBackdrops(
            id = section.id,
            title = section.title,
            items = items,
            loadMoreAction = loadMore,
            titleAction = null,
            telemetryContext = telemetry
        )

        SectionType.EXPLORATION -> SlotData.Exploration(
            id = section.id,
            title = section.title,
            items = items,
            loadMoreAction = loadMore,
            telemetryContext = telemetry
        )

        SectionType.CAROUSEL_POSTERS,
        SectionType.CAROUSEL_AVATARS,
        SectionType.HERO -> SlotData.Carousel(
            id = section.id,
            title = section.title,
            items = items,
            loadMoreAction = loadMore,
            titleAction = null,
            telemetryContext = telemetry
        )
    }
}

internal suspend fun buildHomeSidebarItems(context: PluginContext): List<SidebarItem> {
    val descriptors = listOf(
        Triple("home", "sidebar.home", "home") to Screen.Dashboard,
        Triple("movies", "sidebar.movies", "movie") to Screen.Movies,
        Triple("tv_shows", "sidebar.tv_shows", "tv") to Screen.TvShows,
        Triple("trends", "sidebar.trends", "flame") to Screen.Trends,
        Triple("search", "sidebar.search", "search") to Screen.Search("")
    )
    return descriptors.mapIndexed { order, (meta, screen) ->
        SidebarItem(
            itemId = meta.first,
            title = context.i18n.t(meta.second),
            iconName = meta.third,
            screen = screen,
            type = SidebarItemType.MENU_ITEM,
            group = 0,
            order = order
        )
    }
}
