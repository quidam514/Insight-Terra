package com.vasyl.survivalai.core.data.repository

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
