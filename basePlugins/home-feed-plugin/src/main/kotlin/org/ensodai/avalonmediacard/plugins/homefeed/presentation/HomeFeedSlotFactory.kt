package org.ensodai.avalonmediacard.plugins.homefeed.presentation

import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.ClickstreamContext
import org.ensodai.avalonmediacard.contract.model.DynamicSection
import org.ensodai.avalonmediacard.contract.model.SectionType
import org.ensodai.avalonmediacard.contract.model.TitleDisplayMode
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.ScreenSlots
import org.ensodai.avalonmediacard.contract.slot.ActionNavigate
import org.ensodai.avalonmediacard.contract.slot.LayoutNode
import org.ensodai.avalonmediacard.contract.slot.MovieCarouselItem
import org.ensodai.avalonmediacard.contract.slot.ScreenStreamEvent
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.slot.SlotState
import org.ensodai.avalonmediacard.contract.slot.SlotUpdate
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.plugins.homefeed.RetryLoadDynamicSection
import org.ensodai.avalonmediacard.plugins.homefeed.domain.DynamicFeedStateManager
import org.ensodai.avalonmediacard.plugins.homefeed.domain.FeedScopeName
import org.ensodai.avalonmediacard.plugins.homefeed.domain.FeedSectionState
import org.ensodai.avalonmediacard.plugins.homefeed.domain.LanguageCode
import org.ensodai.avalonmediacard.plugins.homefeed.domain.SectionId
import org.ensodai.avalonmediacard.plugins.homefeed.domain.SectionOwner
import org.ensodai.avalonmediacard.plugins.homefeed.domain.resolveDisplaySettings
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.uuid.Uuid

private const val MAX_HERO_ITEMS = 5
private const val INITIAL_PAGE = 1

