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

private data class TypographyScaleSpec(
    val displaySize: Float,
    val displayLine: Float,
    val displaySpacing: Float,
    val kpiHeroSize: Float,
    val kpiHeroLine: Float,
    val kpiHeroSpacing: Float,
    val pageTitleSize: Float,
    val pageTitleLine: Float,
    val pageTitleSpacing: Float,
    val kpiTileSize: Float,
    val kpiTileLine: Float,
    val kpiTileSpacing: Float,
    val sectionSize: Float,
    val sectionLine: Float,
    val sectionSpacing: Float,
    val bentoSize: Float,
    val bentoLine: Float,
    val cardTitleSize: Float,
    val cardTitleLine: Float,
    val bodySize: Float,
    val bodyLine: Float,
    val uiLabelSize: Float,
    val uiLabelLine: Float,
    val metadataSize: Float,
    val metadataLine: Float,
    val microSize: Float,
    val microLine: Float,
    val microWeight: FontWeight
)

private val DesktopTypographySpec = TypographyScaleSpec(
    displaySize = 36f, displayLine = 40f, displaySpacing = -0.90f,
    kpiHeroSize = 32f, kpiHeroLine = 36f, kpiHeroSpacing = -0.64f,
    pageTitleSize = 24f, pageTitleLine = 28f, pageTitleSpacing = -0.48f,
    kpiTileSize = 22f, kpiTileLine = 28f, kpiTileSpacing = -0.33f,
    sectionSize = 18f, sectionLine = 24f, sectionSpacing = -0.20f,
    bentoSize = 15f, bentoLine = 20f,
    cardTitleSize = 15f, cardTitleLine = 20f,
    bodySize = 15f, bodyLine = 24f,
    uiLabelSize = 14f, uiLabelLine = 20f,
    metadataSize = 13f, metadataLine = 20f,
    microSize = 12f, microLine = 16f, microWeight = FontWeight.Normal
)

private val TvTypographySpec = TypographyScaleSpec(
    displaySize = 44f, displayLine = 48f, displaySpacing = -1.0f,
    kpiHeroSize = 40f, kpiHeroLine = 44f, kpiHeroSpacing = -0.80f,
    pageTitleSize = 32f, pageTitleLine = 36f, pageTitleSpacing = -0.60f,
    kpiTileSize = 28f, kpiTileLine = 32f, kpiTileSpacing = -0.40f,
    sectionSize = 24f, sectionLine = 28f, sectionSpacing = -0.25f,
    bentoSize = 18f, bentoLine = 24f,
    cardTitleSize = 20f, cardTitleLine = 24f,
    bodySize = 20f, bodyLine = 28f,
    uiLabelSize = 18f, uiLabelLine = 24f,
    metadataSize = 17f, metadataLine = 24f,
    microSize = 16f, microLine = 20f, microWeight = FontWeight.Medium
)

private fun buildHeadlineStyles(onest: FontFamily, spec: TypographyScaleSpec): List<TextStyle> = listOf(
    TextStyle(
        fontFamily = onest, fontWeight = FontWeight.SemiBold,
        fontSize = spec.displaySize.sp, lineHeight = spec.displayLine.sp,
        letterSpacing = spec.displaySpacing.sp, fontFeatureSettings = "case"
    ),
    TextStyle(
        fontFamily = onest, fontWeight = FontWeight.SemiBold,
        fontSize = spec.kpiHeroSize.sp, lineHeight = spec.kpiHeroLine.sp,
        letterSpacing = spec.kpiHeroSpacing.sp, fontFeatureSettings = "tnum"
    ),
    TextStyle(
        fontFamily = onest, fontWeight = FontWeight.SemiBold,
        fontSize = spec.pageTitleSize.sp, lineHeight = spec.pageTitleLine.sp,
        letterSpacing = spec.pageTitleSpacing.sp, fontFeatureSettings = "case"
    ),
    TextStyle(
        fontFamily = onest, fontWeight = FontWeight.SemiBold,
        fontSize = spec.kpiTileSize.sp, lineHeight = spec.kpiTileLine.sp,
        letterSpacing = spec.kpiTileSpacing.sp, fontFeatureSettings = "tnum"
    ),
    TextStyle(
        fontFamily = onest, fontWeight = FontWeight.SemiBold,
        fontSize = spec.sectionSize.sp, lineHeight = spec.sectionLine.sp,
        letterSpacing = spec.sectionSpacing.sp
    )
)

