package org.ensodai.avalonmediacard.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.ensodai.avalonmediacard.designsystem.interaction.AvalonSurfaceColors
import org.ensodai.avalonmediacard.designsystem.theme.AvalonTheme

private const val PRIMARY_DISABLED_BG_ALPHA = 0.35f
private const val PRIMARY_DISABLED_FG_ALPHA = 0.6f
private const val SECONDARY_DISABLED_BG_ALPHA = 0.5f
private const val GHOST_DISABLED_FG_ALPHA = 0.5f
private const val PRIMARY_TV_AMBIENT_BLEND = 0.28f

enum class AvalonButtonVariant { Primary, Secondary, Ghost }
enum class AvalonButtonSize { Hero, Standard, Compact }

@Immutable
data class AvalonButtonMetrics(
    val height: Dp,
    val horizontalPadding: Dp,
    val iconSideReduction: Dp,
    val iconSize: Dp,
    val iconGap: Dp
)

@Immutable
data class AvalonButtonFocusedColors(
    val contentColor: Color,
    val iconColor: Color
)

@Immutable
data class AvalonButtonColors(
    val surface: AvalonSurfaceColors,
    val contentColor: Color,
    val iconColor: Color,
    val disabledContainerColor: Color,
    val disabledContentColor: Color,
    val focused: AvalonButtonFocusedColors = AvalonButtonFocusedColors(contentColor, iconColor)
)

object AvalonButtonDefaults {
    @Composable
    fun metrics(size: AvalonButtonSize): AvalonButtonMetrics =
        if (AvalonTheme.isTv) tvMetrics(size) else desktopMetrics(size)

    @Composable
    fun colors(variant: AvalonButtonVariant): AvalonButtonColors = when (variant) {
        AvalonButtonVariant.Primary -> primaryColors()
        AvalonButtonVariant.Secondary -> secondaryColors()
        AvalonButtonVariant.Ghost -> ghostColors()
    }

    private fun tvMetrics(size: AvalonButtonSize): AvalonButtonMetrics = when (size) {
        AvalonButtonSize.Hero -> AvalonButtonMetrics(52.dp, 28.dp, 4.dp, 22.dp, 8.dp)
        AvalonButtonSize.Standard -> AvalonButtonMetrics(48.dp, 24.dp, 4.dp, 20.dp, 8.dp)
        AvalonButtonSize.Compact -> AvalonButtonMetrics(40.dp, 16.dp, 2.dp, 18.dp, 6.dp)
    }

    private fun desktopMetrics(size: AvalonButtonSize): AvalonButtonMetrics = when (size) {
        AvalonButtonSize.Hero -> AvalonButtonMetrics(44.dp, 24.dp, 4.dp, 18.dp, 8.dp)
        AvalonButtonSize.Standard -> AvalonButtonMetrics(40.dp, 20.dp, 4.dp, 18.dp, 8.dp)
        AvalonButtonSize.Compact -> AvalonButtonMetrics(32.dp, 12.dp, 2.dp, 16.dp, 6.dp)
    }

    @Composable
    private fun primaryColors(): AvalonButtonColors {
        val c = AvalonTheme.colors
        val ambient = AvalonTheme.ambientTint
        return if (AvalonTheme.isTv) {
            val tvResting = blendWithAmbient(c.bgOverlay, ambient, PRIMARY_TV_AMBIENT_BLEND)
            AvalonButtonColors(
                surface = AvalonSurfaceColors(tvResting, c.accentPrimaryHover, c.accentPrimaryPressed),
                contentColor = c.textPrimary,
                iconColor = c.textPrimary,
                disabledContainerColor = tvResting.copy(alpha = PRIMARY_DISABLED_BG_ALPHA),
                disabledContentColor = c.textMuted,
                focused = AvalonButtonFocusedColors(
                    contentColor = c.onAccentPrimary,
                    iconColor = c.onAccentPrimary
                )
            )
        } else {
            AvalonButtonColors(
                surface = AvalonSurfaceColors(c.accentPrimary, c.accentPrimaryHover, c.accentPrimaryPressed),
                contentColor = c.onAccentPrimary,
                iconColor = c.onAccentPrimary,
                disabledContainerColor = c.accentPrimary.copy(alpha = PRIMARY_DISABLED_BG_ALPHA),
                disabledContentColor = c.onAccentPrimary.copy(alpha = PRIMARY_DISABLED_FG_ALPHA)
            )
        }
    }

    @Composable
    private fun secondaryColors(): AvalonButtonColors {
        val c = AvalonTheme.colors
        return AvalonButtonColors(
            surface = AvalonSurfaceColors(c.bgElevated, c.bgElevatedHover, c.bgElevatedPressed),
            contentColor = c.textPrimary,
            iconColor = c.textSecondary,
            disabledContainerColor = c.bgElevated.copy(alpha = SECONDARY_DISABLED_BG_ALPHA),
            disabledContentColor = c.textMuted
        )
    }

    private fun blendWithAmbient(base: Color, tint: Color, fraction: Float): Color {
        if (tint.alpha <= 0f) return base
        return lerp(base, tint.copy(alpha = 1f), (fraction * tint.alpha).coerceIn(0f, 1f))
    }

    @Composable
    private fun ghostColors(): AvalonButtonColors {
        val c = AvalonTheme.colors
        return AvalonButtonColors(
            surface = AvalonSurfaceColors(Color.Transparent, c.stateLayerHover, c.stateLayerPressed),
            contentColor = c.textSecondary,
            iconColor = c.textSecondary,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = c.textMuted.copy(alpha = GHOST_DISABLED_FG_ALPHA)
        )
    }
}
