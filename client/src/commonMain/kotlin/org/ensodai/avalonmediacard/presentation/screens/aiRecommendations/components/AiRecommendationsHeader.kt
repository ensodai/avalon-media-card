package org.ensodai.avalonmediacard.presentation.screens.aiRecommendations.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.ai_recommendations_archive_btn_fmt
import avalonmediacard.client.generated.resources.ai_recommendations_title
import avalonmediacard.client.generated.resources.nav_settings
import com.composables.icons.lucide.History
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.Sparkles
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonSize
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonIconButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

@Composable
fun AiRecommendationsHeader(
    hasEffectiveKey: Boolean,
    sessionCount: Int,
    onOpenArchive: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvalonIcon(
                imageVector = Lucide.Sparkles,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = colors.textSecondary
            )
            AvalonText(
                text = stringResource(Res.string.ai_recommendations_title),
                style = AvalonTheme.typography.pageTitle,
                color = colors.textPrimary
            )
        }
        HeaderActions(
            hasEffectiveKey = hasEffectiveKey,
            sessionCount = sessionCount,
            onOpenArchive = onOpenArchive,
            onOpenSettings = onOpenSettings
        )
    }
}

@Composable
private fun HeaderActions(
    hasEffectiveKey: Boolean,
    sessionCount: Int,
    onOpenArchive: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = AvalonTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (sessionCount > 0) {
            AvalonButton(
                text = stringResource(Res.string.ai_recommendations_archive_btn_fmt, sessionCount),
                onClick = onOpenArchive,
                variant = AvalonButtonVariant.Ghost,
                size = AvalonButtonSize.Compact,
                leadingIcon = {
                    AvalonIcon(Lucide.History, null, modifier = Modifier.size(16.dp), tint = colors.textSecondary)
                }
            )
        }
        HeaderSettingsIconButton(hasEffectiveKey = hasEffectiveKey, onOpenSettings = onOpenSettings)
    }
}

@Composable
private fun HeaderSettingsIconButton(hasEffectiveKey: Boolean, onOpenSettings: () -> Unit) {
    val colors = AvalonTheme.colors
    Box {
        AvalonIconButton(
            onClick = onOpenSettings,
            contentDescription = stringResource(Res.string.nav_settings),
            variant = AvalonButtonVariant.Ghost,
            size = AvalonButtonSize.Compact
        ) {
            AvalonIcon(Lucide.Settings, null, modifier = Modifier.size(17.dp), tint = colors.textSecondary)
        }
        if (!hasEffectiveKey) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(7.dp)
                    .clip(AvalonTheme.shapes.circle)
                    .background(colors.statusWarn)
            )
        }
    }
}
