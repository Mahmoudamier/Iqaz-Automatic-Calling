package com.ranna.callingassistant.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ranna.callingassistant.domain.model.AppLanguage
import com.ranna.callingassistant.i18n.LocalAppLanguage
import com.ranna.callingassistant.i18n.LocalStrings
import com.ranna.callingassistant.i18n.appStrings

val RannaTeal = Color(0xFF0F6B5C)
val RannaTealDeep = Color(0xFF0A4A40)
val RannaMint = Color(0xFF8DE3D0)
val RannaTerracotta = Color(0xFFC96F4A)
val RannaAmber = Color(0xFFD99A2B)
val RannaInCallTop = Color(0xFF0B4A40)
val RannaInCallBottom = Color(0xFF071A17)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F6B5C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCDEFE6),
    onPrimaryContainer = Color(0xFF063E35),
    secondary = Color(0xFFC0643F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFE2D4),
    onSecondaryContainer = Color(0xFF4A1F0E),
    tertiary = Color(0xFFB17A16),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE7BE),
    onTertiaryContainer = Color(0xFF3B2800),
    background = Color(0xFFF5F7F4),
    onBackground = Color(0xFF15211E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF15211E),
    surfaceVariant = Color(0xFFEAF0EC),
    onSurfaceVariant = Color(0xFF52615C),
    outline = Color(0xFFC6D2CC),
    outlineVariant = Color(0xFFE1E9E4),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7FAF7),
    surfaceContainer = Color(0xFFF0F4F0),
    surfaceContainerHigh = Color(0xFFEAF0EB),
    surfaceContainerHighest = Color(0xFFE4EBE6),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7ADCC5),
    onPrimary = Color(0xFF00382E),
    primaryContainer = Color(0xFF0B4F44),
    onPrimaryContainer = Color(0xFFA5F2DF),
    secondary = Color(0xFFF2B08E),
    onSecondary = Color(0xFF5A2A14),
    secondaryContainer = Color(0xFF6E3A22),
    onSecondaryContainer = Color(0xFFFFDBCA),
    tertiary = Color(0xFFF0C36A),
    onTertiary = Color(0xFF402D00),
    tertiaryContainer = Color(0xFF5C4200),
    onTertiaryContainer = Color(0xFFFFE7BE),
    background = Color(0xFF0C1311),
    onBackground = Color(0xFFE2ECE8),
    surface = Color(0xFF131D1A),
    onSurface = Color(0xFFE2ECE8),
    surfaceVariant = Color(0xFF1E2A26),
    onSurfaceVariant = Color(0xFFA9BAB4),
    outline = Color(0xFF3E4E48),
    outlineVariant = Color(0xFF26332F),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    surfaceContainerLowest = Color(0xFF0A100E),
    surfaceContainerLow = Color(0xFF111A18),
    surfaceContainer = Color(0xFF16211E),
    surfaceContainerHigh = Color(0xFF1B2824),
    surfaceContainerHighest = Color(0xFF202D29),
)

private val RannaTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.6).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.3).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 23.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.2.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.3.sp,
    ),
)

/**
 * Arabic script is cursive: negative or positive letter spacing breaks the joined
 * glyph shaping on some devices, so every style is reset to zero spacing and a
 * slightly taller line height for the descenders.
 */
private fun TextStyle.forArabic(): TextStyle = copy(
    letterSpacing = 0.sp,
    lineHeight = (fontSize.value * 1.5f).sp,
)

private val RannaArabicTypography = Typography(
    displayLarge = RannaTypography.displayLarge.forArabic(),
    displayMedium = RannaTypography.displayMedium.forArabic(),
    displaySmall = RannaTypography.displaySmall.forArabic(),
    headlineLarge = RannaTypography.headlineLarge.forArabic(),
    headlineMedium = RannaTypography.headlineMedium.forArabic(),
    headlineSmall = RannaTypography.headlineSmall.forArabic(),
    titleLarge = RannaTypography.titleLarge.forArabic(),
    titleMedium = RannaTypography.titleMedium.forArabic(),
    titleSmall = RannaTypography.titleSmall.forArabic(),
    bodyLarge = RannaTypography.bodyLarge.forArabic(),
    bodyMedium = RannaTypography.bodyMedium.forArabic(),
    bodySmall = RannaTypography.bodySmall.forArabic(),
    labelLarge = RannaTypography.labelLarge.forArabic(),
    labelMedium = RannaTypography.labelMedium.forArabic(),
    labelSmall = RannaTypography.labelSmall.forArabic(),
)

@Composable
fun RannaTheme(
    language: AppLanguage = LocalAppLanguage.current,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalAppLanguage provides language,
        LocalStrings provides appStrings(language),
        LocalLayoutDirection provides if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = if (language.isRtl) RannaArabicTypography else RannaTypography,
            content = content,
        )
    }
}
