package com.vasyl.survivalai.core.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

val BgDeep = Color(0xFF0B0F18)
val BgCard = Color(0xFF131926)
val BgCardElevated = Color(0xFF1C2435)
val BgCardAccent = Color(0xFF0E1E2C)

val AccentTeal = Color(0xFF00E5C8)
val AccentTealDim = Color(0x1A00E5C8)
val AccentTealMuted = Color(0x4000E5C8)

val AccentAmber = Color(0xFFF59E0B)
val AccentAmberDim = Color(0x1AF59E0B)

val AccentRed = Color(0xFFEF4444)
val AccentRedDim = Color(0x1AEF4444)

val AccentGreen = Color(0xFF2ECC8F)
val AccentGreenDim = Color(0x1A2ECC8F)

val TextPrimary = Color(0xFFE8EAED)
val TextSecondary = Color(0xFF8B95A5)
val TextMuted = Color(0xFF4A5468)

val BorderSubtle = Color(0xFF1E2A3C)
val BorderAccent = Color(0x3000E5C8)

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
