package com.advaitagranthaah.reader.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.advaitagranthaah.reader.R
import com.advaitagranthaah.reader.model.ReadingFont
import com.advaitagranthaah.reader.model.ReadingTheme

/**
 * Bundled Devanagari faces. The system face is used on macOS with Kohinoor
 * Devanagari for conjunct fidelity; bundling keeps Android's reading page in
 * the same family instead of whatever the OEM ships.
 */
val UiFontFamily = FontFamily(
    Font(R.font.noto_sans_devanagari, FontWeight.Normal),
    Font(R.font.noto_sans_devanagari, FontWeight.Medium),
    Font(R.font.noto_sans_devanagari, FontWeight.SemiBold),
    Font(R.font.noto_sans_devanagari, FontWeight.Bold)
)

val ScriptureFontFamily = FontFamily(
    Font(R.font.noto_serif_devanagari, FontWeight.Normal),
    Font(R.font.noto_serif_devanagari, FontWeight.Medium),
    Font(R.font.noto_serif_devanagari, FontWeight.SemiBold),
    Font(R.font.noto_serif_devanagari, FontWeight.Bold)
)

private val DevanagariPlatformStyle = PlatformTextStyle(includeFontPadding = true)
private val DevanagariLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None
)

private fun TextStyle.withDevanagariMetrics(): TextStyle = copy(
    platformStyle = DevanagariPlatformStyle,
    lineHeightStyle = DevanagariLineHeightStyle
)

private val BaseTypography = Typography()

/** Material type scale with Devanagari line metrics and the bundled UI face. */
/**
 * The whole interface, in whichever face the reader chose: the device's own
 * (the default, so the app reads like the phone) or the bundled serif. A
 * label, a chip and a heading are set in the same face as the page, so the
 * script looks the same everywhere instead of only in the body text.
 */
fun granthaTypography(uiFamily: FontFamily = UiFontFamily): Typography = Typography(
    displayLarge = BaseTypography.displayLarge.withDevanagariMetrics().copy(fontFamily = uiFamily),
    displayMedium = BaseTypography.displayMedium.withDevanagariMetrics().copy(fontFamily = uiFamily),
    displaySmall = BaseTypography.displaySmall.withDevanagariMetrics().copy(fontFamily = uiFamily),
    headlineLarge = BaseTypography.headlineLarge.withDevanagariMetrics().copy(fontFamily = uiFamily),
    headlineMedium = BaseTypography.headlineMedium.withDevanagariMetrics().copy(fontFamily = uiFamily),
    headlineSmall = BaseTypography.headlineSmall.withDevanagariMetrics().copy(fontFamily = uiFamily),
    titleLarge = BaseTypography.titleLarge.withDevanagariMetrics().copy(fontFamily = uiFamily),
    titleMedium = BaseTypography.titleMedium.withDevanagariMetrics().copy(fontFamily = uiFamily),
    titleSmall = BaseTypography.titleSmall.withDevanagariMetrics().copy(fontFamily = uiFamily),
    bodyLarge = BaseTypography.bodyLarge.withDevanagariMetrics().copy(fontFamily = uiFamily),
    bodyMedium = BaseTypography.bodyMedium.withDevanagariMetrics().copy(fontFamily = uiFamily),
    bodySmall = BaseTypography.bodySmall.withDevanagariMetrics().copy(fontFamily = uiFamily),
    labelLarge = BaseTypography.labelLarge.withDevanagariMetrics().copy(fontFamily = uiFamily),
    labelMedium = BaseTypography.labelMedium.withDevanagariMetrics().copy(fontFamily = uiFamily),
    labelSmall = BaseTypography.labelSmall.withDevanagariMetrics().copy(fontFamily = uiFamily)
)

/** The face the page is set in: the device's own, or the bundled serif. */
fun readingFontFamily(font: ReadingFont): FontFamily = when (font) {
    ReadingFont.SYSTEM -> FontFamily.Default
    ReadingFont.SERIF -> ScriptureFontFamily
}

/** The three layers of a verse, sized from the reader's text-size setting. */
fun scriptureMoolaStyle(
    size: Float,
    lineSpacing: Float,
    family: FontFamily = ScriptureFontFamily
): TextStyle = TextStyle(
    fontFamily = family,
    fontWeight = FontWeight.SemiBold,
    fontSize = (size + 1f).sp,
    lineHeight = (size * lineSpacing).sp
).withDevanagariMetrics()

fun scriptureProseStyle(
    size: Float,
    lineSpacing: Float,
    weight: FontWeight = FontWeight.Normal,
    family: FontFamily = ScriptureFontFamily
): TextStyle =
    TextStyle(
        fontFamily = family,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = (size * lineSpacing).sp
    ).withDevanagariMetrics()

fun scriptureTeekaStyle(
    size: Float,
    lineSpacing: Float,
    family: FontFamily = ScriptureFontFamily
): TextStyle = TextStyle(
    fontFamily = family,
    fontWeight = FontWeight.Normal,
    fontSize = (size - 1f).sp,
    lineHeight = (size * (lineSpacing - 0.05f)).sp
).withDevanagariMetrics()

