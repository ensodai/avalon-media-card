package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.lobby

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.watch_party_choose_intent_hint
import avalonmediacard.client.generated.resources.watch_party_my_intent_label
import avalonmediacard.client.generated.resources.watch_party_ready_status_not_ready
import com.composables.icons.lucide.Coffee
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.Headphones
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MessageSquare
import com.composables.icons.lucide.Tv
import com.composables.icons.lucide.VolumeX
import org.ensodai.avalonmediacard.contract.model.WatchParticipantIntent
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonIconButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.toLabelRes
import org.jetbrains.compose.resources.stringResource

private val WebIntentsOrder = listOf(
    WatchParticipantIntent.WATCHING_ATTENTIVELY,
    WatchParticipantIntent.CHILLING,
    WatchParticipantIntent.AWAY_FOR_SNACKS,
    WatchParticipantIntent.SILENT_NO_PAUSES,
    WatchParticipantIntent.ACTIVE_DISCUSSION,
    WatchParticipantIntent.BACKGROUND_LISTENING
)

private fun intentToIcon(intent: WatchParticipantIntent): ImageVector = when (intent) {
    WatchParticipantIntent.WATCHING_ATTENTIVELY -> Lucide.Eye
    WatchParticipantIntent.CHILLING -> Lucide.Tv
    WatchParticipantIntent.AWAY_FOR_SNACKS -> Lucide.Coffee
    WatchParticipantIntent.SILENT_NO_PAUSES -> Lucide.VolumeX
    WatchParticipantIntent.ACTIVE_DISCUSSION -> Lucide.MessageSquare
    WatchParticipantIntent.BACKGROUND_LISTENING -> Lucide.Headphones
}

@Composable
fun WatchPartyIntentSelector(
    selectedIntent: WatchParticipantIntent?,
    isReady: Boolean,
    onSelectIntent: (WatchParticipantIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        IntentSelectorHeader(selectedIntent = selectedIntent, isReady = isReady)
        IntentSelectorButtonsRow(
            selectedIntent = selectedIntent,
            isReady = isReady,
            onSelectIntent = onSelectIntent
        )
    }
}

@Composable
private fun IntentSelectorHeader(selectedIntent: WatchParticipantIntent?, isReady: Boolean) {
    val colors = AvalonTheme.colors
    val typography = AvalonTheme.typography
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
            style = typography.microCaption,
            color = colors.textSecondary
        )
        if (hasActiveIntent) {
            AvalonText(
                text = stringResource(selectedIntent.toLabelRes()),
                style = typography.metadata,
                fontWeight = FontWeight.SemiBold,
                color = colors.statusLive
            )
        } else {
            AvalonText(
                text = stringResource(Res.string.watch_party_ready_status_not_ready),
                style = typography.metadata,
                color = colors.textMuted
            )
        }
    }
}

@Composable
private fun IntentSelectorButtonsRow(
    selectedIntent: WatchParticipantIntent?,
    isReady: Boolean,
    onSelectIntent: (WatchParticipantIntent) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WebIntentsOrder.forEach { intent ->
            val isSelected = isReady && selectedIntent == intent
            AvalonIconButton(
                onClick = { onSelectIntent(intent) },
                contentDescription = stringResource(intent.toLabelRes()),
                variant = if (isSelected) AvalonButtonVariant.Primary else AvalonButtonVariant.Secondary,
                size = AvalonButtonSize.Standard,
                modifier = Modifier.weight(1f)
            ) {
                AvalonText(text = "", modifier = Modifier.size(0.dp))
                AvalonIcon(
                    imageVector = intentToIcon(intent),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

