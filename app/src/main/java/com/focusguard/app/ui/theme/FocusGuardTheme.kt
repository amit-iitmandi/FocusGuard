package com.focusguard.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.focusguard.app.data.prefs.ThemeMode

val FocusTeal = Color(0xFF12B886)
val FocusAmber = Color(0xFFF08C00)
val FocusCoral = Color(0xFFE03131)

private val LightColors = lightColorScheme(
    primary = Color(0xFF3352CC),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCE2FF),
    onPrimaryContainer = Color(0xFF0A1B66),
    secondary = Color(0xFF0E8F69),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC5F4E2),
    onSecondaryContainer = Color(0xFF002116),
    tertiary = Color(0xFFD96B27),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF4F6FB),
    onBackground = Color(0xFF151926),
    surface = Color(0xFFF4F6FB),
    onSurface = Color(0xFF151926),
    surfaceVariant = Color(0xFFE3E7F2),
    onSurfaceVariant = Color(0xFF474E61),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFCFDFF),
    surfaceContainer = Color(0xFFEDF0F7),
    surfaceContainerHigh = Color(0xFFE6EAF3),
    surfaceContainerHighest = Color(0xFFDFE4EF),
    outline = Color(0xFF72798C),
    outlineVariant = Color(0xFFCBD1E0),
    error = Color(0xFFCC2B2B)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8FA7FF),
    onPrimary = Color(0xFF0C2377),
    primaryContainer = Color(0xFF1F3899),
    onPrimaryContainer = Color(0xFFDCE2FF),
    secondary = Color(0xFF53E0B2),
    onSecondary = Color(0xFF003827),
    secondaryContainer = Color(0xFF00523A),
    onSecondaryContainer = Color(0xFFC5F4E2),
    tertiary = Color(0xFFFFB68B),
    onTertiary = Color(0xFF522300),
    background = Color(0xFF0F131E),
    onBackground = Color(0xFFE2E6F2),
    surface = Color(0xFF0F131E),
    onSurface = Color(0xFFE2E6F2),
    surfaceVariant = Color(0xFF262D40),
    onSurfaceVariant = Color(0xFFBFC6D9),
    surfaceContainerLowest = Color(0xFF0A0D16),
    surfaceContainerLow = Color(0xFF161B2A),
    surfaceContainer = Color(0xFF1C2234),
    surfaceContainerHigh = Color(0xFF232B40),
    surfaceContainerHighest = Color(0xFF2C344D),
    outline = Color(0xFF8991A6),
    outlineVariant = Color(0xFF394158),
    error = Color(0xFFFFB4AB)
)

private val FocusTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 36.sp,
        lineHeight = 42.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-1).sp
    ),
    headlineLarge = TextStyle(
        fontSize = 28.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.25).sp
    ),
    titleLarge = TextStyle(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 15.5.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontSize = 13.5.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun FocusGuardTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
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
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FocusTypography,
        content = content
    )
}
