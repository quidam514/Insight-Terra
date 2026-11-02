@file:Suppress("MagicNumber")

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
