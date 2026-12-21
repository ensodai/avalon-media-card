package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_archive_empty
import avalonmediacard.client.generated.resources.ai_recommendations_new_run_collapsed
import avalonmediacard.client.generated.resources.ai_recommendations_session_list_meta_fmt
import avalonmediacard.client.generated.resources.ai_recommendations_status_running
import avalonmediacard.client.generated.resources.ai_recommendations_title
import avalonmediacard.client.generated.resources.ai_recommendations_unfinished_label
import avalonmediacard.client.generated.resources.nav_settings
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.Sparkles
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSessionDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSessionStatus
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonCircularProgressIndicator
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonIconButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.jetbrains.compose.resources.stringResource

private const val MINI_FAN_POSTER_WIDTH_DP = 20
private const val MINI_FAN_COUNT = 3
private const val POSTER_ASPECT = 2f / 3f
private const val MS_PER_DAY = 86_400_000L
private const val MS_PER_HOUR = 3_600_000L
private const val MS_PER_MINUTE = 60_000L
private const val MINUTES_PER_HOUR = 60L
private const val HOURS_PER_DAY = 24L
private const val EPOCH_DAYS_SHIFT = 719_468L
private const val ERA_DAYS = 146_097L
private const val ERA_YEARS = 400L
private const val YEAR_OFFSET_MARCH = 2
private const val MONTHS_IN_YEAR = 12
private const val TWO_DIGIT_THRESHOLD = 10

@Composable
internal fun AiSessionsSidebarColumn(
    sessions: List<AiRecommendationSessionDto>,
    selectedSessionId: String?,
    isNewPickMode: Boolean,
    isRunning: Boolean,
    hasEffectiveKey: Boolean,
    onNewPick: () -> Unit,
    onSelectSession: (String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    Column(
        modifier = modifier.fillMaxHeight().background(colors.bgCanvas).padding(horizontal = 14.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SidebarHeader(hasEffectiveKey = hasEffectiveKey, onOpenSettings = onOpenSettings)
        AvalonButton(
            text = stringResource(Res.string.ai_recommendations_new_run_collapsed),
            onClick = onNewPick,
            variant = if (isNewPickMode) AvalonButtonVariant.Primary else AvalonButtonVariant.Secondary,
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = { AvalonIcon(Lucide.Plus, null, modifier = Modifier.size(16.dp)) }
        )
        if (isRunning) RunningSessionSidebarRow()
        if (sessions.isEmpty() && !isRunning) {
            AvalonText(
                text = stringResource(Res.string.ai_recommendations_archive_empty),
                style = AvalonTheme.typography.metadata,
                color = colors.textMuted,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(items = sessions, key = { it.id }) { session ->
                    SidebarSessionRow(session, !isNewPickMode && session.id == selectedSessionId) {
                        onSelectSession(session.id)
                    }
                }
            }
        }
    }
}

@Composable
private fun SidebarHeader(hasEffectiveKey: Boolean, onOpenSettings: () -> Unit) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            AvalonIcon(Lucide.Sparkles, null, modifier = Modifier.size(18.dp), tint = colors.textSecondary)
            AvalonText(
                text = stringResource(Res.string.ai_recommendations_title),
                style = AvalonTheme.typography.sectionTitle,
                color = colors.textPrimary
            )
        }
        Box {
            AvalonIconButton(
                onClick = onOpenSettings,
                contentDescription = stringResource(Res.string.nav_settings),
                variant = AvalonButtonVariant.Ghost,
                size = AvalonButtonSize.Compact
            ) {
                AvalonIcon(Lucide.Settings, null, modifier = Modifier.size(16.dp), tint = colors.textSecondary)
            }
            if (!hasEffectiveKey) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(6.dp)
                        .clip(AvalonTheme.shapes.circle)
                        .background(colors.statusWarn)
                )
            }
        }
    }
}

@Composable
private fun RunningSessionSidebarRow() {
    val colors = AvalonTheme.colors
    AvalonSurface(modifier = Modifier.fillMaxWidth(), shape = AvalonTheme.shapes.control, color = colors.bgElevated) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvalonCircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = colors.accentPrimary)
            AvalonText(
                text = stringResource(Res.string.ai_recommendations_new_run_collapsed),
                style = AvalonTheme.typography.uiLabel,
                color = colors.textPrimary
            )
        }
    }
}

