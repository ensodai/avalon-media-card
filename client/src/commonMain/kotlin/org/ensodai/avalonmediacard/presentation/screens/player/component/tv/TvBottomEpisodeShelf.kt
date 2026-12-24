package org.ensodai.avalonmediacard.presentation.screens.player.component.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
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
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.TvHorizontalFocusProvider
import org.jetbrains.compose.resources.stringResource

/**
 * Горизонтальная полка серий под ТВ-таргет (D-Pad навигация).
 * Сквозная прокрутка всех сезонов с автоматической синхронизацией активного сезона.
 */
@Composable
fun TvBottomEpisodeShelf(
    seasonEpisodes: Map<Int, List<MediaStream>>,
    currentStreamId: String = "",
    currentUrl: String? = null,
    currentEpisode: MediaStream? = null,
    onEpisodeClick: ((MediaStream) -> Unit)? = null,
    modifier: Modifier = Modifier,
    upTarget: FocusRequester? = null,
    onFocusChanged: (Boolean) -> Unit = {}
) {
    if (seasonEpisodes.isEmpty()) return

    val grouped = remember(seasonEpisodes) { seasonEpisodes.toList().sortedBy { it.first }.toMap() }
    val episodesListState = rememberLazyListState()
    val tabState = rememberLazyListState()
    val seasonStartIndices = remember(grouped) { computeShelfSeasonIndices(grouped) }
    val activeSeason by rememberActiveShelfSeason(episodesListState, seasonStartIndices)

    LaunchedEffect(activeSeason) {
        val tabIndex = grouped.keys.toList().indexOf(activeSeason)
        if (tabIndex >= 0) tabState.animateScrollToItem(tabIndex)
    }

    TvShelfInitialScrollEffect(grouped, currentStreamId, currentUrl, episodesListState)

    TvShelfBodyContent(
        grouped = grouped,
        activeSeason = activeSeason,
        tabState = tabState,
        seasonStartIndices = seasonStartIndices,
        episodesListState = episodesListState,
        currentStreamId = currentStreamId,
        currentUrl = currentUrl,
        onEpisodeClick = onEpisodeClick,
        upTarget = upTarget,
        onFocusChanged = onFocusChanged,
        modifier = modifier
    )
}

