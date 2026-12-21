package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_action_edit_request
import avalonmediacard.client.generated.resources.ai_recommendations_action_hide
import avalonmediacard.client.generated.resources.ai_recommendations_action_retry
import avalonmediacard.client.generated.resources.ai_recommendations_archive_empty
import avalonmediacard.client.generated.resources.ai_recommendations_archive_title
import avalonmediacard.client.generated.resources.ai_recommendations_delete_session
import avalonmediacard.client.generated.resources.ai_recommendations_draft_failed_hint
import avalonmediacard.client.generated.resources.ai_recommendations_draft_failed_title_fmt
import avalonmediacard.client.generated.resources.ai_recommendations_session_meta_fmt
import avalonmediacard.client.generated.resources.common_close
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.X
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSessionDto
import org.ensodai.avalonmediacard.contract.model.AiRecommendationSessionStatus
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonIconButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonInteractiveRole
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.ensodai.avalonmediacard.presentation.components.ShimmerImage
import org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.toLabelRes
import org.jetbrains.compose.resources.stringResource

private const val ARCHIVE_MAX_WIDTH_DP = 440
private const val MINI_POSTER_WIDTH_DP = 32
private const val MINI_POSTER_COUNT = 3
private const val POSTER_ASPECT_RATIO = 2f / 3f
private const val SCRIM_ALPHA = 0.55f

@Composable
fun AiArchiveDrawerOverlay(
    isOpen: Boolean,
    sessions: List<AiRecommendationSessionDto>,
    activeSessionId: String?,
    onSelectSession: (String) -> Unit,
    onRetrySession: (AiRecommendationSessionDto) -> Unit,
    onEditSession: (AiRecommendationSessionDto) -> Unit,
    onDeleteSession: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val scrimColor = AvalonTheme.colors.bgPureCinema.copy(alpha = SCRIM_ALPHA)
    AnimatedVisibility(visible = isOpen, enter = fadeIn(), exit = fadeOut()) {
        AvalonSurface(
            modifier = Modifier.fillMaxSize(),
            shape = RectangleShape,
            color = scrimColor,
            hoverColor = scrimColor,
            pressedColor = scrimColor,
            onClick = onDismiss,
            role = AvalonInteractiveRole.Row
        ) {
            Box(modifier = Modifier.fillMaxSize())
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
        AnimatedVisibility(visible = isOpen, enter = slideInHorizontally { it }, exit = slideOutHorizontally { it }) {
            ArchiveDrawerPanel(
                sessions = sessions,
                activeSessionId = activeSessionId,
                onSelectSession = onSelectSession,
                onRetrySession = onRetrySession,
                onEditSession = onEditSession,
                onDeleteSession = onDeleteSession,
                onDismiss = onDismiss
            )
        }
    }
}

@Composable
private fun ArchiveDrawerPanel(
    sessions: List<AiRecommendationSessionDto>,
    activeSessionId: String?,
    onSelectSession: (String) -> Unit,
    onRetrySession: (AiRecommendationSessionDto) -> Unit,
    onEditSession: (AiRecommendationSessionDto) -> Unit,
    onDeleteSession: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AvalonTheme.colors
    AvalonSurface(
        modifier = Modifier.fillMaxHeight().widthIn(max = ARCHIVE_MAX_WIDTH_DP.dp).fillMaxWidth(),
        shape = RectangleShape,
        color = colors.bgOverlay,
        border = BorderStroke(1.dp, colors.borderOverlay)
    ) {
        ArchiveContentList(
            sessions = sessions,
            activeSessionId = activeSessionId,
            onSelectSession = onSelectSession,
            onRetrySession = onRetrySession,
            onEditSession = onEditSession,
            onDeleteSession = onDeleteSession,
            onDismiss = onDismiss
        )
    }
}

@Composable
private fun ArchiveContentList(
    sessions: List<AiRecommendationSessionDto>,
    activeSessionId: String?,
    onSelectSession: (String) -> Unit,
    onRetrySession: (AiRecommendationSessionDto) -> Unit,
    onEditSession: (AiRecommendationSessionDto) -> Unit,
    onDeleteSession: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ArchiveTopBar(onDismiss = onDismiss)
        if (sessions.isEmpty()) {
            AvalonText(
                text = stringResource(Res.string.ai_recommendations_archive_empty),
                style = AvalonTheme.typography.bodyMedium,
                color = AvalonTheme.colors.textSecondary
            )
        } else {
            ArchiveSessionRows(
                sessions, activeSessionId, onSelectSession, onRetrySession, onEditSession, onDeleteSession, onDismiss
            )
        }
    }
}

@Composable
private fun ArchiveSessionRows(
    sessions: List<AiRecommendationSessionDto>,
    activeSessionId: String?,
    onSelectSession: (String) -> Unit,
    onRetrySession: (AiRecommendationSessionDto) -> Unit,
    onEditSession: (AiRecommendationSessionDto) -> Unit,
    onDeleteSession: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val failed = remember(sessions) {
        sessions.filter { it.status == AiRecommendationSessionStatus.FAILED || it.cards.isEmpty() }
    }
    val completed = remember(sessions) {
        sessions.filter { it.status == AiRecommendationSessionStatus.COMPLETED && it.cards.isNotEmpty() }
    }
    failed.forEach { session ->
        FailedSessionDraftBanner(
            session = session,
            onRetry = {
                onRetrySession(session)
                onDismiss()
            },
            onEdit = {
                onEditSession(session)
                onDismiss()
            },
            onDismiss = { onDeleteSession(session.id) }
        )
    }
    completed.forEach { session ->
        ArchiveSessionBookmarkRow(
            session = session,
            isActive = session.id == activeSessionId,
            onClick = {
                onSelectSession(session.id)
                onDismiss()
            },
            onDelete = { onDeleteSession(session.id) }
        )
    }
}

