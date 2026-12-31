package com.focusguard.app.ui.theme

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.data.prefs.ThemeMode

// Opal-inspired pure-black + iridescent milestone palette
val OpalMint = Color(0xFF8CFFDD)
val OpalLilac = Color(0xFFE2C9FF)
val OpalSky = Color(0xFFA9CBFF)
val OpalViolet = Color(0xFFB39AFF)
val OpalLime = Color(0xFFD4FF9C)
val OpalCyan = Color(0xFF9EF9FF)
val OpalSolar = Color(0xFFEDFF4A)
val OpalPeach = Color(0xFFFFD6AA)
val OpalRose = Color(0xFFFF8C94)

// Semantic status colors
val FocusTeal: Color
    @Composable get() = if (LocalIsDarkTheme.current) OpalMint else Color(0xFF0A8767)
val FocusAmber: Color
    @Composable get() = if (LocalIsDarkTheme.current) Color(0xFFFFD27D) else Color(0xFFC27803)
val FocusCoral: Color
    @Composable get() = if (LocalIsDarkTheme.current) OpalRose else Color(0xFFD93848)

val ClassicHairline: Color
    @Composable get() = if (LocalIsDarkTheme.current) Color(0x18FFFFFF) else Color(0x14000000)

@Composable
fun classicCardBorder(): BorderStroke = BorderStroke(
    width = 1.dp,
    brush = if (LocalIsDarkTheme.current) {
        Brush.verticalGradient(listOf(Color(0x2EFFFFFF), Color(0x0DFFFFFF), Color(0x06FFFFFF)))
    } else {
        Brush.verticalGradient(listOf(Color(0x1F000000), Color(0x0E000000)))
    }
)

@Composable
fun opalHeroBrush(): Brush = Brush.linearGradient(listOf(OpalLilac, OpalMint))

@Composable
fun opalPrismBrush(): Brush = Brush.linearGradient(listOf(OpalSky, OpalViolet))

@Composable
fun opalEnergyBrush(): Brush = Brush.linearGradient(listOf(OpalLime, OpalCyan))

@Composable
fun opalWarnBrush(): Brush = Brush.linearGradient(listOf(OpalPeach, OpalRose))

val LocalIsDarkTheme = staticCompositionLocalOf { true }

private val OpalLightColors = lightColorScheme(
    primary = Color(0xFF0A0A0D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEBEBF0),
    onPrimaryContainer = Color(0xFF0A0A0D),
    secondary = Color(0xFF0A8767),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0F7F0),
    onSecondaryContainer = Color(0xFF063A2C),
    tertiary = Color(0xFF6B4EFF),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF0A0A0D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0A0A0D),
    surfaceVariant = Color(0xFFF2F2F6),
    onSurfaceVariant = Color(0xFF6C6C73),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F5F8),
    surfaceContainer = Color(0xFFEFEFF4),
    surfaceContainerHigh = Color(0xFFE7E7EE),
    surfaceContainerHighest = Color(0xFFDDDDE6),
    outline = Color(0xFF9898A2),
    outlineVariant = Color(0x1A000000),
    error = Color(0xFFD93848),
    errorContainer = Color(0xFFFFE5E8),
    onErrorContainer = Color(0xFF5C0C16)
)

private val OpalDarkColors = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF1F1F24),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = OpalMint,
    onSecondary = Color(0xFF001A12),
    secondaryContainer = Color(0xFF10241E),
    onSecondaryContainer = OpalMint,
    tertiary = OpalViolet,
    onTertiary = Color(0xFF160E30),
    background = Color(0xFF000000),        // Pure AMOLED black
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF17171B),
    onSurfaceVariant = Color(0xFF9A9AA3),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF111114), // Elevated dark glass
    surfaceContainer = Color(0xFF17171C),
    surfaceContainerHigh = Color(0xFF1F1F26),
    surfaceContainerHighest = Color(0xFF282832),
    outline = Color(0xFF5C5C66),
    outlineVariant = Color(0x18FFFFFF),    // Specular 1px hairline
    error = OpalRose,
    errorContainer = Color(0xFF2C1215),
    onErrorContainer = Color(0xFFFFD6DA)
)

private val OpalTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 54.sp,
        lineHeight = 56.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-2.2).sp,
        fontFeatureSettings = "tnum"
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 38.sp,
        lineHeight = 42.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-1.4).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 30.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-1.1).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.5).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 18.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
        fontFeatureSettings = "tnum"
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum"
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal,
        fontFeatureSettings = "tnum"
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum"
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp
    )
)

@Composable
fun FocusGuardTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        darkTheme -> OpalDarkColors
        else -> OpalLightColors
    }

    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = OpalTypography,
            content = content
        )
    }
}
