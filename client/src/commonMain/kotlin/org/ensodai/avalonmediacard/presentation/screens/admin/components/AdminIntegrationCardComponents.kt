package org.ensodai.avalonmediacard.presentation.screens.admin.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import avalonmediacard.client.generated.resources.Res
import avalonmediacard.client.generated.resources.admin_integrations_btn_save
import avalonmediacard.client.generated.resources.admin_integrations_configured
import avalonmediacard.client.generated.resources.admin_integrations_not_set
import avalonmediacard.client.generated.resources.admin_integrations_test_connection
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ShieldAlert
import org.ensodai.avalonmediacard.designsystem.components.AvalonButton
import org.ensodai.avalonmediacard.designsystem.components.AvalonButtonVariant
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonSwitch
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AdminIntegrationProviderCard(
    icon: ImageVector,
    title: String,
    description: String,
    isConfigured: Boolean,
    testResult: String?,
    testSuccess: Boolean?,
    isTesting: Boolean,
    isSaving: Boolean,
    onTest: () -> Unit,
    onSave: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.container)
            .background(colors.bgSurface)
            .border(1.dp, colors.borderSubtle, shapes.container)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ProviderCardHeader(icon = icon, title = title, isConfigured = isConfigured)

        AvalonText(
            text = description,
            style = AvalonTheme.typography.metadata,
            color = colors.textSecondary
        )

        content()

        AdminConnectionTestFooter(
            testResult = testResult,
            testSuccess = testSuccess == true,
            isTesting = isTesting,
            isSaving = isSaving,
            onTest = onTest,
            onSave = onSave
        )
    }
}

@Composable
private fun ProviderCardHeader(
    icon: ImageVector,
    title: String,
    isConfigured: Boolean
) {
    val colors = AvalonTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AvalonIcon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.accentPrimary,
                modifier = Modifier.size(24.dp)
            )
            AvalonText(
                text = title,
                style = AvalonTheme.typography.sectionTitle,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
        }
        IntegrationStatusBadge(isConfigured = isConfigured)
    }
}

@Composable
private fun IntegrationStatusBadge(isConfigured: Boolean) {
    val colors = AvalonTheme.colors
    val statusColor = colors.statusLive
    val bgColor = if (isConfigured) statusColor.copy(alpha = 0.15f) else colors.bgElevated
    val borderColor = if (isConfigured) statusColor.copy(alpha = 0.4f) else colors.borderSubtle
    val labelRes = if (isConfigured) Res.string.admin_integrations_configured else Res.string.admin_integrations_not_set

    Box(
        modifier = Modifier
            .clip(AvalonTheme.shapes.micro)
            .background(bgColor)
            .border(width = 1.dp, color = borderColor, shape = AvalonTheme.shapes.micro)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        AvalonText(
            text = stringResource(labelRes),
            style = AvalonTheme.typography.microCaption,
            fontWeight = FontWeight.SemiBold,
            color = if (isConfigured) statusColor else colors.textSecondary
        )
    }
}

@Composable
internal fun AdminIntegrationSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = AvalonTheme.colors
    val shapes = AvalonTheme.shapes

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.media)
            .background(colors.bgElevated)
            .border(1.dp, colors.borderSubtle, shapes.media)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            AvalonText(
                text = title,
                style = AvalonTheme.typography.uiLabel,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            AvalonText(
                text = description,
                style = AvalonTheme.typography.microCaption,
                color = colors.textSecondary
            )
        }
        AvalonSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun AdminConnectionTestFooter(
    testResult: String?,
    testSuccess: Boolean,
    isTesting: Boolean,
    isSaving: Boolean,
    onTest: () -> Unit,
    onSave: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (testResult != null) {
            ConnectionTestBanner(
                testResult = testResult,
                testSuccess = testSuccess,
                modifier = Modifier.weight(1f).padding(end = 16.dp)
            )
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvalonButton(
                text = stringResource(Res.string.admin_integrations_test_connection),
                onClick = onTest,
                variant = AvalonButtonVariant.Secondary,
                isLoading = isTesting
            )
            AvalonButton(
                text = stringResource(Res.string.admin_integrations_btn_save),
                onClick = onSave,
                variant = AvalonButtonVariant.Primary,
                isLoading = isSaving
            )
        }
    }
}

@Composable
private fun ConnectionTestBanner(
    testResult: String,
    testSuccess: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = AvalonTheme.colors
    val statusColor = if (testSuccess) colors.statusLive else colors.statusDanger

    Row(
        modifier = modifier
            .clip(AvalonTheme.shapes.control)
            .background(statusColor.copy(alpha = 0.15f))
            .border(1.dp, statusColor.copy(alpha = 0.4f), AvalonTheme.shapes.control)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AvalonIcon(
            imageVector = if (testSuccess) Lucide.Check else Lucide.ShieldAlert,
            contentDescription = null,
            tint = statusColor,
            modifier = Modifier.size(18.dp)
        )
        AvalonText(
            text = testResult,
            style = AvalonTheme.typography.metadata,
            color = statusColor
        )
    }
}

@Composable
internal fun AdminFieldLeadingIcon(imageVector: ImageVector) {
    AvalonIcon(
        imageVector = imageVector,
        contentDescription = null,
        tint = AvalonTheme.colors.textSecondary,
        modifier = Modifier.size(20.dp)
    )
}
