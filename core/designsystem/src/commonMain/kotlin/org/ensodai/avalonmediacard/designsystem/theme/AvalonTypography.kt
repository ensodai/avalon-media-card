package org.ensodai.avalonmediacard.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.Font
import org.ensodai.avalonmediacard.designsystem.generated.resources.Res
import org.ensodai.avalonmediacard.designsystem.generated.resources.geist_mono_medium
import org.ensodai.avalonmediacard.designsystem.generated.resources.geist_mono_regular
import org.ensodai.avalonmediacard.designsystem.generated.resources.onest_medium
import org.ensodai.avalonmediacard.designsystem.generated.resources.onest_regular
import org.ensodai.avalonmediacard.designsystem.generated.resources.onest_semibold

/**
 * Avalon MediaCard Typography Matrix («Obsidian Cinema» v2.1).
 * Mathematical Minor Third (1.200) scale calibrated for dark cinematic UI.
 */
@Immutable
data class AvalonTypography(
    /** Title of movie/show on Hero banner ("Alien", "Succession") */
    val displayHero: TextStyle,
    /** Primary KPI numbers in stats dashboard ("33 дн.", "11.3 ч") */
    val kpiHero: TextStyle,
    /** Page titles ("Статистика синефила", "Каталог") */
    val pageTitle: TextStyle,
    /** Secondary KPI tiles ("24", "351", "51"), archetype name */
    val kpiTile: TextStyle,
    /** Section & shelf titles ("Продолжить просмотр", "В главных ролях") */
    val sectionTitle: TextStyle,
    /** Bento card header titles in dashboard grids ("Ваш киноархетип", "Экранное время", "Библиотека и прогресс") */
    val bentoTitle: TextStyle,
    /** Titles under posters, episode titles ("1. Юбилей"), person names */
    val cardTitle: TextStyle,
    /** Movie synopses, episode descriptions (max width 560dp), archetype description */
    val bodySynopsis: TextStyle,
    /** Buttons ("Смотреть", "Отметить сезон"), tabs, sidebar items, status rows */
    val uiLabel: TextStyle,
    /** Metadata strings ("★ 8.3 · 2023 · 4 сезона"), human dates ("3 июня 2018"), subtitles */
    val metadata: TextStyle,
    /** Graph axis labels (1..10), calendar heatmap days (Пн/Ср/Пт), legends */
    val microCaption: TextStyle,
    /** Technical tags (4K HDR10), duration on frame ("58 мин"), player timecodes */
    val monoTech: TextStyle
) {
    val bodyLarge: TextStyle get() = bodySynopsis
    val bodyMedium: TextStyle get() = cardTitle
    val bodySmall: TextStyle get() = metadata
    val labelLarge: TextStyle get() = uiLabel
    val labelMedium: TextStyle get() = uiLabel
    val labelSmall: TextStyle get() = microCaption
    val titleLarge: TextStyle get() = pageTitle
    val titleMedium: TextStyle get() = sectionTitle
    val titleSmall: TextStyle get() = cardTitle
}

/**
 * Creates the Desktop / Web typography matrix with the specified font families.
 */
fun createAvalonTypographyDesktop(
    onest: FontFamily = FontFamily.Default,
    geistMono: FontFamily = FontFamily.Monospace
): AvalonTypography = AvalonTypography(
    displayHero = TextStyle(
        fontFamily = onest,
        fontWeight = FontWeight.SemiBold,
        fontSize = 36.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.90).sp,
        fontFeatureSettings = "case"
    ),
    kpiHero = TextStyle(
        fontFamily = onest,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.64).sp,
        fontFeatureSettings = "tnum"
    ),
    pageTitle = TextStyle(
        fontFamily = onest,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.48).sp,
        fontFeatureSettings = "case"
    ),
    kpiTile = TextStyle(
        fontFamily = onest,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.33).sp,
        fontFeatureSettings = "tnum"
    ),
    sectionTitle = TextStyle(
        fontFamily = onest,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.20).sp
    ),
    bentoTitle = TextStyle(
        fontFamily = onest,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    cardTitle = TextStyle(
        fontFamily = onest,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.05.sp
    ),
    bodySynopsis = TextStyle(
        fontFamily = onest,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp
    ),
    uiLabel = TextStyle(
        fontFamily = onest,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = "tnum"
    ),
    metadata = TextStyle(
        fontFamily = onest,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.15.sp,
        fontFeatureSettings = "tnum"
    ),
    microCaption = TextStyle(
        fontFamily = onest,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = "tnum"
    ),
    monoTech = TextStyle(
        fontFamily = geistMono,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = "tnum, case"
    )
)

