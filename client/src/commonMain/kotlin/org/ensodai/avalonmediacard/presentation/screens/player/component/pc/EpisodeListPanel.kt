package org.ensodai.avalonmediacard.presentation.screens.player.component.pc

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.player_season_fmt
import kotlinx.coroutines.launch
import org.ensodai.avalonmediacard.contract.plugins.MediaStream
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.interaction.avalonInteractive
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.horizontalScrollWithMouseAndTouch
import org.jetbrains.compose.resources.stringResource

private const val WHEEL_SCROLL_MULTIPLIER = 0.35f

@Composable
fun EpisodeListPanel(
    seasonEpisodes: Map<Int, List<MediaStream>>,
    currentStreamId: String = "",
    currentUrl: String? = null,
    listState: LazyListState = rememberLazyListState(),
    tabState: LazyListState = rememberLazyListState(),
    onEpisodeClick: ((MediaStream) -> Unit)?
) {
    val grouped = remember(seasonEpisodes) { seasonEpisodes.toList().sortedBy { it.first }.toMap() }
    val seasonIndices = remember(grouped) { computeSeasonIndices(grouped) }
    val firstVisibleItemIndex by remember(listState) { derivedStateOf { listState.firstVisibleItemIndex } }
    val activeSeason by remember(firstVisibleItemIndex, seasonIndices) {
        derivedStateOf {
            seasonIndices.entries
                .filter { it.value <= firstVisibleItemIndex }
                .maxByOrNull { it.value }?.key ?: seasonIndices.keys.firstOrNull() ?: 1
        }
    }
    LaunchedEffect(activeSeason) {
        val tabIndex = grouped.keys.toList().indexOf(activeSeason)
        if (tabIndex >= 0) tabState.animateScrollToItem(tabIndex)
    }
    val isMapped = remember(seasonEpisodes) { seasonEpisodes.values.flatten().any { it.isMapped } }

    Column(modifier = Modifier.fillMaxSize()) {
        if (grouped.size > 1) {
            SeasonTabsRow(
                seasons = grouped.keys.toList(),
                activeSeason = activeSeason,
                isMapped = isMapped,
                tabState = tabState,
                onSeasonSelected = { season -> seasonIndices[season]?.let { listState.animateScrollToItem(it) } }
            )
        }
        EpisodeListColumn(grouped, currentStreamId, currentUrl, listState, onEpisodeClick)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EpisodeListColumn(
    grouped: Map<Int, List<MediaStream>>,
    currentStreamId: String,
    currentUrl: String?,
    listState: LazyListState,
    onEpisodeClick: ((MediaStream) -> Unit)?
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp, top = if (grouped.size > 1) 8.dp else 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        grouped.forEach { (season, eps) ->
            stickyHeader { SeasonStickyHeader(season = season) }
            items(eps, key = { it.canonicalId.ifBlank { it.url } }) { episode ->
                val isPlaying = isEpisodeCurrentlyPlaying(episode, currentStreamId, currentUrl)
                Box(modifier = Modifier.padding(horizontal = 24.dp)) {
                    PlayerEpisodeCard(
                        source = episode,
                        isPlaying = isPlaying,
                        onClick = { onEpisodeClick?.invoke(episode) }
                    )
                }
            }
        }
    }
}

@Composable
internal fun EpisodeAutoScrollEffect(
    seasonEpisodes: Map<Int, List<MediaStream>>,
    currentStreamId: String,
    currentUrl: String?,
    currentEpisode: MediaStream?,
    listState: LazyListState,
    isVisible: Boolean
) {
    var lastScrolledEpisodeId by rememberSaveable { mutableStateOf<String?>(null) }
    val grouped = remember(seasonEpisodes) { seasonEpisodes.toList().sortedBy { it.first }.toMap() }

    LaunchedEffect(isVisible, currentStreamId, currentUrl, currentEpisode?.canonicalId, grouped.keys) {
        if (!isVisible || grouped.isEmpty()) return@LaunchedEffect
        val targetEp = resolveAutoScrollEpisode(grouped, currentStreamId, currentUrl, currentEpisode)
            ?: return@LaunchedEffect
        val epId = targetEp.canonicalId.ifBlank {
            "${targetEp.seasonNumber ?: "none"}_${targetEp.episodeNumber ?: "none"}"
        }
        if (lastScrolledEpisodeId == epId) return@LaunchedEffect

        val targetIndex = findEpisodeTargetIndex(grouped, targetEp, currentUrl)
        scrollToEpisodeIfNeeded(listState, targetIndex, isInitialScroll = lastScrolledEpisodeId == null)
        lastScrolledEpisodeId = epId
    }
}

private suspend fun scrollToEpisodeIfNeeded(
    listState: LazyListState,
    targetIndex: Int,
    isInitialScroll: Boolean
) {
    if (targetIndex == -1) return
    if (isInitialScroll) {
        listState.scrollToItem(targetIndex)
    } else if (listState.layoutInfo.visibleItemsInfo.none { it.index == targetIndex }) {
        listState.animateScrollToItem(targetIndex)
    }
}

private fun resolveAutoScrollEpisode(
    grouped: Map<Int, List<MediaStream>>,
    currentStreamId: String,
    currentUrl: String?,
    currentEpisode: MediaStream?
): MediaStream? = currentEpisode ?: grouped.values.flatten().find {
    isEpisodeCurrentlyPlaying(it, currentStreamId, currentUrl)
}

@Composable
private fun SeasonTabsRow(
    seasons: List<Int>,
    activeSeason: Int,
    isMapped: Boolean,
    tabState: LazyListState,
    onSeasonSelected: suspend (Int) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    LazyRow(
        state = tabState,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (isMapped) 16.dp else 24.dp, bottom = 16.dp)
            .horizontalScrollWithMouseAndTouch(tabState, wheelSpeedMultiplier = WHEEL_SCROLL_MULTIPLIER),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 24.dp)
    ) {
        items(seasons, key = { it }) { season ->
            SeasonTabChip(
                season = season,
                isActive = season == activeSeason,
                onClick = { coroutineScope.launch { onSeasonSelected(season) } }
            )
        }
    }
}

