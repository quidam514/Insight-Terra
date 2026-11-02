package com.vasyl.survivalai.core.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.pow

val AppBackground = Color(0xFF121315)
val AppSurface = Color(0xFF18191C)
val AppRaised = Color(0xFF1F2023)
val AppBorder = Color(0xFF2A2C30)
val AppText = Color(0xFFE8E9EB)
val AppTextSecondary = Color(0xFFA3A6AD)
val AppAccent = Color(0xFF5DBB9A)
val AppOnAccent = Color(0xFF0B1410)
val AppWarning = Color(0xFFD9A441)
val AppDanger = Color(0xFFE0605F)

/** WCAG 2.x contrast ratio between two opaque colours, from 1.0 to 21.0. */
internal fun contrastRatio(foreground: Color, background: Color): Double {
    val a = relativeLuminance(foreground)
    val b = relativeLuminance(background)
    return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
}

private fun relativeLuminance(color: Color): Double {
    fun channel(value: Float): Double {
        val v = value.toDouble()
        return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
}

// Legacy names below are aliases onto the calm tokens above and are removed in the last task.
val TerraBgBase = AppBackground
val TerraBgSurface1 = AppSurface
val TerraBgSurface2 = AppRaised
val TerraBgSurface3 = AppRaised
val TerraBgMidnight = AppBackground
val TerraBgForest = AppBackground

val TerraBase = TerraBgBase
val TerraSurface = TerraBgSurface1
val TerraSurface2 = TerraBgSurface2
val TerraSurface3 = TerraBgSurface3
val TerraBorder = AppBorder
val TerraBorderSubtle = AppBorder

val TerraAccent = AppAccent
val TerraAccentDim = AppRaised
val TerraAccentRing = AppBorder
val TerraAccentTealDim = AppRaised
val TerraAccentGlow = AppRaised

val TerraWarn = AppWarning
val TerraWarnDim = AppRaised
val TerraWarnRing = AppBorder

val TerraDanger = AppDanger
val TerraDangerDim = AppRaised
val TerraDangerRing = AppBorder

val TerraInfo = AppTextSecondary
val TerraInfoDim = AppRaised
val TerraInfoRing = AppBorder
val TerraPurple = AppTextSecondary
val TerraPurpleDim = AppRaised
val TerraPurpleRing = AppBorder
val TerraGold = AppTextSecondary
val TerraGoldDim = AppRaised
val TerraGoldRing = AppBorder

val TerraTextPrimary = AppText
val TerraTextSecondary = AppTextSecondary
val TerraTextMuted = AppTextSecondary
val TerraOnAccent = AppOnAccent
val TerraLogoGradientStart = AppAccent
val TerraLogoGradientEnd = AppAccent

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


val DarkColors = darkColorScheme(
    primary = AppAccent,
    onPrimary = AppOnAccent,
    primaryContainer = AppRaised,
    onPrimaryContainer = AppText,
    inversePrimary = AppAccent,
    secondary = AppTextSecondary,
    onSecondary = AppOnAccent,
    secondaryContainer = AppRaised,
    onSecondaryContainer = AppText,
    tertiary = AppAccent,
    onTertiary = AppOnAccent,
    tertiaryContainer = AppRaised,
    onTertiaryContainer = AppText,
    background = AppBackground,
    onBackground = AppText,
    surface = AppSurface,
    onSurface = AppText,
    surfaceVariant = AppRaised,
    onSurfaceVariant = AppTextSecondary,
    surfaceTint = AppSurface,
    inverseSurface = AppText,
    inverseOnSurface = AppBackground,
    error = AppDanger,
    onError = AppOnAccent,
    errorContainer = AppRaised,
    onErrorContainer = AppDanger,
    outline = AppBorder,
    outlineVariant = AppBorder,
    surfaceDim = AppBackground,
    surfaceBright = AppRaised,
    surfaceContainerLowest = AppBackground,
    surfaceContainerLow = AppSurface,
    surfaceContainer = AppSurface,
    surfaceContainerHigh = AppRaised,
    surfaceContainerHighest = AppRaised,
)