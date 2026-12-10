package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.tv.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.watch_party_choose_intent_hint
import avalonmediacard.client.generated.resources.watch_party_my_intent_label
import avalonmediacard.client.generated.resources.watch_party_ready_status_not_ready
import org.ensodai.avalonmediacard.contract.model.WatchParticipantIntent
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.commonComponents.tvAndWebHoverEffect
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.intentToEmoji
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.toLabelRes
import org.jetbrains.compose.resources.stringResource

private const val INTENTS_PER_ROW = 3
private const val HEADER_LABEL_ALPHA = 0.6f
private const val NOT_READY_ALPHA = 0.45f
private const val TILE_HOVER_SCALE = 1.05f
private const val SELECTED_BG_ALPHA = 0.25f
private const val UNSELECTED_TEXT_ALPHA = 0.85f

private val TvIntentsOrder = listOf(
    WatchParticipantIntent.WATCHING_ATTENTIVELY,
    WatchParticipantIntent.CHILLING,
    WatchParticipantIntent.AWAY_FOR_SNACKS,
    WatchParticipantIntent.SILENT_NO_PAUSES,
    WatchParticipantIntent.ACTIVE_DISCUSSION,
    WatchParticipantIntent.BACKGROUND_LISTENING
)

@Composable
fun WatchPartyIntentSelectorTv(
    selectedIntent: WatchParticipantIntent?,
    isReady: Boolean,
    onSelectIntent: (WatchParticipantIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IntentSelectorTvHeader(selectedIntent = selectedIntent, isReady = isReady)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TvIntentsOrder.chunked(INTENTS_PER_ROW).forEach { rowIntents ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowIntents.forEach { intent ->
                        IntentOptionTileTv(
                            intent = intent,
                            isSelected = isReady && selectedIntent == intent,
                            onClick = { onSelectIntent(intent) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IntentSelectorTvHeader(
    selectedIntent: WatchParticipantIntent?,
    isReady: Boolean
) {
    val hasActiveIntent = isReady && selectedIntent != null
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = stringResource(
                if (hasActiveIntent) Res.string.watch_party_my_intent_label
                else Res.string.watch_party_choose_intent_hint
            ),
            style = AvalonTheme.typography.metadata,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = HEADER_LABEL_ALPHA)
        )
        if (hasActiveIntent) {
            AvalonText(
                text = stringResource(selectedIntent.toLabelRes()),
                style = AvalonTheme.typography.uiLabel,
                fontWeight = FontWeight.SemiBold,
                color = AvalonTheme.colors.statusLive
            )
        } else {
            AvalonText(
                text = stringResource(Res.string.watch_party_ready_status_not_ready),
                style = AvalonTheme.typography.metadata,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = NOT_READY_ALPHA)
            )
        }
    }
}

@Composable
private fun IntentOptionTileTv(
    intent: WatchParticipantIntent,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val intentShape = AvalonTheme.shapes.control
    val accentColor = AvalonTheme.colors.accentPrimary
    val defaultBorderWidth = if (isSelected) {
        AvalonTheme.elevation.focusBorderWidth
    } else {
        AvalonTheme.elevation.borderWidth
    }
    val defaultBorderColor = if (isSelected) accentColor else AvalonTheme.colors.borderSubtle
    val bgColor = if (isSelected) accentColor.copy(alpha = SELECTED_BG_ALPHA) else AvalonTheme.colors.bgElevated

    Box(
        modifier = modifier
            .height(52.dp)
            .tvAndWebHoverEffect(
                scaleTarget = TILE_HOVER_SCALE,
                shape = intentShape,
                activeBorderWidth = AvalonTheme.elevation.focusBorderWidth,
                activeBorderColor = AvalonTheme.colors.borderFocus,
                defaultBorderWidth = defaultBorderWidth,
                defaultBorderColor = defaultBorderColor,
                onClick = onClick
            )
            .background(bgColor, intentShape)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        IntentOptionContent(intent = intent, isSelected = isSelected)
    }
}

@Composable
private fun IntentOptionContent(intent: WatchParticipantIntent, isSelected: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        AvalonText(text = intentToEmoji(intent), style = AvalonTheme.typography.cardTitle)
        Spacer(modifier = Modifier.width(8.dp))
        AvalonText(
            text = stringResource(intent.toLabelRes()),
            style = AvalonTheme.typography.metadata,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) Color.White else Color.White.copy(alpha = UNSELECTED_TEXT_ALPHA),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

