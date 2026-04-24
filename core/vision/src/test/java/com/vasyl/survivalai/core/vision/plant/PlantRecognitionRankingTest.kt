package com.vasyl.survivalai.core.vision.plant

import com.vasyl.survivalai.core.common.model.toPlantDisplayName
import org.junit.Assert.assertEquals
import org.junit.Test

class PlantRecognitionRankingTest {
    @Test
    fun `camel case labels are converted into readable names`() {
        assertEquals("Morning Glory", "MorningGlory".toPlantDisplayName())
        assertEquals("Bachelor's Button", "Bachelor’sButton".toPlantDisplayName())
    }
}
