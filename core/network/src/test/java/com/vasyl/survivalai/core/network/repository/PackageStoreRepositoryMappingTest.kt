package com.vasyl.survivalai.core.network.repository

import com.google.gson.JsonParser
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackStoreDeliveryMode
import com.vasyl.survivalai.core.common.model.PackStoreSummary
import com.vasyl.survivalai.core.network.model.PackManifestDto
import java.io.StringReader
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PackageStoreRepositoryMappingTest {

    @Test
    fun `fallback wikipedia metadata derives base and snapshot from filename`() {
        val entry = embeddedWikipediaCatalogEntryFromManifest(
            PackManifestDto(
                id = "vault-wikipedia-all-09",
                title = "stale title",
                fileName = "wikipedia_en_all_mini_2026-09.zim",
                category = "knowledge_vault",
                sizeBytes = 123L,
                description = "",
                formatSpec = "ZIM",
                hardwareFit = "",
                deliveryMode = "direct_download",
                providerLabel = "Wikimedia",
                sourceUrl = "https://example.invalid/archive",
            ),
        )

        checkNotNull(entry)
        assertEquals("wikipedia_en_all_mini", entry.baseKey)
        assertEquals("2026-09", entry.snapshot)
        assertEquals(
            "vault-wikipedia-en-all-mini-2026-09",
            toEmbeddedKnowledgeVaultSourceOption(entry).generatedPackId,
        )
    }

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
    fun `package staging child rejects traversal and accepts contained paths`() {
        val root = Files.createTempDirectory("package-staging").toFile()
        try {
            assertEquals(File(root, "pack-1.gguf").canonicalFile, packageStagingChild(root, "pack-1.gguf"))
            assertEquals(File(root, "nested/pack").canonicalFile, packageStagingChild(root, "nested/pack"))
            assertEquals(null, packageStagingChild(root, "../escape"))
            assertEquals(null, packageStagingChild(root, "../${root.name}-sibling/escape"))
            assertEquals(null, packageStagingChild(root, root.path))
            assertEquals(null, packageStagingChild(root, "."))
            assertEquals(null, packageStagingChild(root, ""))
        } finally {
            root.deleteRecursively()
        }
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
