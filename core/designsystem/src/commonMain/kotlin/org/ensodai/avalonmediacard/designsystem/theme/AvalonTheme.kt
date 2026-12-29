package org.ensodai.avalonmediacard.designsystem.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val HEX_PURE_BLACK = 0xFF000000
private const val HEX_OBSIDIAN_980 = 0xFF08080A
private const val HEX_OBSIDIAN_950 = 0xFF0B0B0D
private const val HEX_OBSIDIAN_900 = 0xFF131316
private const val HEX_OBSIDIAN_850 = 0xFF1B1B1F
private const val HEX_OBSIDIAN_800 = 0xFF17171C
private const val HEX_OBSIDIAN_780 = 0xFF26262C
private const val HEX_OBSIDIAN_740 = 0xFF323235
private const val HEX_GRAPHITE_750 = 0xFF232328
private const val HEX_GRAPHITE_650 = 0xFF34343C
private const val HEX_GRAPHITE_500 = 0xFF6E6E78
private const val HEX_PORCELAIN_100 = 0xFFF2F2F4
private const val HEX_PORCELAIN_150 = 0xFFDCDCE0
private const val HEX_PORCELAIN_200 = 0xFFD0D0D8
private const val HEX_ZINC_400 = 0xFF9C9CA6
private const val HEX_ZINC_450 = 0xFF8C8C98
private const val HEX_ZINC_500 = 0xFF82828E
private const val HEX_GOLD_400 = 0xFFE5B85B
private const val HEX_EMERALD_400 = 0xFF6BCB8B
private const val HEX_AMBER_400 = 0xFFE09F5A
private const val HEX_CORAL_400 = 0xFFE06C6C
private const val HEX_INDIGO_WATCH_PARTY = 0xFF6C63FF
private const val HEX_INDIGO_WATCH_PARTY_LIGHT = 0xFF8C82FF
private const val HEX_WHITE = 0xFFFFFFFF

/**
 * Level 1: Global Primitive Tokens (strictly internal).
 * Raw immutable hex palette for Obsidian Cinema.
 */
internal object AvalonPalette {
    val PureBlack = Color(HEX_PURE_BLACK)
    val Obsidian980 = Color(HEX_OBSIDIAN_980)
    val Obsidian950 = Color(HEX_OBSIDIAN_950)
    val Obsidian900 = Color(HEX_OBSIDIAN_900)
    val Obsidian850 = Color(HEX_OBSIDIAN_850)
    val Obsidian800 = Color(HEX_OBSIDIAN_800)
    val Obsidian780 = Color(HEX_OBSIDIAN_780)
    val Obsidian740 = Color(HEX_OBSIDIAN_740)
    val Graphite750 = Color(HEX_GRAPHITE_750)
    val Graphite650 = Color(HEX_GRAPHITE_650)
    val Graphite500 = Color(HEX_GRAPHITE_500)
    val Porcelain100 = Color(HEX_PORCELAIN_100)
    val Porcelain150 = Color(HEX_PORCELAIN_150)
    val Porcelain200 = Color(HEX_PORCELAIN_200)
    val Zinc400 = Color(HEX_ZINC_400)
    val Zinc450 = Color(HEX_ZINC_450)
    val Zinc500 = Color(HEX_ZINC_500)
    val Gold400 = Color(HEX_GOLD_400)
    val Emerald400 = Color(HEX_EMERALD_400)
    val Amber400 = Color(HEX_AMBER_400)
    val Coral400 = Color(HEX_CORAL_400)
    val IndigoWatchParty = Color(HEX_INDIGO_WATCH_PARTY)
    val IndigoWatchPartyLight = Color(HEX_INDIGO_WATCH_PARTY_LIGHT)
    val White = Color(HEX_WHITE)
}

/**
 * Level 2: Semantic Tokens (Public Contract).
 */
