package org.ensodai.avalonmediacard.presentation.screens.demoScreen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.ensodai.avalonmediacard.contract.model.ClickstreamContext
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.slot.Action
import org.ensodai.avalonmediacard.contract.slot.MovieCarouselItem
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.presentation.core.SlotUiState
import org.ensodai.avalonmediacard.presentation.screens.dashboardScreen.DashboardContent
import org.ensodai.avalonmediacard.presentation.screens.dashboardScreen.viewState.DashboardViewState
import org.ensodai.avalonmediacard.presentation.screens.dashboardScreen.viewState.FeedItem

private const val TMDB_POSTER_BASE = "https://image.tmdb.org/t/p/w500/"
private const val TMDB_BACKDROP_BASE = "https://image.tmdb.org/t/p/w1280/"

@Composable
fun DemoScreen(
    title: String = "Home",
    onAction: (Action) -> Unit = {}
) {
    val state = remember { createDemoViewState() }

    DashboardContent(
        title = title,
        state = state,
        onAction = onAction
    )
}

private fun demoMovie(
    id: String,
    title: String,
    poster: String,
    backdrop: String,
    badges: List<String>,
    type: EntityType = EntityType.MOVIE
) = MovieCarouselItem(
    key = MediaKey(MediaProvider.Tmdb, type, id),
    title = title,
    posterUrl = "$TMDB_POSTER_BASE$poster",
    backdropUrl = "$TMDB_BACKDROP_BASE$backdrop",
    badges = badges
)

private fun createDemoViewState(): DashboardViewState {
    val heroItems = createHeroDemoItems()
    val backdropItems = createBackdropDemoItems()
    val posterItems = createPosterDemoItems()
    val extraItems = createExtraDemoItems()
    val exploreItems = extraItems + heroItems.take(2) + heroItems.drop(3).take(1) + backdropItems[2]
    val sciFiItems = listOf(
        heroItems[4], extraItems[1], backdropItems[3], posterItems[4], heroItems[3], backdropItems[1]
    )

    return DashboardViewState(
        feedItems = listOf(
            buildHeroSlot(heroItems),
            buildBackdropsSlot(backdropItems),
            buildCarouselFeedItem("demo_posters_carousel", "demo_posters", "Popular Animated Shorts", posterItems),
            buildExplorationSlot(exploreItems),
            buildCarouselFeedItem("demo_scifi_carousel", "demo_scifi", "Sci-Fi & Cyberpunk Adventures", sciFiItems)
        )
    )
}

private fun createHeroDemoItems(): List<MovieCarouselItem> = listOf(
    demoMovie("45745", "Sintel", "2hwMOwcyyYWlHBldhonipg09kRm.jpg", "msqeiEyIRpPAtrCeRGFNZQ9tkJL.jpg",
        listOf("★ 7.5", "4K", "Fantasy")),
    demoMovie("593048", "Spring", "g5dSJtpoXYCSVx70srSAc3wqNFc.jpg", "lL04DVOu1b64Xoj1EuWHZdtcfaZ.jpg",
        listOf("★ 7.9", "UHD", "Masterpiece")),
    demoMovie("891761", "Sprite Fright", "AjWJQOogG4Irpff6K49tzrUTb1s.jpg", "aCMT1okuiKFnyKHdCOez66rJKyT.jpg",
        listOf("★ 7.6", "Comedy", "Horror")),
    demoMovie("1062079", "Charge", "nei66j5yYOsXzX71BUSnzv9kFlZ.jpg", "hwvuivrtKFA4tPkW81txs7oKJOx.jpg",
        listOf("★ 7.2", "Cyberpunk", "Action")),
    demoMovie("133701", "Tears of Steel", "8qy3jRmaHR7f8VZh3iXCqCWfFsH.jpg", "fOy6SL5Zs2PFcNXwqEPIDPrLB1q.jpg",
        listOf("★ 6.5", "Sci-Fi", "VFX"))
)

private fun createBackdropDemoItems(): List<MovieCarouselItem> = listOf(
    demoMovie("10378", "Big Buck Bunny", "i9jJzvoXET4D9pOkoEwncSdNNER.jpg", "xtdybjRRZ15mCrPOvEld305myys.jpg",
        listOf("★ 7.0", "Animation", "Classic")),
    demoMovie("358332", "Cosmos Laundromat", "5ZXi0oitpEgAdoJglFTc5SZF9nt.jpg", "f2wABsgj2lIR2dkDEfBZX8p4Iyk.jpg",
        listOf("★ 7.3", "Sci-Fi", "UHD")),
    demoMovie("1177628", "Wing It!", "kVRGAgqUC2u75pLsXgDj14tOsRJ.jpg", "o2G1kW9pCcRo7NmiZhJBm5LcVpH.jpg",
        listOf("★ 7.8", "Blender 2023", "Comedy")),
    demoMovie("9761", "Elephants Dream", "9zROtU9TkpZQrOuEaMAp68FOWLK.jpg", "9bJDwuhza19HQcYA99FeslLYmUm.jpg",
        listOf("★ 6.8", "Sci-Fi", "Original")),
    demoMovie("457784", "Agent 327: Operation Barbershop", "tSIMZK9XZSIb1dL3iQeTESEZvHw.jpg",
        "aupI9kV5CawUp02XWnI2l7Ym9SH.jpg", listOf("★ 7.7", "Action", "Spy")),
    demoMovie("303438", "Monkaa", "cPd2cekKSZMGHDomFrh7YKpdLv1.jpg", "cPd2cekKSZMGHDomFrh7YKpdLv1.jpg",
        listOf("★ 6.6", "Action", "Open"))
)

