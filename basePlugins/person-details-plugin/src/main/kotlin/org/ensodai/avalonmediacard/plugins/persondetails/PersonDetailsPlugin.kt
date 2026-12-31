package org.ensodai.avalonmediacard.plugins.persondetails

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.common.suspendRunCatching
import org.ensodai.avalonmediacard.contract.model.ClickstreamContext
import org.ensodai.avalonmediacard.contract.model.EntityType
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaProvider
import org.ensodai.avalonmediacard.contract.model.FilmographyCredit
import org.ensodai.avalonmediacard.contract.model.PersonMetadata
import org.ensodai.avalonmediacard.contract.plugins.AvalonPlugin
import org.ensodai.avalonmediacard.contract.plugins.PluginContext
import org.ensodai.avalonmediacard.contract.plugins.ScreenSlots
import org.ensodai.avalonmediacard.contract.slot.LayoutNode
import org.ensodai.avalonmediacard.contract.slot.MovieCarouselItem
import org.ensodai.avalonmediacard.contract.slot.ScreenStreamEvent
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.slot.SlotState
import org.ensodai.avalonmediacard.contract.slot.SlotUpdate
import org.ensodai.avalonmediacard.contract.ui.navigation.Screen
import org.ensodai.avalonmediacard.plugins.persondetails.domain.GetPersonDetailsUseCase
import org.ensodai.avalonmediacard.plugins.persondetails.domain.PersonDetailsErrorMessage
import org.ensodai.avalonmediacard.plugins.persondetails.domain.PersonDetailsRepositoryImpl
import org.ensodai.avalonmediacard.plugins.persondetails.domain.PersonDetailsState

class PersonDetailsPlugin : AvalonPlugin {
    override val id: String = "org.ensodai.persondetails"
    override val name: String = "Детали Персоны и Фильмография"
    override val version: String = "1.2.4"
    override val author: String = "Avalon Media Card"

    private val personDetailsStatesMap = ConcurrentHashMap<MediaKey, MutableStateFlow<PersonDetailsState>>()

    private fun getPersonDetailsState(key: MediaKey): MutableStateFlow<PersonDetailsState> =
        personDetailsStatesMap.getOrPut(key) { MutableStateFlow(PersonDetailsState.Loading) }

    override fun onInitialize(context: PluginContext) {
        val repository = PersonDetailsRepositoryImpl(context)
        val getPersonDetailsUseCase = GetPersonDetailsUseCase(repository)

        val personLayout = listOf(
            LayoutNode(id, SlotId.PersonHeader),
            LayoutNode(id, SlotId.PersonBio),
            LayoutNode(id, SlotId.PersonCredits)
        )
        val personSlotIds = listOf(SlotId.PersonHeader, SlotId.PersonBio, SlotId.PersonCredits)
        context.slots.declare<Screen.Person>(personSlotIds) { personLayout }

        context.slots.onScreen<Screen.Person> { screen, _ ->
            val key = screen.key
            val stateFlow = getPersonDetailsState(key)
            val headerFlow = buildHeaderFlow(key, stateFlow, getPersonDetailsUseCase, context)
            val bioFlow = buildBioFlow(stateFlow)
            val creditsFlow = buildCreditsFlow(key, stateFlow, context)

            ScreenSlots(
                layout = personLayout,
                flow = merge(headerFlow, bioFlow, creditsFlow)
                    .map { ScreenStreamEvent.Update(it) }
            )
        }
    }

    private fun buildHeaderFlow(
        key: MediaKey,
        stateFlow: MutableStateFlow<PersonDetailsState>,
        useCase: GetPersonDetailsUseCase,
        context: PluginContext
    ): Flow<SlotUpdate> = stateFlow
        .map { state ->
            when (state) {
                is PersonDetailsState.Content -> buildHeaderContentUpdate(state.metadata, context)
                is PersonDetailsState.Loading,
                is PersonDetailsState.Error -> SlotUpdate(
                    slotId = SlotId.PersonHeader,
                    nodeId = id,
                    state = SlotState.Loading()
                )
            }
        }
        .onStart { loadPersonDetails(key, useCase, context) }

