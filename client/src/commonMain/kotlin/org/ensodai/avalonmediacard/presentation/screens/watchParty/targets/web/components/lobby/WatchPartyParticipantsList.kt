package org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.lobby

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.watch_party_participants_label
import org.ensodai.avalonmediacard.contract.model.WatchRoomParticipantDto
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.screens.watchParty.targets.web.components.WatchPartyParticipantItem
import org.jetbrains.compose.resources.stringResource

@Composable
fun WatchPartyParticipantsList(
    participants: List<WatchRoomParticipantDto>,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AvalonText(
            text = stringResource(Res.string.watch_party_participants_label, participants.size),
            style = AvalonTheme.typography.microCaption,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.5f)
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 210.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(participants, key = { it.userId.toString() }) { p ->
                WatchPartyParticipantItem(participant = p)
            }
        }
    }
}
