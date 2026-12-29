package org.ensodai.avalonmediacard.presentation.screens.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.designsystem.components.AvalonSurface
import org.ensodai.avalonmediacard.designsystem.components.AvalonText
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

@Composable
internal fun OnboardingElevatedBox(
    padding: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val colors = AvalonTheme.colors
    AvalonSurface(
        modifier = modifier.fillMaxWidth(),
        shape = AvalonTheme.shapes.media,
        color = colors.bgElevated,
        border = BorderStroke(1.dp, colors.borderSubtle)
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(padding)) {
            content()
        }
    }
}

@Composable
internal fun OnboardingAddressBox(
    serverUrl: String,
    textStyle: TextStyle,
    fontWeight: FontWeight,
    padding: Dp,
    modifier: Modifier = Modifier
) {
    OnboardingElevatedBox(padding = padding, modifier = modifier) {
        AvalonText(
            text = serverUrl,
            style = textStyle,
            fontWeight = fontWeight,
            color = AvalonTheme.colors.accentPrimary
        )
    }
}
