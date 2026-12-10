package org.ensodai.avalonmediacard.presentation.screens.statsScreen.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.stats_archetype_badge
import avalonmediacard.client.generated.resources.stats_archetype_dopamine_desc
import avalonmediacard.client.generated.resources.stats_archetype_dopamine_subtitle
import avalonmediacard.client.generated.resources.stats_archetype_dopamine_title
import avalonmediacard.client.generated.resources.stats_archetype_empath_desc
import avalonmediacard.client.generated.resources.stats_archetype_empath_subtitle
import avalonmediacard.client.generated.resources.stats_archetype_empath_title
import avalonmediacard.client.generated.resources.stats_archetype_forming_desc
import avalonmediacard.client.generated.resources.stats_archetype_forming_subtitle
import avalonmediacard.client.generated.resources.stats_archetype_forming_title
import avalonmediacard.client.generated.resources.stats_archetype_scifi_desc
import avalonmediacard.client.generated.resources.stats_archetype_scifi_subtitle
import avalonmediacard.client.generated.resources.stats_archetype_scifi_title
import avalonmediacard.client.generated.resources.stats_archetype_share
import avalonmediacard.client.generated.resources.stats_archetype_suspense_desc
import avalonmediacard.client.generated.resources.stats_archetype_suspense_subtitle
import avalonmediacard.client.generated.resources.stats_archetype_suspense_title
import avalonmediacard.client.generated.resources.stats_archetype_voyager_desc
import avalonmediacard.client.generated.resources.stats_archetype_voyager_subtitle
import avalonmediacard.client.generated.resources.stats_archetype_voyager_title
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Share2
import org.ensodai.avalonmediacard.contract.model.ArchetypeDto
import org.ensodai.avalonmediacard.contract.model.ArchetypeType
import org.ensodai.avalonmediacard.designsystem.components.AvalonBentoCard
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

private const val CARD_MIN_HEIGHT_DP = 220
private const val CARD_PADDING_DP = 24
private const val DESC_MAX_WIDTH_DP = 560

@Composable
fun ArchetypeCard(
    archetype: ArchetypeDto?,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    AvalonBentoCard(
        title = stringResource(Res.string.stats_archetype_badge),
        trailingHeader = archetype?.let { { ArchetypeShareButton(onShare = onShare) } },
        modifier = modifier.defaultMinSize(minHeight = CARD_MIN_HEIGHT_DP.dp),
        contentPadding = CARD_PADDING_DP.dp
    ) {
        AvalonText(
            text = archetypeTitle(archetype?.type),
            style = AvalonTheme.typography.kpiTile,
            color = colors.textPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        AvalonSurface(shape = shapes.control, color = colors.bgElevated) {
            AvalonText(
                text = archetypeSubtitle(archetype?.type),
                style = AvalonTheme.typography.metadata,
                color = colors.textSecondary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        AvalonText(
            text = archetypeDescription(archetype?.type),
            style = AvalonTheme.typography.bodySynopsis,
            color = colors.textBody,
            modifier = Modifier.widthIn(max = DESC_MAX_WIDTH_DP.dp)
        )
    }
}

@Composable
private fun ArchetypeShareButton(onShare: () -> Unit) {
    AvalonButton(
        text = stringResource(Res.string.stats_archetype_share),
        onClick = onShare,
        variant = AvalonButtonVariant.Secondary,
        size = AvalonButtonSize.Compact,
        leadingIcon = {
            AvalonIcon(
                imageVector = Lucide.Share2,
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
        }
    )
}

@Composable
private fun archetypeTitle(type: ArchetypeType?): String = when (type) {
    ArchetypeType.SCIFI_VISIONARY -> stringResource(Res.string.stats_archetype_scifi_title)
    ArchetypeType.SUSPENSE_HUNTER -> stringResource(Res.string.stats_archetype_suspense_title)
    ArchetypeType.DEEP_EMPATH -> stringResource(Res.string.stats_archetype_empath_title)
    ArchetypeType.DOPAMINE_SEEKER -> stringResource(Res.string.stats_archetype_dopamine_title)
    ArchetypeType.CURIOUS_VOYAGER -> stringResource(Res.string.stats_archetype_voyager_title)
    null -> stringResource(Res.string.stats_archetype_forming_title)
}

@Composable
private fun archetypeSubtitle(type: ArchetypeType?): String = when (type) {
    ArchetypeType.SCIFI_VISIONARY -> stringResource(Res.string.stats_archetype_scifi_subtitle)
    ArchetypeType.SUSPENSE_HUNTER -> stringResource(Res.string.stats_archetype_suspense_subtitle)
    ArchetypeType.DEEP_EMPATH -> stringResource(Res.string.stats_archetype_empath_subtitle)
    ArchetypeType.DOPAMINE_SEEKER -> stringResource(Res.string.stats_archetype_dopamine_subtitle)
    ArchetypeType.CURIOUS_VOYAGER -> stringResource(Res.string.stats_archetype_voyager_subtitle)
    null -> stringResource(Res.string.stats_archetype_forming_subtitle)
}

@Composable
private fun archetypeDescription(type: ArchetypeType?): String = when (type) {
    ArchetypeType.SCIFI_VISIONARY -> stringResource(Res.string.stats_archetype_scifi_desc)
    ArchetypeType.SUSPENSE_HUNTER -> stringResource(Res.string.stats_archetype_suspense_desc)
    ArchetypeType.DEEP_EMPATH -> stringResource(Res.string.stats_archetype_empath_desc)
    ArchetypeType.DOPAMINE_SEEKER -> stringResource(Res.string.stats_archetype_dopamine_desc)
    ArchetypeType.CURIOUS_VOYAGER -> stringResource(Res.string.stats_archetype_voyager_desc)
    null -> stringResource(Res.string.stats_archetype_forming_desc)
}