@Composable
private fun SeasonTabChip(
    season: Int,
    isActive: Boolean,
    onClick: () -> Unit
) {
    val borderMod = if (isActive) {
        Modifier.border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
    } else {
        Modifier
    }
    Box(
        modifier = Modifier
            .avalonInteractive(
                role = AvalonInteractiveRole.Tab,
                shape = RoundedCornerShape(16.dp),
                onClick = onClick
            )
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Transparent)
            .then(borderMod)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        AvalonText(
            text = stringResource(Res.string.player_season_fmt, season),
            color = if (isActive) Color.White else Color.White.copy(alpha = 0.5f),
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
            fontSize = 15.sp
        )
    }
}

@Composable
private fun SeasonStickyHeader(season: Int) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 12.dp, start = 24.dp, end = 24.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black.copy(alpha = 0.5f))
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            AvalonText(
                text = stringResource(Res.string.player_season_fmt, season),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
    }
}

private fun computeSeasonIndices(grouped: Map<Int, List<MediaStream>>): Map<Int, Int> {
    val indices = mutableMapOf<Int, Int>()
    var currentIndex = 0
    grouped.forEach { (season, eps) ->
        indices[season] = currentIndex
        currentIndex += 1 + eps.size
    }
    return indices
}

private fun findEpisodeTargetIndex(
    grouped: Map<Int, List<MediaStream>>,
    targetEp: MediaStream,
    currentUrl: String?
): Int {
    var currentIndex = 0
    for ((_, eps) in grouped) {
        currentIndex += 1
        val episodeIndex = eps.indexOfFirst { ep -> matchesTargetEpisode(ep, targetEp, currentUrl) }
        if (episodeIndex != -1) return currentIndex + episodeIndex
        currentIndex += eps.size
    }
    return -1
}

private fun matchesTargetEpisode(
    ep: MediaStream,
    targetEp: MediaStream,
    currentUrl: String?
): Boolean {
    val matchesId = ep.canonicalId.isNotBlank() && ep.canonicalId == targetEp.canonicalId
    val matchesNumbers = ep.seasonNumber == targetEp.seasonNumber && ep.episodeNumber == targetEp.episodeNumber
    val matchesUrl = !currentUrl.isNullOrBlank() && ep.url == currentUrl
    return matchesId || matchesNumbers || matchesUrl
}

private fun isEpisodeCurrentlyPlaying(
    episode: MediaStream,
    currentStreamId: String,
    currentUrl: String?
): Boolean = when {
    currentStreamId.isNotBlank() -> episode.canonicalId == currentStreamId
    !currentUrl.isNullOrBlank() -> episode.url == currentUrl
    else -> false
}