/**
 * Creates the Smart TV 10-foot typography matrix with the specified font families (~30% optical boost).
 */
fun createAvalonTypographyTv(
    onest: FontFamily = FontFamily.Default,
    geistMono: FontFamily = FontFamily.Monospace
): AvalonTypography = AvalonTypography(
    displayHero = TextStyle(
        fontFamily = onest,
        fontWeight = FontWeight.SemiBold,
        fontSize = 44.sp,
        lineHeight = 48.sp,
        letterSpacing = (-1.0).sp,
        fontFeatureSettings = "case"
    ),
    kpiHero = TextStyle(
        fontFamily = onest,
        fontWeight = FontWeight.SemiBold,
        fontSize = 40.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.80).sp,
        fontFeatureSettings = "tnum"
    ),
    pageTitle = TextStyle(
        fontFamily = onest,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.60).sp,
        fontFeatureSettings = "case"
    ),
    kpiTile = TextStyle(
        fontFamily = onest,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.40).sp,
        fontFeatureSettings = "tnum"
    ),
    sectionTitle = TextStyle(
        fontFamily = onest,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.25).sp
    ),
    bentoTitle = TextStyle(
        fontFamily = onest,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.1.sp
    ),
    cardTitle = TextStyle(
        fontFamily = onest,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.05.sp
    ),
    bodySynopsis = TextStyle(
        fontFamily = onest,
        fontWeight = FontWeight.Normal,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.15.sp
    ),
    uiLabel = TextStyle(
        fontFamily = onest,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = "tnum"
    ),
    metadata = TextStyle(
        fontFamily = onest,
        fontWeight = FontWeight.Normal,
        fontSize = 17.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp,
        fontFeatureSettings = "tnum"
    ),
    microCaption = TextStyle(
        fontFamily = onest,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = "tnum"
    ),
    monoTech = TextStyle(
        fontFamily = geistMono,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = "tnum, case"
    )
)

/**
 * Loads the Onest font family using static TTF resources (400, 500, 600).
 */
@Composable
fun rememberOnestFontFamily(): FontFamily {
    val regular = Font(Res.font.onest_regular, FontWeight.Normal)
    val medium = Font(Res.font.onest_medium, FontWeight.Medium)
    val semiBold = Font(Res.font.onest_semibold, FontWeight.SemiBold)
    return remember(regular, medium, semiBold) {
        FontFamily(regular, medium, semiBold)
    }
}

/**
 * Loads the Geist Mono font family using static TTF resources (400, 500).
 */
@Composable
fun rememberGeistMonoFontFamily(): FontFamily {
    val regular = Font(Res.font.geist_mono_regular, FontWeight.Normal)
    val medium = Font(Res.font.geist_mono_medium, FontWeight.Medium)
    return remember(regular, medium) {
        FontFamily(regular, medium)
    }
}

/**
 * Remembers the application typography configured with Onest and Geist Mono fonts.
 */
@Composable
fun rememberAvalonTypography(isTv: Boolean = false): AvalonTypography {
    val onest = rememberOnestFontFamily()
    val geistMono = rememberGeistMonoFontFamily()
    return remember(isTv, onest, geistMono) {
        if (isTv) {
            createAvalonTypographyTv(onest, geistMono)
        } else {
            createAvalonTypographyDesktop(onest, geistMono)
        }
    }
}

val AvalonTypographyDesktop = createAvalonTypographyDesktop()
val AvalonTypographyTv = createAvalonTypographyTv()

val LocalAvalonTypography = staticCompositionLocalOf { AvalonTypographyDesktop }
