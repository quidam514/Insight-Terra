@file:Suppress("MagicNumber")

package com.vasyl.survivalai.core.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.pow

// Palette drawn from the logo: night-blue backgrounds, a cyan road and the green of "TERRA".
val AppBackground = Color(0xFF070D14)
val AppBackgroundDeep = Color(0xFF0C1520)
val AppSurface = Color(0xFF101C28)
val AppRaised = Color(0xFF152433)
val AppBorder = Color(0xFF1E3442)
val AppText = Color(0xFFE8F4F8)
val AppTextSecondary = Color(0xFF9DB4BF)
val AppAccent = Color(0xFF3FD6E8)
val AppAccentSecondary = Color(0xFF5FB58A)
val AppOnAccent = Color(0xFF031318)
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