@Immutable
data class AvalonColors(
    val bgPureCinema: Color,          // #000000 — strictly fullscreen video player
    val bgSidebar: Color,             // #08080A — sidebar navigation (below canvas)
    val bgCanvas: Color,              // #0B0B0D — root screen canvas
    val bgSurface: Color,             // #131316 — level 1: Bento cards, panels
    val bgElevated: Color,            // #1B1B1F — level 2: secondary buttons, tabs, inputs
    val bgElevatedHover: Color,       // #26262C — tonal elevation for hover on PC
    val bgElevatedPressed: Color,     // #323235 — tactile press
    val bgOverlay: Color,             // #17171C — level 3: modals, dropdowns, tooltips
    val borderSubtle: Color,          // #232328 — 1dp hairline border on canvas/surface
    val borderStrong: Color,          // #34343C — hover border for cards/active input
    val borderOverlay: Color,         // white@9% — visible border on bgOverlay
    val borderOverlayHighlight: Color,// white@8% — top 1dp sheen (Linear style)
    val borderFocus: Color,           // #F2F2F4 — 2dp TV / D-pad focus ring
    val mediaHairline: Color,         // white@10% — optical inner contour for posters
    val mediaRestingVeil: Color,      // black@6% — resting darkening veil on media
    val stateLayerHover: Color,       // white@6% — hover elevation for ghost controls
    val stateLayerPressed: Color,     // black@10% — subtle darkening on press per DESIGN.md Section 5.2
    val textPrimary: Color,           // #F2F2F4 — titles, headlines, primary button text
    val textBody: Color,              // #D0D0D8 — multi-line synopses (APCA Lc -78)
    val textSecondary: Color,         // #9C9CA6 — metadata, subtitles, secondary labels
    val textMuted: Color,             // #82828E — separators (·), timecodes, footnotes
    val textMutedOnOverlay: Color,    // #8C8C98 — safe muted text on bgOverlay (4.65:1)
    val accentPrimary: Color,         // #F2F2F4 — Primary CTA fill
    val accentPrimaryHover: Color,    // #FFFFFF — Primary CTA hover
    val accentPrimaryPressed: Color,  // #DCDCE0 — Primary CTA press
    val onAccentPrimary: Color,       // #0B0B0D — Text inside Primary CTA
    val accentGold: Color,            // #E5B85B — strictly ratings and stars (★)
    val statusLive: Color,            // #6BCB8B — strictly 6dp ongoing dot / live watch party
    val statusWarn: Color,            // #E09F5A — pause / warning
    val statusDanger: Color,          // #E06C6C — canceled / dropped / destructive
    val chartTrack: Color,            // #232328 — progress track & monogram background
    val chartBarDefault: Color,       // #6E6E78 — default chart bars
    val chartBarPeak: Color,          // #F2F2F4 — #1 leader bar
    val accentWatchParty: Color = AvalonPalette.IndigoWatchParty,
    val accentWatchPartyLight: Color = AvalonPalette.IndigoWatchPartyLight
) {
    val primary: Color get() = accentPrimary
    val onPrimary: Color get() = onAccentPrimary
    val surface: Color get() = bgSurface
    val onSurface: Color get() = textPrimary
    val surfaceVariant: Color get() = bgElevated
    val onSurfaceVariant: Color get() = textSecondary
    val background: Color get() = bgCanvas
    val onBackground: Color get() = textPrimary
    val outline: Color get() = borderSubtle
    val outlineVariant: Color get() = borderStrong
    val primaryContainer: Color get() = bgElevated
    val onPrimaryContainer: Color get() = textPrimary
    val error: Color get() = statusDanger
}