private fun createPosterDemoItems(): List<MovieCarouselItem> = listOf(
    demoMovie("615324", "HERO", "udWCrPAYCzZh6rp48dGr90ohJ2v.jpg", "7poXZZ6JZA0AN9nhXvt8JbzlX7T.jpg",
        listOf("★ 7.0", "2D/3D Anime")),
    demoMovie("717986", "Coffee Run", "tFaE5KZOzTTTaNAEDD8CY1ZBjei.jpg", "pUHJzzq6fUowt8NrfDL5JAfjbqR.jpg",
        listOf("★ 7.1", "Drama")),
    demoMovie("406956", "Caminandes: Llamigos", "753kJbZ5iS7DUomTKX9qF5Cs5NY.jpg",
        "tIX2BIhkhoFq1iwtHYzTSbHbe82.jpg", listOf("★ 7.4", "Animation")),
    demoMovie("420577", "Glass Half", "hrAEYBMb6vitzXMvBC7RKj3ZyWt.jpg", "AlqiewYiIpnoR4yqeo17y1SBf6S.jpg",
        listOf("★ 6.9", "Comedy")),
    demoMovie("1687677", "Singularity", "tsTGGB6NGVzHMuNXEV328jU0Eyx.jpg", "kO1leUeopPmJRTeRxThR0eo15GE.jpg",
        listOf("★ 6.7", "Sci-Fi")),
    demoMovie("253777", "Caminandes: Llama Drama", "66VPke0YSiyfe97aobbcZ55ts56.jpg",
        "mjkoC8Vo7fSHuqrbVQdI6cNwKA2.jpg", listOf("★ 7.2", "Slapstick"))
)

private fun createExtraDemoItems(): List<MovieCarouselItem> = listOf(
    demoMovie("498482", "The Daily Dweebs", "jTTm5zgJRPYSKD2aEp6F7bVI7b.jpg", "sed3rYCcwlEW6llZWw8xLgfmFnx.jpg",
        listOf("★ 7.1", "Retro 1950s")),
    demoMovie("33050", "Pioneer One", "p53wbsukyhJ8TieisoeU1zZr9iA.jpg", "aMUc1h3nXYZnou7P9HRdJgW2zw2.jpg",
        listOf("★ 7.3", "TV Series", "Sci-Fi"), EntityType.TV)
)

private fun buildHeroSlot(items: List<MovieCarouselItem>) = FeedItem.HeroBanner(
    nodeId = "demo_hero_banner",
    state = SlotUiState(
        isLoading = false,
        data = SlotData.Hero(
            id = "demo_hero",
            title = "Featured Cinema",
            subtitle = "Masterpieces of open-source filmmaking by Blender Studio & " +
                "independent creators in 4K Ultra HD",
            items = items,
            telemetryContext = ClickstreamContext.HOME_PAGE
        )
    )
)

private fun buildBackdropsSlot(items: List<MovieCarouselItem>) = FeedItem.Backdrops(
    nodeId = "demo_backdrops_carousel",
    state = SlotUiState(
        isLoading = false,
        data = SlotData.CarouselBackdrops(
            id = "demo_backdrops",
            title = "Widescreen Originals (16:9)",
            items = items,
            telemetryContext = ClickstreamContext.CAROUSEL_DISCOVER
        )
    )
)

private fun buildCarouselFeedItem(
    nodeId: String,
    slotId: String,
    title: String,
    items: List<MovieCarouselItem>
) = FeedItem.Carousel(
    nodeId = nodeId,
    state = SlotUiState(
        isLoading = false,
        data = SlotData.Carousel(
            id = slotId,
            title = title,
            items = items,
            telemetryContext = ClickstreamContext.CAROUSEL_DISCOVER
        )
    )
)

private fun buildExplorationSlot(items: List<MovieCarouselItem>) = FeedItem.Exploration(
    nodeId = "demo_exploration",
    state = SlotUiState(
        isLoading = false,
        data = SlotData.Exploration(
            id = "demo_explore",
            title = "Collections & Open Universes",
            items = items,
            telemetryContext = ClickstreamContext.CAROUSEL_DISCOVER
        )
    )
)
