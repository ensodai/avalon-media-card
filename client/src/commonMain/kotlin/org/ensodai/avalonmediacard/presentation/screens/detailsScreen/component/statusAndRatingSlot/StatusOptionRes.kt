package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component.statusAndRatingSlot

import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.details_status_completed
import avalonmediacard.client.generated.resources.details_status_dropped
import avalonmediacard.client.generated.resources.details_status_planned
import avalonmediacard.client.generated.resources.details_status_watching
import org.ensodai.avalonmediacard.contract.model.MediaStatus
import org.jetbrains.compose.resources.StringResource

data class StatusOptionRes(val status: MediaStatus, val labelRes: StringResource)

val DefaultStatusOptionList = listOf(
    StatusOptionRes(MediaStatus.WATCHING, Res.string.details_status_watching),
    StatusOptionRes(MediaStatus.PLANNED, Res.string.details_status_planned),
    StatusOptionRes(MediaStatus.COMPLETED, Res.string.details_status_completed),
    StatusOptionRes(MediaStatus.DROPPED, Res.string.details_status_dropped)
)
