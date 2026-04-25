package com.vasyl.survivalai.core.network.repository

import com.google.gson.JsonParser
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackStoreDeliveryMode
import com.vasyl.survivalai.core.common.model.PackStoreSummary
import com.vasyl.survivalai.core.network.model.PackManifestDto
import java.io.StringReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test
    fun `boundary overlay renderer streams and keeps only selected subdivision`() {
        val metadata = JsonParser.parseString(
            """
            {
              "boundaryLicense": "ODbL",
              "boundarySource": "geoBoundaries",
              "buildDate": "2026-04-24"
            }
            """.trimIndent(),
        ).asJsonObject
        val sourceOverlay = """
            {
              "type": "FeatureCollection",
              "features": [
                {
                  "type": "Feature",
                  "properties": { "shapeName": "Quebec" },
                  "geometry": { "type": "Polygon", "coordinates": [[[1.0, 1.0], [2.0, 1.0], [2.0, 2.0], [1.0, 1.0]]] }
                },
                {
                  "type": "Feature",
                  "properties": { "shapeName": "Ontario" },
                  "geometry": { "type": "Polygon", "coordinates": [[[-80.0, 45.0], [-79.0, 45.0], [-79.0, 46.0], [-80.0, 45.0]]] }
                }
              ]
            }
        """.trimIndent()

        val rendered = renderBoundaryOverlayJson(
            pack = boundaryPack(),
            metadataJson = metadata,
            sourceOverlayReader = StringReader(sourceOverlay),
        )

        assertTrue(rendered.contains("Ontario"))
        assertFalse(rendered.contains("Quebec"))
        assertTrue(rendered.contains("boundary-center"))
        assertTrue(rendered.contains("ODbL"))
    }

    private fun boundaryPack(): PackStoreSummary = PackStoreSummary(
        id = "maps-boundary-overlay-ontario",
        title = "Ontario",
        fileName = "ontario-boundary-overlay.geojson",
        category = PackCategory.Maps,
        sizeBytes = 0L,
        description = "Ontario boundary overlay",
        formatSpec = "GeoJSON boundary overlay",
        hardwareFit = "Storage bound",
        tags = listOf("Maps", "GeoJSON", "Boundary", "Province"),
        deliveryMode = PackStoreDeliveryMode.DirectDownload,
        providerLabel = "geoBoundaries",
        sourceUrl = "https://www.geoboundaries.org/api/current/gbOpen/CAN/ADM1/",
    )
}
