package org.ensodai.avalonmediacard.presentation.screens.detailsScreen.component

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.ensodai.avalonmediacard.contract.logging.AppLogging
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.LocalDeviceTarget

private val logger = AppLogging.logger("MediaDetailsLayout")

@Composable
fun MediaDetailsLayout(
    backdrop: @Composable () -> Unit,
    poster: @Composable () -> Unit,
    title: @Composable () -> Unit,
    metadata: @Composable () -> Unit,
    criticsRatings: @Composable () -> Unit,
    playButtons: @Composable () -> Unit,
    collectionButtons: @Composable () -> Unit,
    continueWatching: @Composable () -> Unit,
    statusAndRating: @Composable () -> Unit,
    syncStatus: @Composable () -> Unit,
    description: @Composable () -> Unit,
    tvSeasons: @Composable () -> Unit,
    mediaSources: @Composable () -> Unit,
    cast: @Composable () -> Unit,
    carousels: @Composable () -> Unit,
    comments: @Composable () -> Unit,
    otherContent: @Composable ColumnScope.() -> Unit,
    playerSlot: @Composable () -> Unit,
    isPlayerOpen: Boolean = false,
    modifier: Modifier = Modifier
) {
    val deviceTarget = LocalDeviceTarget.current
    logger.d { "[TARGET_LOG] MediaDetailsLayout root entry: isTv=${deviceTarget.isTv}, target=$deviceTarget" }
    val slots = MediaDetailsSlotContent(
        backdrop = backdrop,
        title = title,
        metadata = metadata,
        criticsRatings = criticsRatings,
        playButtons = playButtons,
        collectionButtons = collectionButtons,
        continueWatching = continueWatching,
        statusAndRating = statusAndRating,
        syncStatus = syncStatus,
        description = description,
        tvSeasons = tvSeasons,
        mediaSources = mediaSources,
        cast = cast,
        carousels = carousels,
        comments = comments,
        otherContent = otherContent,
        playerSlot = playerSlot
    )
    if (deviceTarget.isTv || deviceTarget.isTouch) {
        MediaDetailsTvScaffold(slots = slots, isPlayerOpen = isPlayerOpen, modifier = modifier)
    } else {
        MediaDetailsWebScaffold(slots = slots, modifier = modifier)
    }
}

@Composable
fun MediaDetailsLayoutTv(
    backdrop: @Composable () -> Unit,
    poster: @Composable () -> Unit,
    title: @Composable () -> Unit,
    metadata: @Composable () -> Unit,
    criticsRatings: @Composable () -> Unit,
    playButtons: @Composable () -> Unit,
    collectionButtons: @Composable () -> Unit,
    continueWatching: @Composable () -> Unit,
    statusAndRating: @Composable () -> Unit,
    syncStatus: @Composable () -> Unit,
    description: @Composable () -> Unit,
    tvSeasons: @Composable () -> Unit,
    mediaSources: @Composable () -> Unit,
    cast: @Composable () -> Unit,
    carousels: @Composable () -> Unit,
    comments: @Composable () -> Unit,
    otherContent: @Composable ColumnScope.() -> Unit,
    playerSlot: @Composable () -> Unit,
    isPlayerOpen: Boolean = false,
    modifier: Modifier = Modifier
) {
    val slots = MediaDetailsSlotContent(
        backdrop = backdrop,
        title = title,
        metadata = metadata,
        criticsRatings = criticsRatings,
        playButtons = playButtons,
        collectionButtons = collectionButtons,
        continueWatching = continueWatching,
        statusAndRating = statusAndRating,
        syncStatus = syncStatus,
        description = description,
        tvSeasons = tvSeasons,
        mediaSources = mediaSources,
        cast = cast,
        carousels = carousels,
        comments = comments,
        otherContent = otherContent,
        playerSlot = playerSlot
    )
    MediaDetailsTvScaffold(slots = slots, isPlayerOpen = isPlayerOpen, modifier = modifier)
}

@Composable
fun MediaDetailsLayoutWeb(
    backdrop: @Composable () -> Unit,
    poster: @Composable () -> Unit,
    title: @Composable () -> Unit,
    metadata: @Composable () -> Unit,
    criticsRatings: @Composable () -> Unit,
    playButtons: @Composable () -> Unit,
    collectionButtons: @Composable () -> Unit,
    continueWatching: @Composable () -> Unit,
    statusAndRating: @Composable () -> Unit,
    syncStatus: @Composable () -> Unit,
    description: @Composable () -> Unit,
    tvSeasons: @Composable () -> Unit,
    mediaSources: @Composable () -> Unit,
    cast: @Composable () -> Unit,
    carousels: @Composable () -> Unit,
    comments: @Composable () -> Unit,
    otherContent: @Composable ColumnScope.() -> Unit,
    playerSlot: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    logger.d { "[TARGET_LOG] >>> ENTERED MediaDetailsLayoutWeb (Web/PC Target)" }
    val slots = MediaDetailsSlotContent(
        backdrop = backdrop,
        title = title,
        metadata = metadata,
        criticsRatings = criticsRatings,
        playButtons = playButtons,
        collectionButtons = collectionButtons,
        continueWatching = continueWatching,
        statusAndRating = statusAndRating,
        syncStatus = syncStatus,
        description = description,
        tvSeasons = tvSeasons,
        mediaSources = mediaSources,
        cast = cast,
        carousels = carousels,
        comments = comments,
        otherContent = otherContent,
        playerSlot = playerSlot
    )
    MediaDetailsWebScaffold(slots = slots, modifier = modifier)
}
