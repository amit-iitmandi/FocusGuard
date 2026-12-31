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

// FocusGuard Signature Palette: "Midnight Geode" (Dark) + "Sunlit Atelier" (Light)
val GeodeDeep = Color(0xFF071318)          // Ocean-midnight teal top
val GeodeMid = Color(0xFF091820)           // Velvet teal center
val GeodeBasalt = Color(0xFF070A0D)        // Deep volcanic basalt bottom
val GeodeGlass = Color(0xCC11222B)         // Smoked sea-glass card surface
val GeodeGold = Color(0xFFE8C68E)          // Champagne gold accent
val GeodeChampagne = Color(0xFFF4E4C1)     // Warm moonlight cream
val GeodeCopper = Color(0xFFE5987E)        // Burnished rose-copper
val GeodeSeafoam = Color(0xFF8BEAD3)       // Refracted seafoam mint

val AtelierAlabaster = Color(0xFFFBF9F5)   // Airy sunlit stone top
val AtelierStone = Color(0xFFF4F1EB)       // Soft warm gallery bottom
val AtelierForest = Color(0xFF0E4D45)      // Deep botanical forest-emerald
val AtelierForestDeep = Color(0xFF093530)
val AtelierBrass = Color(0xFF7F5B22)
val AtelierTerracotta = Color(0xFFB85D43)
val AtelierInk = Color(0xFF131B1E)

// Backward-compatible semantic aliases (mapped to the new blended palette)
val OpalMint = GeodeSeafoam
val OpalLilac = GeodeGold
val OpalSky = Color(0xFFA9CBFF)
val OpalViolet = Color(0xFFB39AFF)
val OpalLime = Color(0xFFD4FF9C)
val OpalCyan = Color(0xFF8BEAD3)
val OpalSolar = Color(0xFFF4E4C1)
val OpalPeach = Color(0xFFF0C4A4)
val OpalRose = GeodeCopper

val FocusTeal: Color
    @Composable get() = if (LocalIsDarkTheme.current) GeodeSeafoam else AtelierForest
val FocusAmber: Color
    @Composable get() = if (LocalIsDarkTheme.current) GeodeGold else AtelierBrass
val FocusCoral: Color
    @Composable get() = if (LocalIsDarkTheme.current) GeodeCopper else AtelierTerracotta

val ClassicHairline: Color
    @Composable get() = if (LocalIsDarkTheme.current) Color(0x28E8C68E) else Color(0x16131B1E)

@Composable
fun classicCardBorder(): BorderStroke = BorderStroke(
    width = 1.dp,
    brush = if (LocalIsDarkTheme.current) {
        Brush.verticalGradient(listOf(Color(0x38F5E0B9), Color(0x16E8C68E), Color(0x08FFFFFF)))
    } else {
        Brush.verticalGradient(listOf(Color(0x1E131B1E), Color(0x0D131B1E)))
    }
)

@Composable
fun signatureBackdropBrush(): Brush = if (LocalIsDarkTheme.current) {
    Brush.verticalGradient(listOf(GeodeDeep, GeodeMid, Color(0xFF091115), GeodeBasalt))
} else {
    Brush.verticalGradient(listOf(AtelierAlabaster, AtelierStone))
}

@Composable
fun signatureCardColor(): Color = if (LocalIsDarkTheme.current) {
    Color(0xB811232C)
} else {
    Color(0xE8FFFFFF)
}

@Composable
fun champagneGoldBrush(): Brush = Brush.linearGradient(
    listOf(GeodeChampagne, Color(0xFFE8B86D), Color(0xFFDF9B7B))
)

@Composable
fun forestCtaBrush(): Brush = Brush.linearGradient(
    listOf(AtelierForest, AtelierForestDeep)
)

@Composable
fun opalHeroBrush(): Brush = Brush.linearGradient(listOf(GeodeSeafoam, GeodeGold, GeodeCopper))

@Composable
fun opalPrismBrush(): Brush = Brush.linearGradient(listOf(GeodeSeafoam, GeodeChampagne))

@Composable
fun opalEnergyBrush(): Brush = Brush.linearGradient(listOf(GeodeSeafoam, Color(0xFFA9CBFF)))

@Composable
fun opalWarnBrush(): Brush = Brush.linearGradient(listOf(GeodeGold, GeodeCopper))

val LocalIsDarkTheme = staticCompositionLocalOf { true }

private val SunlitAtelierLightColors = lightColorScheme(
    primary = AtelierForest,
    onPrimary = GeodeChampagne,
    primaryContainer = Color(0xFFDCEBE7),
    onPrimaryContainer = AtelierForestDeep,
    secondary = AtelierBrass,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF4ECDE),
    onSecondaryContainer = Color(0xFF3E2B0D),
    tertiary = AtelierTerracotta,
    onTertiary = Color.White,
    background = AtelierStone,
    onBackground = AtelierInk,
    surface = AtelierStone,
    onSurface = AtelierInk,
    surfaceVariant = Color(0xFFEBE7DE),
    onSurfaceVariant = Color(0xFF5A6366),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF3EFE8),
    surfaceContainerHigh = Color(0xFFE9E4DA),
    surfaceContainerHighest = Color(0xFFDFD9CD),
    outline = Color(0xFF8C9496),
    outlineVariant = Color(0x1A131B1E),
    error = AtelierTerracotta,
    errorContainer = Color(0xFFF8E5DF),
    onErrorContainer = Color(0xFF5E2012)
)

private val MidnightGeodeDarkColors = darkColorScheme(
    primary = GeodeGold,
    onPrimary = Color(0xFF16110C),
    primaryContainer = Color(0xFF28241C),
    onPrimaryContainer = GeodeChampagne,
    secondary = GeodeSeafoam,
    onSecondary = Color(0xFF061E19),
    secondaryContainer = Color(0xFF0E2B2A),
    onSecondaryContainer = GeodeSeafoam,
    tertiary = GeodeCopper,
    onTertiary = Color(0xFF2A140F),
    background = GeodeBasalt,
    onBackground = Color(0xFFF5EFE6),
    surface = GeodeDeep,
    onSurface = Color(0xFFF5EFE6),
    surfaceVariant = Color(0xFF152831),
    onSurfaceVariant = Color(0xFFA7B4B8),
    surfaceContainerLowest = GeodeBasalt,
    surfaceContainerLow = Color(0xFF102028),
    surfaceContainer = Color(0xFF142731),
    surfaceContainerHigh = Color(0xFF1B313C),
    surfaceContainerHighest = Color(0xFF243D49),
    outline = Color(0xFF5E717A),
    outlineVariant = Color(0x28E8C68E),
    error = GeodeCopper,
    errorContainer = Color(0xFF331C18),
    onErrorContainer = Color(0xFFF7D4C9)
)

private val SignatureTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 54.sp,
        lineHeight = 56.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-2.0).sp,
        fontFeatureSettings = "tnum"
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 36.sp,
        lineHeight = 40.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = (-0.6).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 30.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-1.0).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 18.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
        fontFeatureSettings = "tnum"
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.15).sp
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
        fontSize = 10.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp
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
        darkTheme -> MidnightGeodeDarkColors
        else -> SunlitAtelierLightColors
    }

    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SignatureTypography,
            content = content
        )
    }
}
