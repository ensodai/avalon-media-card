package org.ensodai.avalonmediacard.plugins.mediadetails.useractions

import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import org.ensodai.avalonmediacard.contract.i18n.PluginI18n
import org.ensodai.avalonmediacard.contract.model.MediaKey
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.ensodai.avalonmediacard.contract.slot.ButtonItem
import org.ensodai.avalonmediacard.contract.slot.CreateCustomListCommand
import org.ensodai.avalonmediacard.contract.slot.CustomListItem
import org.ensodai.avalonmediacard.contract.slot.IconType
import org.ensodai.avalonmediacard.contract.slot.SetRatingCommand
import org.ensodai.avalonmediacard.contract.slot.SetStatusCommand
import org.ensodai.avalonmediacard.contract.slot.SlotData
import org.ensodai.avalonmediacard.contract.slot.SlotId
import org.ensodai.avalonmediacard.contract.slot.SlotState
import org.ensodai.avalonmediacard.contract.slot.SlotUpdate
import org.ensodai.avalonmediacard.contract.slot.ToggleCollectionCommand
import org.ensodai.avalonmediacard.contract.slot.ToggleCustomListCommand

private const val MAX_USER_RATING = 10

class UserActionsSlotFactory(
    private val pluginId: String,
    private val stateManager: UserActionsStateManager,
    private val i18n: PluginI18n
) {
    fun buildCollectionButtonsFlow(key: MediaKey, userId: Uuid): Flow<SlotUpdate> =
        stateManager.getStateFlow(userId, key)
            .map { state -> mapCollectionButtonsSlotUpdate(key, state) }
            .onStart { stateManager.loadInitial(userId, key) }

    private suspend fun mapCollectionButtonsSlotUpdate(key: MediaKey, state: UserMediaState): SlotUpdate {
        val inCollection = state.item?.inCollection == true
        val collectionIcon = if (inCollection) IconType.HEART_FILLED else IconType.HEART
        val collectionLabel = if (inCollection) {
            i18n.t("details.in_collection")
        } else {
            i18n.t("details.add_to_collection")
        }
        val customLists = state.customLists.map { list ->
            CustomListItem(
                id = list.id,
                name = list.name,
                isAdded = list.isAdded,
                toggleAction = ToggleCustomListCommand(key, list.id),
                iconName = list.iconName
            )
        }
        val buttons = listOf(
            ButtonItem(
                label = collectionLabel,
                icon = collectionIcon,
                action = ToggleCollectionCommand(key, !inCollection)
            ),
            ButtonItem(
                label = i18n.t("details.add_to_list"),
                icon = IconType.PLUS,
                action = null,
                customLists = customLists,
                createListActionTemplate = CreateCustomListCommand(key, "")
            )
        )
        return SlotUpdate(
            slotId = SlotId.CollectionButtons,
            nodeId = pluginId,
            state = if (state.isLoading) SlotState.Loading() else SlotState.Content(SlotData.ButtonGroup(buttons))
        )
    }

    fun buildUserActionsFlow(key: MediaKey, userId: Uuid): Flow<SlotUpdate> =
        stateManager.getStateFlow(userId, key)
            .map { state ->
                val rating = state.item?.userRating ?: 0
                val status = state.item?.status ?: MediaStatus.NONE
                val actionsData = SlotData.UserActions(
                    mediaKey = key,
                    currentStatus = status,
                    currentRating = rating,
                    maxRating = MAX_USER_RATING,
                    statusOptions = MediaStatus.entries.associateWith { SetStatusCommand(key, it) },
                    ratingOptions = (1..MAX_USER_RATING).associateWith { SetRatingCommand(key, it) }
                )
                SlotUpdate(
                    slotId = SlotId.UserActions,
                    nodeId = pluginId,
                    state = if (state.isLoading) {
                        SlotState.Loading()
                    } else {
                        SlotState.Content(actionsData)
                    }
                )
            }
}
