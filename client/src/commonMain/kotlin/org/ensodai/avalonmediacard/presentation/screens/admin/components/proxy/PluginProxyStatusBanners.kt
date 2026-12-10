package org.ensodai.avalonmediacard.presentation.screens.admin.components.proxy

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ShieldAlert
import org.ensodai.avalonmediacard.designsystem.components.AvalonIcon
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

private const val TEST_BG_ALPHA = 0.15f
private const val TEST_BORDER_ALPHA = 0.4f
private const val SAVE_BG_ALPHA = 0.12f
private const val SAVE_BORDER_ALPHA = 0.35f

@Composable
fun PluginProxyStatusBanners(
    testResult: String?,
    testSuccess: Boolean?,
    saveResult: String?,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (testResult != null) {
            ProxyTestResultBanner(result = testResult, isSuccess = testSuccess == true)
        }
        if (saveResult != null) {
            ProxySaveResultBanner(result = saveResult)
        }
    }
}

@Composable
private fun ProxyTestResultBanner(result: String, isSuccess: Boolean) {
    val colors = AvalonTheme.colors
    val accentColor = if (isSuccess) colors.statusLive else colors.statusDanger
    val shape = AvalonTheme.shapes.segmentThumb
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(accentColor.copy(alpha = TEST_BG_ALPHA))
            .border(1.dp, accentColor.copy(alpha = TEST_BORDER_ALPHA), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AvalonIcon(
            imageVector = if (isSuccess) Lucide.Check else Lucide.ShieldAlert,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(18.dp)
        )
        AvalonText(
            text = result,
            style = AvalonTheme.typography.microCaption,
            fontWeight = FontWeight.Medium,
            color = accentColor
        )
    }
}

@Composable
private fun ProxySaveResultBanner(result: String) {
    val colors = AvalonTheme.colors
    val shape = AvalonTheme.shapes.segmentThumb
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.accentPrimary.copy(alpha = SAVE_BG_ALPHA))
            .border(1.dp, colors.accentPrimary.copy(alpha = SAVE_BORDER_ALPHA), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AvalonIcon(Lucide.Check, null, tint = colors.accentPrimary, modifier = Modifier.size(18.dp))
        AvalonText(
            text = result,
            style = AvalonTheme.typography.microCaption,
            fontWeight = FontWeight.Medium,
            color = colors.accentPrimary
        )
    }
}