private fun buildBodyAndLabelStyles(
    onest: FontFamily,
    geistMono: FontFamily,
    spec: TypographyScaleSpec
): List<TextStyle> = listOf(
    TextStyle(
        fontFamily = onest, fontWeight = FontWeight.Medium,
        fontSize = spec.bentoSize.sp, lineHeight = spec.bentoLine.sp, letterSpacing = 0.1.sp
    ),
    TextStyle(
        fontFamily = onest, fontWeight = FontWeight.Medium,
        fontSize = spec.cardTitleSize.sp, lineHeight = spec.cardTitleLine.sp, letterSpacing = 0.05.sp
    ),
    TextStyle(
        fontFamily = onest, fontWeight = FontWeight.Normal,
        fontSize = spec.bodySize.sp, lineHeight = spec.bodyLine.sp, letterSpacing = 0.15.sp
    ),
    TextStyle(
        fontFamily = onest, fontWeight = FontWeight.Medium,
        fontSize = spec.uiLabelSize.sp, lineHeight = spec.uiLabelLine.sp,
        letterSpacing = 0.1.sp, fontFeatureSettings = "tnum"
    ),
    TextStyle(
        fontFamily = onest, fontWeight = FontWeight.Normal,
        fontSize = spec.metadataSize.sp, lineHeight = spec.metadataLine.sp,
        letterSpacing = 0.15.sp, fontFeatureSettings = "tnum"
    ),
    TextStyle(
        fontFamily = onest, fontWeight = spec.microWeight,
        fontSize = spec.microSize.sp, lineHeight = spec.microLine.sp,
        letterSpacing = 0.2.sp, fontFeatureSettings = "tnum"
    ),
    TextStyle(
        fontFamily = geistMono, fontWeight = FontWeight.Medium,
        fontSize = spec.microSize.sp, lineHeight = spec.microLine.sp,
        letterSpacing = 0.2.sp, fontFeatureSettings = "tnum, case"
    )
)

private fun buildTypographyFromSpec(
    onest: FontFamily,
    geistMono: FontFamily,
    spec: TypographyScaleSpec
): AvalonTypography {
    val headlines = buildHeadlineStyles(onest, spec)
    val bodyStyles = buildBodyAndLabelStyles(onest, geistMono, spec)
    return AvalonTypography(
        displayHero = headlines[0],
        kpiHero = headlines[1],
        pageTitle = headlines[2],
        kpiTile = headlines[3],
        sectionTitle = headlines[4],
        bentoTitle = bodyStyles[0],
        cardTitle = bodyStyles[1],
        bodySynopsis = bodyStyles[2],
        uiLabel = bodyStyles[3],
        metadata = bodyStyles[4],
        microCaption = bodyStyles[5],
        monoTech = bodyStyles[6]
    )
}

/**
 * Creates the Desktop / Web typography matrix with the specified font families.
 */
fun createAvalonTypographyDesktop(
    onest: FontFamily = FontFamily.Default,
    geistMono: FontFamily = FontFamily.Monospace
): AvalonTypography = buildTypographyFromSpec(onest, geistMono, DesktopTypographySpec)

/**
 * Creates the Smart TV 10-foot typography matrix with the specified font families (~30% optical boost).
 */
fun createAvalonTypographyTv(
    onest: FontFamily = FontFamily.Default,
    geistMono: FontFamily = FontFamily.Monospace
): AvalonTypography = buildTypographyFromSpec(onest, geistMono, TvTypographySpec)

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
