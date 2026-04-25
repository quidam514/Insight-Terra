package com.vasyl.survivalai.core.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

val TerraBase = Color(0xFF080E1A)
val TerraSurface = Color(0xFF0C1526)
val TerraSurface2 = Color(0xFF0E1B2C)
val TerraBorder = Color(0xFF162033)
val TerraBorderSubtle = Color(0xFF0E1B2C)

val TerraAccent = Color(0xFF38C9A8)
val TerraAccentDim = Color(0x1A38C9A8)
val TerraAccentRing = Color(0x3338C9A8)

val TerraWarn = Color(0xFFD4A844)
val TerraWarnDim = Color(0x1AD4A844)
val TerraWarnRing = Color(0x33D4A844)

val TerraDanger = Color(0xFFE05252)
val TerraDangerDim = Color(0x1AE05252)
val TerraDangerRing = Color(0x33E05252)

val TerraInfo = Color(0xFF4A9FD4)
val TerraInfoDim = Color(0x1A4A9FD4)
val TerraInfoRing = Color(0x334A9FD4)

val TerraTextPrimary = Color(0xFFF0F4F8)
val TerraTextSecondary = Color(0xFF8AA0C0)
val TerraTextMuted = Color(0xFF2A4060)
val TerraOnAccent = Color(0xFF021014)
val TerraLogoGradientStart = Color(0xFF0D3B6E)
val TerraLogoGradientEnd = Color(0xFF1A6A8A)

val BgDeep = TerraBase
val BgCard = TerraSurface
val BgCardElevated = TerraSurface2
val BgCardAccent = TerraSurface2

val AccentTeal = TerraAccent
val AccentTealDim = TerraAccentDim
val AccentTealMuted = TerraAccentRing

val AccentAmber = TerraWarn
val AccentAmberDim = TerraWarnDim

val AccentRed = TerraDanger
val AccentRedDim = TerraDangerDim

val AccentGreen = Color(0xFF2ECC8F)
val AccentGreenDim = Color(0x1A2ECC8F)

val TextPrimary = TerraTextPrimary
val TextSecondary = TerraTextSecondary
val TextMuted = TerraTextMuted

val BorderSubtle = TerraBorder
val BorderAccent = TerraAccentRing

val ConsoleSurfaceDim = BgDeep
val ConsoleSurface = BgCard
val ConsoleSurfaceLow = BgCard
val ConsoleSurfaceHigh = BgCardElevated
val ConsoleSurfaceHighest = BgCardElevated
val ConsoleSurfaceLowest = BgDeep
val ConsolePrimary = AccentTeal
val ConsolePrimaryBright = AccentTeal
val ConsoleSecondary = TextSecondary
val ConsoleTertiary = AccentGreen
val ConsoleOnDark = TextPrimary
val ConsoleOutline = BorderSubtle
val ConsoleOutlineSoft = TextMuted
val ConsoleVariant = TextSecondary
val ConsoleError = AccentRed

val LightColors = lightColorScheme(
    primary = AccentTeal,
    onPrimary = Color(0xFF0A1A17),
    secondary = TextSecondary,
    onSecondary = Color(0xFF0D131A),
    tertiary = AccentGreen,
    onTertiary = Color(0xFF10261B),
    background = BgDeep,
    onBackground = TextPrimary,
    surface = BgCard,
    onSurface = TextPrimary,
    surfaceVariant = BgCardElevated,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    error = AccentRed,
)

val DarkColors = darkColorScheme(
    primary = AccentTeal,
    onPrimary = Color(0xFF0A1A17),
    secondary = TextSecondary,
    onSecondary = Color(0xFF0D131A),
    tertiary = AccentGreen,
    onTertiary = Color(0xFF10261B),
    background = BgDeep,
    onBackground = TextPrimary,
    surface = BgCard,
    onSurface = TextPrimary,
    surfaceVariant = BgCardElevated,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    error = AccentRed,
)