internal class HomeFeedSlotFactory(
    private val context: PluginContext,
    private val stateManager: DynamicFeedStateManager
) {
    suspend fun buildManifestLayout(userId: Uuid?, scopeName: String): List<LayoutNode> {
        if (userId == null) return emptyList()

        val displaySettings = context.resolveDisplaySettings(userId)
        val tmdbToken = suspendRunCatching { context.integrationManager.getTmdbToken(userId) }.getOrNull()
        return if (tmdbToken == null) {
            listOf(LayoutNode(ONBOARDING_BANNER_NODE_ID, SlotId.Banner))
        } else {
            val dynamicSections = stateManager.getOrGenerateSections(
                userId,
                FeedScopeName(scopeName),
                displaySettings.targetLanguage
            )
            val heroSections = dynamicSections.filter { it.type == SectionType.HERO }
            val otherSections = dynamicSections.filter { it.type != SectionType.HERO }
            buildSectionLayoutNodes(heroSections.isNotEmpty(), otherSections)
        }
    }

    suspend fun buildTabSlots(userId: Uuid?, scopeName: String): ScreenSlots {
        if (userId == null) return ScreenSlots(emptyList(), emptyFlow())

        val displaySettings = context.resolveDisplaySettings(userId)
        val tmdbToken = suspendRunCatching { context.integrationManager.getTmdbToken(userId) }.getOrNull()
        return if (tmdbToken == null) {
            val isFreshServer = suspendRunCatching {
                context.integrationManager.getTmdbToken(null)
            }.getOrNull() == null
            buildOnboardingSlots(isFreshServer)
        } else {
            val sections = stateManager.getOrGenerateSections(
                userId,
                FeedScopeName(scopeName),
                displaySettings.targetLanguage
            )
            val heroSections = sections.filter { it.type == SectionType.HERO }
            val otherSections = sections.filter { it.type != SectionType.HERO }
            val initialLayout = buildSectionLayoutNodes(heroSections.isNotEmpty(), otherSections)
            val stream = buildTabStream(
                userId = userId,
                targetLang = displaySettings.targetLanguage,
                titleMode = displaySettings.titleMode,
                heroSection = heroSections.firstOrNull(),
                otherSections = otherSections
            )
            ScreenSlots(layout = initialLayout, flow = stream)
        }
    }

    private suspend fun buildOnboardingSlots(isFreshServerWithoutToken: Boolean): ScreenSlots {
        val prefix = if (isFreshServerWithoutToken) "onboarding.admin" else "onboarding.user"
        val action = if (isFreshServerWithoutToken) {
            ActionNavigate(Screen.Admin)
        } else {
            ActionNavigate(Screen.Settings)
        }
        val bannerNode = LayoutNode(ONBOARDING_BANNER_NODE_ID, SlotId.Banner)
        val update = SlotUpdate(
            slotId = SlotId.Banner,
            nodeId = ONBOARDING_BANNER_NODE_ID,
            state = SlotState.Content(
                SlotData.Banner(
                    id = ONBOARDING_BANNER_NODE_ID,
                    title = context.i18n.t("$prefix.title"),
                    description = context.i18n.t("$prefix.desc"),
                    iconName = "settings",
                    primaryAction = action,
                    primaryActionLabel = context.i18n.t("$prefix.button")
                )
            )
        )
        return ScreenSlots(
            layout = listOf(bannerNode),
            flow = flowOf(ScreenStreamEvent.Update(update))
        )
    }

    private fun buildTabStream(
        userId: Uuid,
        targetLang: LanguageCode,
        titleMode: TitleDisplayMode,
        heroSection: DynamicSection?,
        otherSections: List<DynamicSection>
    ) = channelFlow {
        val activeCandidates = CopyOnWriteArrayList(otherSections)
        val candidateQueue = CopyOnWriteArrayList<DynamicSection>()

        fun emitCurrentLayout() {
            val nodes = buildSectionLayoutNodes(heroSection != null, activeCandidates.toList())
            launch { send(ScreenStreamEvent.Layout(nodes)) }
        }

        emitCurrentLayout()
        launchHeroSection(heroSection, targetLang, titleMode)

        fun launchCandidate(section: DynamicSection) {
            observeCandidateSection(
                section = section,
                userId = userId,
                targetLang = targetLang,
                titleMode = titleMode,
                onEmpty = {
                    val replacement = replaceCandidate(section.id, activeCandidates, candidateQueue)
                    emitCurrentLayout()
                    if (replacement != null) launchCandidate(replacement)
                }
            )
        }

        activeCandidates.forEach { launchCandidate(it) }
    }

    private fun ProducerScope<ScreenStreamEvent>.launchHeroSection(
        heroSection: DynamicSection?,
        targetLang: LanguageCode,
        titleMode: TitleDisplayMode
    ) {
        if (heroSection == null) {
            launch { send(heroEmptyEvent()) }
            return
        }
        launch {
            val movies = suspendRunCatching {
                stateManager.fetchDynamicMovies(heroSection, INITIAL_PAGE, targetLang)
                    .distinctBy { it.id }
                    .take(MAX_HERO_ITEMS)
            }.onFailure { error ->
                context.logger.warn("Failed to load hero section ${heroSection.id}: ${error.message.orEmpty()}")
            }.getOrDefault(emptyList())

            val event = if (movies.isNotEmpty()) {
                heroContentEvent(heroSection, movies.map { it.toCarouselItem(titleMode) })
            } else {
                heroEmptyEvent()
            }
            send(event)
        }
    }

    private fun ProducerScope<ScreenStreamEvent>.observeCandidateSection(
        section: DynamicSection,
        userId: Uuid,
        targetLang: LanguageCode,
        titleMode: TitleDisplayMode,
        onEmpty: () -> Unit
    ) {
        launch {
            val owner = SectionOwner.Authenticated(userId)
            val sectionId = SectionId(section.id)
            stateManager.registerActiveSection(section, owner, targetLang)
            val stateFlow = stateManager.getDynamicSectionState(sectionId, owner, targetLang)
            val pageFlow = stateManager.getDynamicSectionPage(sectionId, owner, targetLang)

            combine(stateFlow, pageFlow) { state, page ->
                mapSectionStateToUpdate(section, state, page, titleMode, onEmpty)
            }
                .filterNotNull()
                .onStart { stateManager.loadDynamicSectionInitial(section, owner, targetLang) }
                .collect { update -> send(ScreenStreamEvent.Update(update)) }
        }
    }

    private fun mapSectionStateToUpdate(
        section: DynamicSection,
        state: FeedSectionState,
        page: Int,
        titleMode: TitleDisplayMode,
        onEmpty: () -> Unit
    ): SlotUpdate? {
        val slotId = section.toSlotId()
        return when (state) {
            is FeedSectionState.Loading -> SlotUpdate(slotId, section.id, SlotState.Loading())
            is FeedSectionState.Error -> SlotUpdate(
                slotId = slotId,
                nodeId = section.id,
                state = SlotState.Error(state.message.value, retryAction = RetryLoadDynamicSection(section.id))
            )
            is FeedSectionState.Success -> {
                val items = state.movies.map { it.toCarouselItem(titleMode) }
                if (page == INITIAL_PAGE && items.isEmpty()) {
                    onEmpty()
                    null
                } else {
                    SlotUpdate(slotId, section.id, SlotState.Content(buildSectionSlotData(section, items, page)))
                }
            }
        }
    }

    private fun replaceCandidate(
        sectionId: String,
        activeCandidates: CopyOnWriteArrayList<DynamicSection>,
        candidateQueue: CopyOnWriteArrayList<DynamicSection>
    ): DynamicSection? = synchronized(activeCandidates) {
        val index = activeCandidates.indexOfFirst { it.id == sectionId }
        if (index == -1) return null
        activeCandidates.removeAt(index)
        val replacement = candidateQueue.removeFirstOrNull()
        if (replacement != null) {
            activeCandidates.add(index, replacement)
        }
        replacement
    }
}

private fun heroContentEvent(
    heroSection: DynamicSection,
    items: List<MovieCarouselItem>
): ScreenStreamEvent.Update = ScreenStreamEvent.Update(
    SlotUpdate(
        slotId = SlotId.HeroBanner,
        nodeId = HERO_MERGED_NODE_ID,
        state = SlotState.Content(
            SlotData.Hero(
                id = HERO_MERGED_NODE_ID,
                title = heroSection.title,
                subtitle = heroSection.description,
                items = items,
                telemetryContext = ClickstreamContext.CAROUSEL_DISCOVER
            )
        )
    )
)

private fun heroEmptyEvent(): ScreenStreamEvent.Update = ScreenStreamEvent.Update(
    SlotUpdate(SlotId.HeroBanner, HERO_MERGED_NODE_ID, SlotState.Empty)
)
