@file:Suppress("MagicNumber")

package com.vasyl.survivalai.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.vasyl.survivalai.core.ui.R

@OptIn(ExperimentalTextApi::class)
private val InterFamily = FontFamily(
    Font(
        R.font.inter_variable,
        FontWeight.Light,
        variationSettings = FontVariation.Settings(FontVariation.weight(300)),
    ),
    Font(R.font.inter_variable, FontWeight.Normal),
    Font(R.font.inter_variable, FontWeight.Medium),
    Font(R.font.inter_variable, FontWeight.SemiBold),
    Font(R.font.inter_variable, FontWeight.Bold),
)

val AppFontFamily = InterFamily

/** Monospace is reserved for coordinates, IDs and file sizes. */
val AppMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_bold, FontWeight.Medium),
)

private fun inter(weight: FontWeight, size: Int, lineHeight: Int) = TextStyle(
    fontFamily = InterFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
)

// One calm scale: 20 for titles, 16 for subtitles and body, 14 for secondary body, 12 for labels.
val AppTypography = Typography(
    displayLarge = inter(FontWeight.SemiBold, 20, 26),
    displayMedium = inter(FontWeight.SemiBold, 20, 26),
    displaySmall = inter(FontWeight.SemiBold, 20, 26),
    headlineMedium = inter(FontWeight.SemiBold, 20, 26),
    headlineSmall = inter(FontWeight.SemiBold, 20, 26),
    titleLarge = inter(FontWeight.SemiBold, 20, 26),
    titleMedium = inter(FontWeight.SemiBold, 16, 22),
    titleSmall = inter(FontWeight.Medium, 14, 20),
    bodyLarge = inter(FontWeight.Normal, 16, 24),
    bodyMedium = inter(FontWeight.Normal, 14, 20),
    bodySmall = inter(FontWeight.Normal, 12, 18),
    labelLarge = inter(FontWeight.Medium, 14, 20),
    labelMedium = inter(FontWeight.Medium, 12, 16),
    labelSmall = inter(FontWeight.Medium, 12, 16),
)
