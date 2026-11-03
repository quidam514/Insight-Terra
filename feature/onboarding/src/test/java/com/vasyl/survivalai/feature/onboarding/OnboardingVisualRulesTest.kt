package com.vasyl.survivalai.feature.onboarding

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class OnboardingVisualRulesTest {
    @Test
    fun logoTopPaddingProvidesBreathingRoomBelowStatusBar() {
        assertEquals(12.dp, OnboardingLogoTopPadding)
    }

    @Test
    fun logoMaxWidthKeepsHeaderProminentButContained() {
        assertEquals(260.dp, OnboardingLogoMaxWidth)
    }

    @Test
    fun progressSummaryUsesReadableBodyTextColor() {
        assertEquals(ReadableTextColor, progressSummaryTextColor())
    }

    private companion object {
        val ReadableTextColor = Color(0xFFE8F4F8)
    }
}