val ObsidianCinemaDarkColors = AvalonColors(
    bgPureCinema = AvalonPalette.PureBlack,
    bgSidebar = AvalonPalette.Obsidian980,
    bgCanvas = AvalonPalette.Obsidian950,
    bgSurface = AvalonPalette.Obsidian900,
    bgElevated = AvalonPalette.Obsidian850,
    bgElevatedHover = AvalonPalette.Obsidian780,
    bgElevatedPressed = AvalonPalette.Obsidian740,
    bgOverlay = AvalonPalette.Obsidian800,
    borderSubtle = AvalonPalette.Graphite750,
    borderStrong = AvalonPalette.Graphite650,
    borderOverlay = AvalonPalette.White.copy(alpha = 0.09f),
    borderOverlayHighlight = AvalonPalette.White.copy(alpha = 0.08f),
    borderFocus = AvalonPalette.Porcelain100,
    mediaHairline = AvalonPalette.White.copy(alpha = 0.10f),
    mediaRestingVeil = AvalonPalette.PureBlack.copy(alpha = 0.06f),
    stateLayerHover = AvalonPalette.White.copy(alpha = 0.06f),
    stateLayerPressed = AvalonPalette.PureBlack.copy(alpha = 0.10f),
    textPrimary = AvalonPalette.Porcelain100,
    textBody = AvalonPalette.Porcelain200,
    textSecondary = AvalonPalette.Zinc400,
    textMuted = AvalonPalette.Zinc500,
    textMutedOnOverlay = AvalonPalette.Zinc450,
    accentPrimary = AvalonPalette.Porcelain100,
    accentPrimaryHover = AvalonPalette.White,
    accentPrimaryPressed = AvalonPalette.Porcelain150,
    onAccentPrimary = AvalonPalette.Obsidian950,
    accentGold = AvalonPalette.Gold400,
    statusLive = AvalonPalette.Emerald400,
    statusWarn = AvalonPalette.Amber400,
    statusDanger = AvalonPalette.Coral400,
    chartTrack = AvalonPalette.Graphite750,
    chartBarDefault = AvalonPalette.Graphite500,
    chartBarPeak = AvalonPalette.Porcelain100
)

@Immutable
data class AvalonShapes(
    val micro: RoundedCornerShape = RoundedCornerShape(4.dp),       // 4K/HDR badges, progress bars, timecodes
    val segmentThumb: RoundedCornerShape = RoundedCornerShape(8.dp),// concentric tab thumb (12 - 4 = 8dp)
    val control: RoundedCornerShape = RoundedCornerShape(10.dp),    // ALL buttons, inputs, menu items, chips
    val media: RoundedCornerShape = RoundedCornerShape(12.dp),      // Posters 2:3, episodes 16:9, tab track
    val container: RoundedCornerShape = RoundedCornerShape(16.dp),  // Bento cards, dialogs, drawers
    val circle: Shape = CircleShape                                 // 1:1 person avatars & status dots
)

@Immutable
data class AvalonSpacing(
    val space2: Dp = 2.dp,
    val space4: Dp = 4.dp,
    val space8: Dp = 8.dp,
    val space12: Dp = 12.dp,
    val space16: Dp = 16.dp,
    val space20: Dp = 20.dp,
    val space24: Dp = 24.dp,
    val space32: Dp = 32.dp,
    val space48: Dp = 48.dp,
    val screenHorizontal: Dp = 24.dp,
    val screenVertical: Dp = 24.dp
)

@Immutable
data class AvalonElevation(
    val none: Dp = 0.dp,
    val borderWidth: Dp = 1.dp,
    val focusBorderWidth: Dp = 2.dp,
    val focusRingOffset: Dp = 2.dp
)

val LocalAvalonColors = compositionLocalOf { ObsidianCinemaDarkColors }
val LocalAvalonShapes = staticCompositionLocalOf { AvalonShapes() }
val LocalAvalonSpacing = staticCompositionLocalOf { AvalonSpacing() }
val LocalAvalonElevation = staticCompositionLocalOf { AvalonElevation() }
val LocalAvalonIsTv = staticCompositionLocalOf { false }
val LocalAvalonAmbientTint = compositionLocalOf { Color.Transparent }
val LocalAvalonContentColor = compositionLocalOf { ObsidianCinemaDarkColors.textPrimary }
val LocalAvalonTextStyle = compositionLocalOf { TextStyle.Default }

object AvalonTheme {
    val colors: AvalonColors
        @Composable
        @ReadOnlyComposable
        get() = LocalAvalonColors.current

    val shapes: AvalonShapes
        @Composable
        @ReadOnlyComposable
        get() = LocalAvalonShapes.current

