package com.vasyl.survivalai.core.data.repository

import com.vasyl.survivalai.core.common.model.MapTileSourceType
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OfflineMapPackInspectorTest {

    @Test
    fun `inspect accepts valid geojson overlay files`() {
        val overlayFile = File.createTempFile("offline-map-overlay", ".geojson").apply {
            writeText(
                """
                {
                  "type": "FeatureCollection",
                  "features": [
                    {
                      "type": "Feature",
                      "properties": {
                        "name": "Canada"
                      },
                      "geometry": {
                        "type": "Polygon",
                        "coordinates": [
                          [
                            [-141.0, 41.7],
                            [-52.6, 41.7],
                            [-52.6, 83.1],
                            [-141.0, 83.1],
                            [-141.0, 41.7]
                          ]
                        ]
                      }
                    }
                  ]
                }
                """.trimIndent(),
            )
        }

        val descriptor = inspectOfflineMapTarget(overlayFile)

        assertTrue(descriptor.isRenderable)
        assertEquals(overlayFile.absolutePath, descriptor.overlayPath)
        assertTrue(descriptor.validationErrors.isEmpty())
        overlayFile.delete()
    }

    @Test
    fun `inspect accepts local style bundle as primary renderable basemap`() {
        val bundle = tempStyleBundle("style-primary")

        val descriptor = inspectOfflineMapTarget(bundle)

        assertTrue("errors: ${descriptor.validationErrors}", descriptor.isRenderable)
        assertTrue(descriptor.isPrimaryMapRenderable)
        assertEquals(MapTileSourceType.STYLE_BUNDLE, descriptor.tileSourceType)
        assertTrue(descriptor.resolvedStyleJson?.contains("file:") == true)
        bundle.deleteRecursively()
    }

    @Test
    fun `inspect rejects mbtiles archive directory until renderer support exists`() {
        val bundle = tempStyleBundle("archive-primary")
        File(bundle, "offline.mbtiles").writeText("not-a-renderable-maplibre-source")

        val descriptor = inspectOfflineMapTarget(bundle)

        assertFalse(descriptor.isRenderable)
        assertTrue(descriptor.validationErrors.first().contains("MBTILES"))
        bundle.deleteRecursively()
    }

    private fun tempStyleBundle(name: String): File = Files.createTempDirectory(name).toFile().apply {
        File(this, "glyphs").mkdirs()
        File(this, "tiles").mkdirs()
        File(this, "sprites").mkdirs()
        File(this, "sprites/sprite.json").writeText("{}")
        File(this, "sprites/sprite.png").writeText("png")
        File(this, "style.json").writeText(
            """
            {
              "version": 8,
              "glyphs": "glyphs/{fontstack}/{range}.pbf",
              "sprite": "sprites/sprite",
              "sources": {
                "offline": {
                  "type": "vector",
                  "tiles": ["tiles/{z}/{x}/{y}.pbf"]
                }
              },
              "layers": [
                {
                  "id": "offline-lines",
                  "type": "line",
                  "source": "offline",
                  "source-layer": "terrain"
                }
              ]
            }
            """.trimIndent(),
        )
    }
}
