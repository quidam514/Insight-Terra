package com.vasyl.survivalai.core.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

val TerraBgBase = Color(0xFF13161C)
val TerraBgSurface1 = Color(0xFF181C25)
val TerraBgSurface2 = Color(0xFF1E2330)
val TerraBgSurface3 = Color(0xFF232A3A)
val TerraBgMidnight = Color(0xFF0D1420)
val TerraBgForest = Color(0xFF0E1A18)

val TerraBase = TerraBgBase
val TerraSurface = TerraBgSurface1
val TerraSurface2 = TerraBgSurface2
val TerraSurface3 = TerraBgSurface3
val TerraBorder = Color(0x17FFFFFF)
val TerraBorderSubtle = Color(0x0FFFFFFF)

val TerraAccent = Color(0xFF00E5A0)
val TerraAccentDim = Color(0x2600E5A0)
val TerraAccentRing = Color(0x4D00E5A0)
val TerraAccentTealDim = Color(0xFF00B07A)
val TerraAccentGlow = Color(0x2E00E5A0)

val TerraWarn = Color(0xFFF5A623)
val TerraWarnDim = Color(0x26F5A623)
val TerraWarnRing = Color(0x40F5A623)

val TerraDanger = Color(0xFFFF4D6D)
val TerraDangerDim = Color(0x21FF4D6D)
val TerraDangerRing = Color(0x4DFF4D6D)

val TerraInfo = Color(0xFF3B9EFF)
val TerraInfoDim = Color(0x263B9EFF)
val TerraInfoRing = Color(0x403B9EFF)
val TerraPurple = Color(0xFF9B6DFF)
val TerraPurpleDim = Color(0x269B6DFF)
val TerraPurpleRing = Color(0x409B6DFF)
val TerraGold = Color(0xFFE8C56A)
val TerraGoldDim = Color(0x1FE8C56A)
val TerraGoldRing = Color(0x40E8C56A)

val TerraTextPrimary = Color(0xFFE8EDF5)
val TerraTextSecondary = Color(0xFF8A94A8)
val TerraTextMuted = Color(0xFF7F8AA3)
val TerraOnAccent = Color(0xFF001A12)
val TerraLogoGradientStart = Color(0xFF00E5A0)
val TerraLogoGradientEnd = Color(0xFF00C4B4)

val BgDeep = TerraBgBase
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

val AccentGreen = TerraAccent
val AccentGreenDim = TerraAccentDim
val AccentBlue = TerraInfo
val AccentBlueDim = TerraInfoDim
val AccentPurple = TerraPurple
val AccentPurpleDim = TerraPurpleDim
val AccentGold = TerraGold
val AccentGoldDim = TerraGoldDim

val TextPrimary = TerraTextPrimary
val TextSecondary = TerraTextSecondary
val TextMuted = TerraTextMuted

val BorderSubtle = TerraBorderSubtle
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
