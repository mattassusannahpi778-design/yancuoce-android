package com.yancuoce.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.yancuoce.app.data.prefs.ThemeMode

@Immutable
data class EditorialColors(
    val isDark: Boolean,
    val paperCanvas: Color,
    val paperElevated: Color,
    val paperRecessed: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val hairline: Color,
    val sealVermilion: Color,
    val sealVermilionSoft: Color,
    val prussianCobalt: Color,
    val prussianCobaltSoft: Color,
    val jadeMastery: Color,
    val jadeSoft: Color,
    val ochreCaution: Color,
    val ochreSoft: Color,
)

private val ArchivalPaperPalette = EditorialColors(
    isDark = false,
    paperCanvas = Color(0xFFF6F4EE),
    paperElevated = Color(0xFFFFFFFF),
    paperRecessed = Color(0xFFECE9E0),
    inkPrimary = Color(0xFF141518),
    inkSecondary = Color(0xFF4F545E),
    inkMuted = Color(0xFF7D828C),
    hairline = Color(0xFFDCD8CC),
    sealVermilion = Color(0xFFC02C20),
    sealVermilionSoft = Color(0xFFFBE9E7),
    prussianCobalt = Color(0xFF1A4B8C),
    prussianCobaltSoft = Color(0xFFE8F0FA),
    jadeMastery = Color(0xFF1F6E52),
    jadeSoft = Color(0xFFE5F4EE),
    ochreCaution = Color(0xFFB4690E),
    ochreSoft = Color(0xFFFBF2E4),
)

private val ObsidianInkstonePalette = EditorialColors(
    isDark = true,
    paperCanvas = Color(0xFF0E1014),
    paperElevated = Color(0xFF161920),
    paperRecessed = Color(0xFF1F232C),
    inkPrimary = Color(0xFFEFECE4),
    inkSecondary = Color(0xFFA5ABB6),
    inkMuted = Color(0xFF6F7682),
    hairline = Color(0xFF282D38),
    sealVermilion = Color(0xFFF05D4E),
    sealVermilionSoft = Color(0xFF331B1A),
    prussianCobalt = Color(0xFF6BA6EE),
    prussianCobaltSoft = Color(0xFF192638),
    jadeMastery = Color(0xFF4CC396),
    jadeSoft = Color(0xFF152C25),
    ochreCaution = Color(0xFFECA84D),
    ochreSoft = Color(0xFF302517),
)

val LocalEditorialColors = staticCompositionLocalOf { ArchivalPaperPalette }

val EditorialTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.6).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum",
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum",
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum",
    ),
)

@Composable
fun YanCuoCeTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val palette = if (useDark) ObsidianInkstonePalette else ArchivalPaperPalette

    val m3Scheme = if (useDark) {
        darkColorScheme(
            primary = palette.prussianCobalt,
            onPrimary = Color(0xFF0B1420),
            secondary = palette.sealVermilion,
            onSecondary = Color.White,
            tertiary = palette.jadeMastery,
            background = palette.paperCanvas,
            onBackground = palette.inkPrimary,
            surface = palette.paperElevated,
            onSurface = palette.inkPrimary,
            surfaceVariant = palette.paperRecessed,
            onSurfaceVariant = palette.inkSecondary,
            outline = palette.hairline,
            error = palette.sealVermilion,
        )
    } else {
        lightColorScheme(
            primary = palette.prussianCobalt,
            onPrimary = Color.White,
            secondary = palette.sealVermilion,
            onSecondary = Color.White,
            tertiary = palette.jadeMastery,
            background = palette.paperCanvas,
            onBackground = palette.inkPrimary,
            surface = palette.paperElevated,
            onSurface = palette.inkPrimary,
            surfaceVariant = palette.paperRecessed,
            onSurfaceVariant = palette.inkSecondary,
            outline = palette.hairline,
            error = palette.sealVermilion,
        )
    }

    CompositionLocalProvider(LocalEditorialColors provides palette) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = EditorialTypography,
            content = content,
        )
    }
}
