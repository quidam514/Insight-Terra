package com.vasyl.survivalai.core.network.repository

import com.vasyl.survivalai.core.common.model.PackStoreDeliveryMode
import com.vasyl.survivalai.core.network.model.PackManifestDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PackageStoreRepositoryMappingTest {

    @Test
    fun `pack manifest mapping tolerates missing list fields`() {
        val summary = PackManifestDto(
            id = "agent-insight-survival-companion-q4",
            title = "INSIGHT TERRA Companion Q4",
            fileName = "Qwen2.5-0.5B-Instruct.Q4_K_M.gguf",
            category = "llm",
            sizeBytes = 397_808_160,
            description = "Primary lightweight offline instruct model.",
            formatSpec = "GGUF Q4",
            hardwareFit = "4 GB+ RAM",
            tags = null,
            deliveryMode = "direct_download",
            providerLabel = "Hugging Face",
            sourceUrl = "https://example.invalid/model.gguf",
            sha256 = null,
            downloadParts = null,
        ).toPackStoreSummaryOrNull()

        checkNotNull(summary)
        assertEquals(emptyList<String>(), summary.tags)
        assertTrue(summary.downloadParts.isEmpty())
        assertEquals(PackStoreDeliveryMode.DirectDownload, summary.deliveryMode)
        assertEquals("", summary.sha256)
    }
}
