package com.vasyl.survivalai.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTokensTest {
    @Test
    fun tokensMatchSpecHex() {
        assertEquals(Color(0xFF121315), AppBackground)
        assertEquals(Color(0xFF18191C), AppSurface)
        assertEquals(Color(0xFF1F2023), AppRaised)
        assertEquals(Color(0xFF2A2C30), AppBorder)
        assertEquals(Color(0xFFE8E9EB), AppText)
        assertEquals(Color(0xFFA3A6AD), AppTextSecondary)
        assertEquals(Color(0xFF5DBB9A), AppAccent)
        assertEquals(Color(0xFF0B1410), AppOnAccent)
        assertEquals(Color(0xFFD9A441), AppWarning)
        assertEquals(Color(0xFFE0605F), AppDanger)
    }

    @Test
    fun textMeetsContrastOnEverySurface() {
        listOf(AppText, AppTextSecondary).forEach { foreground ->
            listOf(AppBackground, AppSurface, AppRaised).forEach { background ->
                val ratio = contrastRatio(foreground, background)
                assertTrue("$foreground on $background is $ratio", ratio >= 4.5)
            }
        }
    }

    @Test
    fun onAccentMeetsContrastOnAccent() {
        val ratio = contrastRatio(AppOnAccent, AppAccent)
        assertTrue("On accent on Accent is $ratio", ratio >= 4.5)
    }

    @Test
    fun everyShapeSlotUsesTheRadiusScale() {
        assertEquals(RoundedCornerShape(6.dp), AppShapes.extraSmall)
        assertEquals(RoundedCornerShape(6.dp), AppShapes.small)
        assertEquals(RoundedCornerShape(8.dp), AppShapes.medium)
        assertEquals(RoundedCornerShape(12.dp), AppShapes.large)
        assertEquals(RoundedCornerShape(12.dp), AppShapes.extraLarge)
    }
}