/** Page and chrome colours for a reading theme, tuned by the sepia warmth. */
data class ReadingPalette(
    val page: Color,
    val surface: Color,
    val text: Color,
    val accent: Color,
    val muted: Color,
    val outline: Color
)

fun readingPalette(theme: ReadingTheme, sepiaWarmth: Float): ReadingPalette {
    val scheme = granthaColorScheme(theme, sepiaWarmth)
    return ReadingPalette(
        page = scheme.background,
        surface = scheme.surface,
        text = scheme.onSurface,
        accent = scheme.primary,
        muted = scheme.onSurfaceVariant,
        outline = scheme.outline
    )
}

/**
 * Auto follows the device: this is the only place that decides, so the page,
 * the chrome and the starting window cannot disagree. Everything else takes an
 * already-resolved theme, because [granthaColorScheme] reads SYSTEM as light.
 */
fun resolveReadingTheme(theme: ReadingTheme, systemIsDark: Boolean): ReadingTheme =
    if (theme != ReadingTheme.SYSTEM) {
        theme
    } else if (systemIsDark) {
        ReadingTheme.DARK
    } else {
        ReadingTheme.LIGHT
    }

/**
 * Material colour scheme for a reading theme. Kept here rather than in the
 * activity so the reader, the sheet and the library share one definition.
 */
fun granthaColorScheme(theme: ReadingTheme, sepiaWarmth: Float): ColorScheme = when (theme) {
    ReadingTheme.SYSTEM, ReadingTheme.LIGHT -> lightColorScheme(
        primary = Color(0xFF7B3F00),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFF5E6D3),
        onPrimaryContainer = Color(0xFF3E1F05),
        secondaryContainer = Color(0xFFEDE4D8),
        onSecondaryContainer = Color(0xFF1A1C1E),
        background = Color(0xFFF8F9FA),
        onBackground = Color(0xFF1A1C1E),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF1A1C1E),
        surfaceVariant = Color(0xFFECEEF1),
        onSurfaceVariant = Color(0xFF49454F),
        surfaceContainerLow = Color(0xFFFFFFFF),
        surfaceContainer = Color(0xFFF3F4F6),
        surfaceContainerHigh = Color(0xFFECEEF1)
    )

    ReadingTheme.SEPIA -> {
        val bg = lerp(Color(0xFFF6EFE2), Color(0xFFD3BE97), sepiaWarmth)
        val surf = lerp(Color(0xFFFCF8F0), Color(0xFFDFCCA8), sepiaWarmth)
        val surfHigh = lerp(Color(0xFFEDE4D3), Color(0xFFCBB68E), sepiaWarmth)
        lightColorScheme(
            primary = Color(0xFF8B4513),
            onPrimary = Color.White,
            primaryContainer = lerp(Color(0xFFF3E2C7), Color(0xFFD8BE92), sepiaWarmth),
            onPrimaryContainer = Color(0xFF3E1F05),
            secondaryContainer = lerp(Color(0xFFEBD9BD), Color(0xFFCDB489), sepiaWarmth),
            onSecondaryContainer = Color(0xFF2B2118),
            background = bg,
            onBackground = Color(0xFF2B2118),
            surface = surf,
            onSurface = Color(0xFF2B2118),
            surfaceVariant = surfHigh,
            onSurfaceVariant = Color(0xFF5D4B3B),
            surfaceContainerLow = surf,
            surfaceContainer = surf,
            surfaceContainerHigh = surfHigh,
            outline = Color(0xFF9C8671)
        )
    }

    ReadingTheme.DARK -> darkColorScheme(
        primary = Color(0xFFE0A96D),
        onPrimary = Color(0xFF2B1700),
        primaryContainer = Color(0xFF4A2E14),
        onPrimaryContainer = Color(0xFFF5DEC3),
        secondaryContainer = Color(0xFF35281C),
        onSecondaryContainer = Color(0xFFE6E1D6),
        background = Color(0xFF121212),
        onBackground = Color(0xFFE6E1D6),
        surface = Color(0xFF1E1E1E),
        onSurface = Color(0xFFE6E1D6),
        surfaceVariant = Color(0xFF2A2A2A),
        onSurfaceVariant = Color(0xFFB8B0A2),
        surfaceContainerLow = Color(0xFF1A1A1A),
        surfaceContainer = Color(0xFF1E1E1E),
        surfaceContainerHigh = Color(0xFF282828),
        outline = Color(0xFF5A534A)
    )
}

/**
 * A collection's accent, lifted on a dark page so a glyph or a count stays
 * legible. The accents themselves are ink colours, chosen for paper.
 */
fun readableAccent(accent: Color, scheme: ColorScheme): Color =
    if (scheme.background.luminance() < 0.5f) {
        lerp(accent, Color.White, 0.55f)
    } else {
        accent
    }

/** One spacing scale for bars, sheets and lists. */
object GranthaSpacing {
    val hairline = 1.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp

    /** Material's minimum interactive size; every touch target honours it. */
    val minTouch = 48.dp
}