@Composable
private fun rememberActiveShelfSeason(
    episodesListState: LazyListState,
    seasonStartIndices: Map<Int, Int>
): State<Int> {
    val firstVisibleItemIndex by derivedStateOf { episodesListState.firstVisibleItemIndex }
    return remember(firstVisibleItemIndex, seasonStartIndices) {
        derivedStateOf {
            seasonStartIndices.entries
                .filter { it.value <= firstVisibleItemIndex }
                .maxByOrNull { it.value }?.key ?: seasonStartIndices.keys.firstOrNull() ?: 1
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun TvShelfBodyContent(
    grouped: Map<Int, List<MediaStream>>,
    activeSeason: Int,
    tabState: LazyListState,
    seasonStartIndices: Map<Int, Int>,
    episodesListState: LazyListState,
    currentStreamId: String,
    currentUrl: String?,
    onEpisodeClick: ((MediaStream) -> Unit)?,
    upTarget: FocusRequester?,
    onFocusChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(240.dp)
            .onFocusChanged { onFocusChanged(it.hasFocus) }
            .focusProperties { if (upTarget != null) up = upTarget }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.95f))
                .padding(vertical = 8.dp)
        ) {
            if (grouped.size > 1) {
                TvSeasonChipsRow(
                    seasons = grouped.keys.toList(),
                    activeSeason = activeSeason,
                    tabState = tabState,
                    onSeasonSelected = { season ->
                        seasonStartIndices[season]?.let { episodesListState.animateScrollToItem(it) }
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
            TvEpisodeStripRow(grouped, episodesListState, currentStreamId, currentUrl, onEpisodeClick)
        }
    }
}

@Composable
private fun TvShelfInitialScrollEffect(
    grouped: Map<Int, List<MediaStream>>,
    currentStreamId: String,
    currentUrl: String?,
    episodesListState: LazyListState
) {
    var hasInitialScrolled by remember { mutableStateOf(false) }

    LaunchedEffect(grouped, currentStreamId, currentUrl) {
        val hasTargetKey = currentStreamId.isNotBlank() || !currentUrl.isNullOrBlank()
        val canScroll = !hasInitialScrolled && hasTargetKey
        if (!canScroll || grouped.isEmpty()) return@LaunchedEffect

        val targetIndex = findShelfTargetIndex(grouped, currentStreamId, currentUrl)
        if (targetIndex != -1) {
            episodesListState.scrollToItem((targetIndex - 1).coerceAtLeast(0))
            hasInitialScrolled = true
        }
    }
}

@Composable
private fun TvSeasonChipsRow(
    seasons: List<Int>,
    activeSeason: Int,
    tabState: LazyListState,
    onSeasonSelected: suspend (Int) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    TvHorizontalFocusProvider(startPadding = 24.dp) {
        LazyRow(
            state = tabState,
            modifier = Modifier
                .fillMaxWidth()
                .focusGroup(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(seasons, key = { it }) { seasonNum ->
                TvSeasonChip(
                    seasonNum = seasonNum,
                    isSelected = seasonNum == activeSeason,
                    onClick = { coroutineScope.launch { onSeasonSelected(seasonNum) } }
                )
            }
        }
    }
}

@Composable
private fun TvSeasonChip(
    seasonNum: Int,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val primary = AvalonTheme.colors.primary
    val borderColor = if (isSelected) primary else Color.White.copy(alpha = 0.12f)
    val bgColor = if (isSelected) primary.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.08f)
    val textColor = if (isSelected) primary else Color.White.copy(alpha = 0.7f)

    Box(
        modifier = Modifier
            .avalonInteractive(
                role = AvalonInteractiveRole.Tab,
                shape = RoundedCornerShape(14.dp),
                baseBorder = BorderStroke(1.dp, borderColor),
                onClick = onClick
            )
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        AvalonText(
            text = stringResource(Res.string.player_season_fmt, seasonNum),
            color = textColor,
            fontSize = 12.5.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun ColumnScope.TvEpisodeStripRow(
    grouped: Map<Int, List<MediaStream>>,
    episodesListState: LazyListState,
    currentStreamId: String,
    currentUrl: String?,
    onEpisodeClick: ((MediaStream) -> Unit)?
) {
    TvHorizontalFocusProvider(startPadding = 24.dp) {
        LazyRow(
            state = episodesListState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .focusGroup(),
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.Top
        ) {
            grouped.forEach { (seasonNum, eps) ->
                if (grouped.size > 1) {
                    item(key = "season_header_$seasonNum") {
                        SeasonDividerCard(seasonNumber = seasonNum)
                    }
                }
                items(eps, key = { it.canonicalId.ifBlank { it.url } }) { episode ->
                    TvEpisodeCard(
                        episode = episode,
                        isPlaying = isShelfEpisodePlaying(episode, currentStreamId, currentUrl),
                        onClick = { onEpisodeClick?.invoke(episode) }
                    )
                }
            }
        }
    }
}

private fun computeShelfSeasonIndices(grouped: Map<Int, List<MediaStream>>): Map<Int, Int> {
    val indices = mutableMapOf<Int, Int>()
    var currentIndex = 0
    val hasHeaders = grouped.size > 1
    grouped.forEach { (season, eps) ->
        indices[season] = currentIndex
        if (hasHeaders) currentIndex += 1
        currentIndex += eps.size
    }
    return indices
}

private fun findShelfTargetIndex(
    grouped: Map<Int, List<MediaStream>>,
    currentStreamId: String,
    currentUrl: String?
): Int {
    var currentIndex = 0
    val hasHeaders = grouped.size > 1
    for ((_, eps) in grouped) {
        if (hasHeaders) currentIndex += 1
        val epIndex = eps.indexOfFirst { isShelfEpisodePlaying(it, currentStreamId, currentUrl) }
        if (epIndex != -1) return currentIndex + epIndex
        currentIndex += eps.size
    }
    return -1
}

private fun isShelfEpisodePlaying(
    episode: MediaStream,
    currentStreamId: String,
    currentUrl: String?
): Boolean = when {
    currentStreamId.isNotBlank() -> episode.canonicalId == currentStreamId
    !currentUrl.isNullOrBlank() -> episode.url == currentUrl
    else -> false
}