    private suspend fun buildHeaderContentUpdate(
        meta: PersonMetadata,
        context: PluginContext
    ): SlotUpdate {
        val bornStr = meta.birthday?.let { context.i18n.t("person.born_fmt", it) }
        val taglineText = buildString {
            if (bornStr != null) append("$bornStr ")
            meta.placeOfBirth?.let { place -> append("($place)") }
        }.takeIf { it.isNotBlank() }

        return SlotUpdate(
            slotId = SlotId.PersonHeader,
            nodeId = id,
            state = SlotState.Content(
                SlotData.Header(
                    title = meta.name,
                    subtitle = meta.knownForDepartment,
                    tagline = taglineText,
                    posterUrl = meta.profileUrl
                )
            )
        )
    }

    private fun buildBioFlow(stateFlow: MutableStateFlow<PersonDetailsState>): Flow<SlotUpdate> =
        stateFlow.map { state ->
            val slotState = when (state) {
                is PersonDetailsState.Loading -> SlotState.Loading()
                is PersonDetailsState.Error -> SlotState.Empty
                is PersonDetailsState.Content -> state.metadata.biography
                    .orEmpty()
                    .takeIf { it.isNotBlank() }
                    ?.let { SlotState.Content(SlotData.Text(it)) }
                    ?: SlotState.Empty
            }
            SlotUpdate(
                slotId = SlotId.PersonBio,
                nodeId = id,
                state = slotState
            )
        }

    private fun buildCreditsFlow(
        key: MediaKey,
        stateFlow: MutableStateFlow<PersonDetailsState>,
        context: PluginContext
    ): Flow<SlotUpdate> = stateFlow.map { state ->
        val slotState = when (state) {
            is PersonDetailsState.Loading -> SlotState.Loading()
            is PersonDetailsState.Error -> SlotState.Empty
            is PersonDetailsState.Content -> buildCreditsSlotState(key, state.metadata.filmography, context)
        }
        SlotUpdate(
            slotId = SlotId.PersonCredits,
            nodeId = id,
            state = slotState
        )
    }

    private suspend fun buildCreditsSlotState(
        key: MediaKey,
        filmography: List<FilmographyCredit>,
        context: PluginContext
    ): SlotState {
        if (filmography.isEmpty()) return SlotState.Empty
        val items = filmography.map { credit ->
            val type = if (credit.mediaType == "tv") EntityType.TV else EntityType.MOVIE
            val itemKey = MediaKey(MediaProvider.Tmdb, type, credit.mediaId)
            MovieCarouselItem(
                key = itemKey,
                title = credit.title,
                posterUrl = credit.posterUrl
            )
        }
        return SlotState.Content(
            SlotData.Carousel(
                id = "credits_${key.id}",
                title = context.i18n.t("person.filmography"),
                items = items,
                telemetryContext = ClickstreamContext.CAROUSEL_PERSON
            )
        )
    }

    private fun loadPersonDetails(key: MediaKey, useCase: GetPersonDetailsUseCase, context: PluginContext) {
        val flow = personDetailsStatesMap.getOrPut(key) { MutableStateFlow(PersonDetailsState.Loading) }
        if (flow.value is PersonDetailsState.Content) return

        flow.value = PersonDetailsState.Loading

        context.scope.launch {
            suspendRunCatching { useCase(key) }
                .onSuccess { metadata ->
                    flow.value = PersonDetailsState.Content(metadata = metadata)
                }
                .onFailure { error ->
                    val message = error.message ?: "Ошибка получения деталей персоны"
                    flow.value = PersonDetailsState.Error(PersonDetailsErrorMessage(message))
                }
        }
    }
}