    val spacing: AvalonSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalAvalonSpacing.current

    val elevation: AvalonElevation
        @Composable
        @ReadOnlyComposable
        get() = LocalAvalonElevation.current

    val isTv: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalAvalonIsTv.current

    val ambientTint: Color
        @Composable
        @ReadOnlyComposable
        get() = LocalAvalonAmbientTint.current

    val typography: AvalonTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalAvalonTypography.current
}

private const val AMBIENT_TINT_MIX = 0.35f
private const val AMBIENT_SURFACE_ALPHA = 0.05f
private const val AMBIENT_ELEVATED_ALPHA = 0.10f
private const val AMBIENT_HOVER_ALPHA = 0.16f
private const val AMBIENT_PRESSED_ALPHA = 0.22f
private const val AMBIENT_OVERLAY_BLEND = 0.32f
private const val AMBIENT_SIDEBAR_BLEND = 0.20f
private const val AMBIENT_BORDER_SUBTLE_ALPHA = 0.10f
private const val AMBIENT_BORDER_STRONG_ALPHA = 0.18f
private const val AMBIENT_BORDER_OVERLAY_ALPHA = 0.12f

/**
 * Blends ambient light from the current backdrop into surfaces and borders.
 *
 * Every token is interpolated from its base value by the tint alpha, so the palette changes continuously:
 * an ambient tint fading in or out never makes opaque controls drop to a near-transparent state.
 */
fun AvalonColors.withAmbientTint(tint: Color): AvalonColors {
    if (tint.alpha <= 0f) return this
    val solidTint = tint.copy(alpha = 1f)
    val factor = tint.alpha.coerceIn(0f, 1f)
    val lightTint = lerp(AvalonPalette.White, solidTint, AMBIENT_TINT_MIX)
    return copy(
        bgSurface = lerp(bgSurface, lightTint.copy(alpha = AMBIENT_SURFACE_ALPHA), factor),
        bgElevated = lerp(bgElevated, lightTint.copy(alpha = AMBIENT_ELEVATED_ALPHA), factor),
        bgElevatedHover = lerp(bgElevatedHover, lightTint.copy(alpha = AMBIENT_HOVER_ALPHA), factor),
        bgElevatedPressed = lerp(bgElevatedPressed, lightTint.copy(alpha = AMBIENT_PRESSED_ALPHA), factor),
        bgOverlay = lerp(bgOverlay, lerp(bgCanvas, solidTint, AMBIENT_OVERLAY_BLEND), factor),
        bgSidebar = lerp(bgSidebar, lerp(bgCanvas, solidTint, AMBIENT_SIDEBAR_BLEND), factor),
        borderSubtle = lerp(borderSubtle, lightTint.copy(alpha = AMBIENT_BORDER_SUBTLE_ALPHA), factor),
        borderStrong = lerp(borderStrong, lightTint.copy(alpha = AMBIENT_BORDER_STRONG_ALPHA), factor),
        borderOverlay = lerp(borderOverlay, lightTint.copy(alpha = AMBIENT_BORDER_OVERLAY_ALPHA), factor)
    )
}

@Composable
fun AvalonDesignSystemTheme(
    isTv: Boolean = false,
    colors: AvalonColors = ObsidianCinemaDarkColors,
    typography: AvalonTypography = rememberAvalonTypography(isTv),
    content: @Composable () -> Unit
) {
    val spacing = if (isTv) {
        AvalonSpacing(screenHorizontal = 48.dp, screenVertical = 27.dp)
    } else {
        AvalonSpacing()
    }

    CompositionLocalProvider(
        LocalAvalonColors provides colors,
        LocalAvalonShapes provides remember { AvalonShapes() },
        LocalAvalonSpacing provides spacing,
        LocalAvalonElevation provides remember { AvalonElevation() },
        LocalAvalonIsTv provides isTv,
        LocalAvalonTypography provides typography,
        LocalAvalonContentColor provides colors.textPrimary,
        LocalAvalonTextStyle provides typography.bodySynopsis.copy(color = colors.textPrimary),
        content = content
    )
}
