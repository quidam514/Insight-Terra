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

    @Test
    fun tierLabelUsesAtLeastSeventyPercentPrimaryText() {
        assertEquals(ReadableTextColor.copy(alpha = 0.7f), tierLabelTextColor())
    }

    @Test
    fun tierValueUsesPrimaryTextColor() {
        assertEquals(ReadableTextColor, tierValueTextColor())
    }

    @Test
    fun decorativeDividerHasEightDpSpacingFromText() {
        assertEquals(8.dp, ProgressDividerVerticalPadding)
    }

    private companion object {
        val ReadableTextColor = Color(0xFFE8EDF2)
    }
}
