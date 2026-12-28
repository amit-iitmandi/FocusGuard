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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.data.prefs.ThemeMode

// Classic editorial accent colors (refined for both Light parchment & Dark obsidian)
val FocusSageLight = Color(0xFF1F5B4A)
val FocusSageDark = Color(0xFF79B7A2)
val FocusBrassLight = Color(0xFFA67422)
val FocusBrassDark = Color(0xFFD1B06F)
val FocusOxbloodLight = Color(0xFFA43B2E)
val FocusOxbloodDark = Color(0xFFE07A6B)

// Backward-compatible semantic aliases
val FocusTeal: Color
    @Composable get() = if (LocalIsDarkTheme.current) FocusSageDark else FocusSageLight
val FocusAmber: Color
    @Composable get() = if (LocalIsDarkTheme.current) FocusBrassDark else FocusBrassLight
val FocusCoral: Color
    @Composable get() = if (LocalIsDarkTheme.current) FocusOxbloodDark else FocusOxbloodLight

val ClassicHairline: Color
    @Composable get() = MaterialTheme.colorScheme.outlineVariant

@Composable
fun classicCardBorder(): BorderStroke = BorderStroke(1.dp, ClassicHairline)

val LocalIsDarkTheme = staticCompositionLocalOf { false }

private val ClassicLightColors = lightColorScheme(
    primary = Color(0xFF1F4B3F),           // Deep British racing / forest pine
    onPrimary = Color(0xFFFCFBF7),
    primaryContainer = Color(0xFFE1ECE7),
    onPrimaryContainer = Color(0xFF102A22),
    secondary = Color(0xFF8C6629),         // Burnished antique brass
    onSecondary = Color(0xFFFCFBF7),
    secondaryContainer = Color(0xFFF3E9D6),
    onSecondaryContainer = Color(0xFF2E2009),
    tertiary = Color(0xFFA43B2E),          // Classic oxblood / terracotta
    onTertiary = Color(0xFFFCFBF7),
    background = Color(0xFFF5F2EA),        // Warm archival parchment
    onBackground = Color(0xFF1B1D1B),      // Deep obsidian ink
    surface = Color(0xFFF5F2EA),
    onSurface = Color(0xFF1B1D1B),
    surfaceVariant = Color(0xFFEAE5D9),
    onSurfaceVariant = Color(0xFF5C5D56),  // Warm pewter slate
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFCFBF7), // Crisp warm ivory cards
    surfaceContainer = Color(0xFFEEEAE0),
    surfaceContainerHigh = Color(0xFFE6E1D5),
    surfaceContainerHighest = Color(0xFFDCD6C8),
    outline = Color(0xFF8A877D),
    outlineVariant = Color(0xFFE0DBD0),    // Delicate hairline border
    error = Color(0xFFA43B2E),
    errorContainer = Color(0xFFF7E4E1),
    onErrorContainer = Color(0xFF4F1610)
)

private val ClassicDarkColors = darkColorScheme(
    primary = Color(0xFFC9A96E),           // Champagne brass gold
    onPrimary = Color(0xFF1B160B),
    primaryContainer = Color(0xFF312A1C),
    onPrimaryContainer = Color(0xFFF1E2C4),
    secondary = Color(0xFF79B7A2),         // Muted heritage sage
    onSecondary = Color(0xFF0A241C),
    secondaryContainer = Color(0xFF1E332C),
    onSecondaryContainer = Color(0xFFCBEADF),
    tertiary = Color(0xFFE07A6B),          // Soft terracotta
    onTertiary = Color(0xFF3A120C),
    background = Color(0xFF121311),        // Matte espresso obsidian
    onBackground = Color(0xFFECE8DF),      // Warm bone white
    surface = Color(0xFF121311),
    onSurface = Color(0xFFECE8DF),
    surfaceVariant = Color(0xFF232622),
    onSurfaceVariant = Color(0xFFA19E95),  // Muted warm stone
    surfaceContainerLowest = Color(0xFF0D0E0C),
    surfaceContainerLow = Color(0xFF191B18), // Smoked slate cards
    surfaceContainer = Color(0xFF1F221E),
    surfaceContainerHigh = Color(0xFF262A25),
    surfaceContainerHighest = Color(0xFF2F332E),
    outline = Color(0xFF78766E),
    outlineVariant = Color(0xFF2E322C),    // Subtle dark hairline
    error = Color(0xFFE07A6B),
    errorContainer = Color(0xFF3B1B17),
    onErrorContainer = Color(0xFFF8D6D1)
)

private val ClassicTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = (-0.3).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 23.sp,
        lineHeight = 29.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum"
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.1.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontFeatureSettings = "tnum"
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        fontFeatureSettings = "tnum"
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontFeatureSettings = "tnum"
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.1.sp
    )
)

@Composable
fun FocusGuardTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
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
        darkTheme -> ClassicDarkColors
        else -> ClassicLightColors
    }

    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ClassicTypography,
            content = content
        )
    }
}
