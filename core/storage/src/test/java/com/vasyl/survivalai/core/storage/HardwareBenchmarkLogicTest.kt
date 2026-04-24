package com.vasyl.survivalai.core.storage

import com.vasyl.survivalai.core.common.model.SupportedModelFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HardwareBenchmarkLogicTest {
    @Test
    fun `compatible models returns empty list when hardware is below minimum`() {
        val compatible = compatibleModels(
            totalRamGb = 2.0,
            freeStorageGb = 1.0,
        )

        assertTrue(compatible.isEmpty())
        assertNull(recommendBestModel(compatible, availableRamGb = 1.5))
    }

    @Test
    fun `recommend best model prefers highest chat fit within available ram`() {
        val chatCandidates = compatibleModels(
            totalRamGb = 12.0,
            freeStorageGb = 20.0,
        ).filter { it.family == SupportedModelFamily.Chat }

        val recommended = recommendBestModel(
            candidates = chatCandidates,
            availableRamGb = 7.0,
        )

        assertEquals("1B Class GGUF", recommended?.title)
    }

    @Test
    fun `accelerator label only claims nnapi when feature is detected`() {
        assertEquals(
            "ARM64 / CPU fallback",
            determineAcceleratorLabel(primaryAbi = "arm64-v8a", supportsNnApi = false),
        )
        assertEquals(
            "ARM64 / NNAPI detected",
            determineAcceleratorLabel(primaryAbi = "arm64-v8a", supportsNnApi = true),
        )
    }
}