@Composable
private fun ArchiveTopBar(onDismiss: () -> Unit) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvalonText(
            text = stringResource(Res.string.ai_recommendations_archive_title),
            style = AvalonTheme.typography.sectionTitle,
            color = colors.textPrimary
        )
        AvalonIconButton(
            onClick = onDismiss,
            contentDescription = stringResource(Res.string.common_close),
            variant = AvalonButtonVariant.Ghost,
            size = AvalonButtonSize.Compact
        ) {
            AvalonIcon(Lucide.X, null, modifier = Modifier.size(18.dp), tint = colors.textSecondary)
        }
    }
}

@Composable
internal fun FailedSessionDraftBanner(
    session: AiRecommendationSessionDto,
    onRetry: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    AvalonSurface(modifier = modifier.fillMaxWidth(), shape = AvalonTheme.shapes.media, color = colors.bgSurface) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(6.dp).clip(AvalonTheme.shapes.circle).background(colors.statusDanger))
                AvalonText(
                    text = stringResource(Res.string.ai_recommendations_draft_failed_title_fmt, session.title),
                    style = AvalonTheme.typography.uiLabel,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            AvalonText(
                text = stringResource(Res.string.ai_recommendations_draft_failed_hint),
                style = AvalonTheme.typography.metadata,
                color = colors.textMuted
            )
            if (!session.redThreadSummary.isNullOrBlank()) {
                AvalonText(
                    text = session.redThreadSummary.orEmpty(),
                    style = AvalonTheme.typography.metadata,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            DraftActionsRow(onRetry = onRetry, onEdit = onEdit, onDismiss = onDismiss)
        }
    }
}

@Composable
private fun DraftActionsRow(onRetry: () -> Unit, onEdit: () -> Unit, onDismiss: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        AvalonButton(
            text = stringResource(Res.string.ai_recommendations_action_retry),
            onClick = onRetry,
            variant = AvalonButtonVariant.Secondary,
            size = AvalonButtonSize.Compact
        )
        AvalonButton(
            text = stringResource(Res.string.ai_recommendations_action_edit_request),
            onClick = onEdit,
            variant = AvalonButtonVariant.Ghost,
            size = AvalonButtonSize.Compact
        )
        AvalonButton(
            text = stringResource(Res.string.ai_recommendations_action_hide),
            onClick = onDismiss,
            variant = AvalonButtonVariant.Ghost,
            size = AvalonButtonSize.Compact
        )
    }
}

@Composable
internal fun ArchiveSessionBookmarkRow(
    session: AiRecommendationSessionDto,
    isActive: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    AvalonSurface(
        modifier = modifier.fillMaxWidth(),
        shape = AvalonTheme.shapes.media,
        color = if (isActive) colors.bgElevated else colors.bgOverlay,
        hoverColor = colors.bgElevated,
        pressedColor = colors.bgElevatedPressed,
        onClick = onClick,
        role = AvalonInteractiveRole.Row
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MiniPosterCollage(posterPaths = session.cards.mapNotNull { it.posterPath }.take(MINI_POSTER_COUNT))
            BookmarkMetaColumn(session = session, modifier = Modifier.weight(1f))
            AvalonIconButton(
                onClick = onDelete,
                contentDescription = stringResource(Res.string.ai_recommendations_delete_session),
                variant = AvalonButtonVariant.Ghost,
                size = AvalonButtonSize.Compact
            ) {
                AvalonIcon(Lucide.Trash2, null, modifier = Modifier.size(15.dp), tint = colors.textMuted)
            }
        }
    }
}

@Composable
private fun BookmarkMetaColumn(session: AiRecommendationSessionDto, modifier: Modifier = Modifier) {
    val colors = AvalonTheme.colors
    val targetLabel = stringResource(session.targetMediaType.toLabelRes())
    val meta = stringResource(
        Res.string.ai_recommendations_session_meta_fmt,
        targetLabel,
        session.cards.size,
        session.inputItems.size
    )
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        AvalonText(
            text = session.title,
            style = AvalonTheme.typography.uiLabel,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        AvalonText(text = meta, style = AvalonTheme.typography.metadata, color = colors.textMuted)
    }
}

@Composable
private fun MiniPosterCollage(posterPaths: List<String>) {
    val colors = AvalonTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        posterPaths.forEach { path ->
            val model = resolveAiPosterProxyUrl(path, AiPosterSize.SMALL)
            ShimmerImage(
                model = model,
                contentDescription = null,
                modifier = Modifier
                    .width(MINI_POSTER_WIDTH_DP.dp)
                    .aspectRatio(POSTER_ASPECT_RATIO)
                    .clip(AvalonTheme.shapes.micro)
                    .background(colors.bgSurface),
                contentScale = ContentScale.Crop
            )
        }
    }
}
