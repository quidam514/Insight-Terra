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
        assertEquals(Color(0xFF070D14), AppBackground)
        assertEquals(Color(0xFF101C28), AppSurface)
        assertEquals(Color(0xFF152433), AppRaised)
        assertEquals(Color(0xFF1E3442), AppBorder)
        assertEquals(Color(0xFFE8F4F8), AppText)
        assertEquals(Color(0xFF9DB4BF), AppTextSecondary)
        assertEquals(Color(0xFF3FD6E8), AppAccent)
        assertEquals(Color(0xFF031318), AppOnAccent)
        assertEquals(Color(0xFF5FB58A), AppAccentSecondary)
        assertEquals(Color(0xFF0C1520), AppBackgroundDeep)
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
    fun accentsAndStatusColoursAreReadableAsTextOnEverySurface() {
        listOf(AppAccent, AppAccentSecondary, AppWarning, AppDanger).forEach { foreground ->
            listOf(AppBackground, AppBackgroundDeep, AppSurface, AppRaised).forEach { background ->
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
    fun onAccentMeetsContrastOnDanger() {
        val ratio = contrastRatio(AppOnAccent, AppDanger)
        assertTrue("On accent on Danger is $ratio", ratio >= 4.5)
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