@Composable
private fun SidebarSessionRow(session: AiRecommendationSessionDto, isSelected: Boolean, onClick: () -> Unit) {
    val colors = AvalonTheme.colors
    val isRunning = session.status == AiRecommendationSessionStatus.RUNNING
    val isFailed = !isRunning && (session.status == AiRecommendationSessionStatus.FAILED || session.cards.isEmpty())
    val (meta, metaColor) = resolveSessionMetaAndColor(session, isRunning, isFailed)
    AvalonSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = AvalonTheme.shapes.control,
        color = if (isSelected) colors.bgElevated else colors.bgCanvas,
        hoverColor = if (isSelected) colors.bgElevatedHover else colors.bgSurface,
        pressedColor = colors.bgElevatedPressed,
        onClick = onClick,
        role = AvalonInteractiveRole.Row
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SidebarSessionThumb(session = session, isRunning = isRunning, isFailed = isFailed)
            SidebarSessionRowText(title = session.title, meta = meta, isSelected = isSelected, metaColor = metaColor)
        }
    }
}

@Composable
private fun resolveSessionMetaAndColor(
    session: AiRecommendationSessionDto,
    isRunning: Boolean,
    isFailed: Boolean
): Pair<String, Color> {
    val colors = AvalonTheme.colors
    val dateText = formatSessionShortDate(session.createdAtEpochMs)
    return when {
        isRunning -> "${stringResource(Res.string.ai_recommendations_status_running)} · $dateText" to
            colors.textSecondary
        isFailed -> "${stringResource(Res.string.ai_recommendations_unfinished_label)} · $dateText" to
            colors.statusDanger
        else -> stringResource(
            Res.string.ai_recommendations_session_list_meta_fmt,
            dateText,
            session.cards.size
        ) to colors.textMuted
    }
}

@Composable
private fun SidebarSessionRowText(
    title: String,
    meta: String,
    isSelected: Boolean,
    metaColor: Color
) {
    val colors = AvalonTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        AvalonText(
            title, style = AvalonTheme.typography.uiLabel,
            color = if (isSelected) colors.textPrimary else colors.textBody,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        AvalonText(meta, style = AvalonTheme.typography.microCaption, color = metaColor, maxLines = 1)
    }
}

@Composable
private fun SidebarSessionThumb(session: AiRecommendationSessionDto, isRunning: Boolean, isFailed: Boolean) {
    val colors = AvalonTheme.colors
    if (isRunning) {
        Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            AvalonCircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = colors.accentPrimary)
        }
        return
    }
    val posters = session.cards.mapNotNull { it.posterPath }.take(MINI_FAN_COUNT)
    if (isFailed || posters.isEmpty()) {
        Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(AvalonTheme.shapes.circle)
                    .background(if (isFailed) colors.statusDanger else colors.textMuted)
            )
        }
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        posters.forEach { path ->
            val model = resolveAiPosterProxyUrl(path, AiPosterSize.TINY)
            ShimmerImage(
                model = model,
                contentDescription = null,
                modifier = Modifier
                    .width(MINI_FAN_POSTER_WIDTH_DP.dp)
                    .aspectRatio(POSTER_ASPECT)
                    .clip(AvalonTheme.shapes.micro)
                    .background(colors.bgSurface),
                contentScale = ContentScale.Crop
            )
        }
    }
}

@Suppress("MagicNumber")
internal fun formatSessionShortDate(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    val z = epochMs / MS_PER_DAY + EPOCH_DAYS_SHIFT
    val era = (if (z >= 0L) z else z - ERA_DAYS + 1L) / ERA_DAYS
    val doe = z - era * ERA_DAYS
    val yoe = (doe - doe / 1460L + doe / 36_524L - doe / 146_096L) / 365L
    val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
    val mp = (5L * doy + YEAR_OFFSET_MARCH) / 153L
    val day = doy - (153L * mp + YEAR_OFFSET_MARCH) / 5L + 1L
    val month = mp + if (mp < 10L) 3L else -9L
    val dayOfMonth = day.toInt()
    val monthNum = month.toInt().coerceIn(1, MONTHS_IN_YEAR)
    val hour = ((epochMs / MS_PER_HOUR) % HOURS_PER_DAY).toInt()
    val minute = ((epochMs / MS_PER_MINUTE) % MINUTES_PER_HOUR).toInt()
    return "${twoDigits(dayOfMonth)}.${twoDigits(monthNum)} ${twoDigits(hour)}:${twoDigits(minute)}"
}

private fun twoDigits(value: Int): String = if (value < TWO_DIGIT_THRESHOLD) "0$value" else value.toString()
