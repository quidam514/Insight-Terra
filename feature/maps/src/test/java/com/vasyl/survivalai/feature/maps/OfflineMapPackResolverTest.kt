package com.vasyl.survivalai.feature.maps

import com.vasyl.survivalai.core.common.model.MapTileSourceType
import com.vasyl.survivalai.core.common.model.OfflineMapPackLifecycleStatus
import com.vasyl.survivalai.core.common.model.OfflineMapPackState
import com.vasyl.survivalai.core.common.model.OfflineMapValidationDescriptor
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackSource
import com.vasyl.survivalai.core.common.model.PackStatus
import com.vasyl.survivalai.core.common.model.PackSummary
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineMapPackResolverTest {

    @Test
    fun `resolver keeps render ready overlay packs renderable`() {
        val overlayFile = File.createTempFile("resolver-pack", ".geojson").apply {
            writeText("""{"type":"FeatureCollection","features":[]}""")
        }
        val resolver = OfflineMapPackResolver()

        val runtime = kotlinx.coroutines.runBlocking {
            resolver.resolvePack(
                packState(
                    id = "resolver-pack",
                    descriptor = OfflineMapValidationDescriptor(
                        overlayPath = overlayFile.absolutePath,
                        tileSourceType = MapTileSourceType.GEOJSON_OVERLAY,
                        isRenderable = true,
                    ),
                    lifecycleStatus = OfflineMapPackLifecycleStatus.Active,
                ),
            )
        }

        assertTrue(runtime.isRenderable)
        assertTrue(runtime.isActive)
        assertEquals(overlayFile.absolutePath, runtime.overlayPath)
        assertNotNull(runtime.overlayFeatures)
        overlayFile.delete()
    }

    @Test
    fun `resolver keeps large overlays renderable with simplified preview features`() {
        val overlayFile = File.createTempFile("resolver-pack-large", ".geojson").apply {
            writeText(buildString {
                append("{\"type\":\"FeatureCollection\",\"features\":[")
                append("{\"type\":\"Feature\",\"geometry\":{\"type\":\"MultiPolygon\",\"coordinates\":[")
                repeat(128) { index ->
                    val offset = index / 1000.0
                    append(
                        "[[[$offset,$offset],[${offset + 0.01},$offset],[${offset + 0.01},${offset + 0.01}],[$offset,${offset + 0.01}],[$offset,$offset]]],",
                    )
                }
                append("[[[-141.0,41.0],[-52.0,41.0],[-52.0,83.0],[-141.0,83.0],[-141.0,41.0]]]]},")
                append("\"properties\":{\"overlayTitle\":\"Canada\"}}")
                append("],\"padding\":\"")
                append("x".repeat(1_000_001))
                append("\"}")
            })
        }
        val resolver = OfflineMapPackResolver()

        val runtime = kotlinx.coroutines.runBlocking {
            resolver.resolvePack(
                packState(
                    id = "resolver-pack-large",
                    descriptor = OfflineMapValidationDescriptor(
                        overlayPath = overlayFile.absolutePath,
                        tileSourceType = MapTileSourceType.GEOJSON_OVERLAY,
                        isRenderable = true,
                    ),
                ),
            )
        }

        assertTrue(runtime.isRenderable)
        assertEquals(overlayFile.absolutePath, runtime.overlayPath)
        assertNotNull(runtime.overlayFeatures)
        val previewFeatures = runtime.overlayFeatures!!.features().orEmpty()
        assertTrue(previewFeatures.isNotEmpty())
        assertEquals("Canada", previewFeatures.first().getStringProperty("name"))
        assertTrue(previewFeatures.first().geometry()?.type() != "Point")
        assertNotNull(runtime.bounds)
        assertNotNull(runtime.center)
        assertTrue(previewFeatures.any { feature -> feature.geometry()?.type() == "Point" })
        assertTrue(
            previewFeatures.any { feature ->
                feature.geometry()?.type() == "LineString" || feature.geometry()?.type() == "MultiLineString"
            },
        )
        assertTrue(runtime.overlayFeatures!!.toJson().contains("-141.0"))
        assertTrue(runtime.overlayFeatures!!.toJson().length < overlayFile.readText().length)
        assertNull(runtime.overlayGeoJson)
        overlayFile.delete()
    }

    @Test
    fun `resolver derives antimeridian aware overlay bounds and center`() {
        val overlayFile = File.createTempFile("resolver-pack-antimeridian", ".geojson").apply {
            writeText(
                """
                {
                  "type": "FeatureCollection",
                  "features": [
                    {
                      "type": "Feature",
                      "properties": {
                        "name": "Dateline sector"
                      },
                      "geometry": {
                        "type": "Polygon",
                        "coordinates": [
                          [
                            [179.5, 55.0],
                            [-179.5, 55.0],
                            [-179.5, 57.0],
                            [179.5, 57.0],
                            [179.5, 55.0]
                          ]
                        ]
                      }
                    }
                  ]
                }
                """.trimIndent(),
            )
        }
        val resolver = OfflineMapPackResolver()

        val runtime = kotlinx.coroutines.runBlocking {
            resolver.resolvePack(
                packState(
                    id = "resolver-pack-antimeridian",
                    descriptor = OfflineMapValidationDescriptor(
                        overlayPath = overlayFile.absolutePath,
                        tileSourceType = MapTileSourceType.GEOJSON_OVERLAY,
                        isRenderable = true,
                    ),
                ),
            )
        }

        assertTrue(runtime.isRenderable)
        assertNotNull(runtime.bounds)
        assertNotNull(runtime.center)
        val bounds = runtime.bounds!!
        assertTrue(bounds.west > bounds.east)
        assertTrue(bounds.contains(56.0, 179.8))
        assertTrue(bounds.contains(56.0, -179.8))
        assertEquals(180.0, kotlin.math.abs(runtime.center!!.lon), 0.001)

        overlayFile.delete()
    }

    @Test
    fun `resolver keeps pack renderable when style path is missing but resolved style bundle is valid`() {
        val resolver = OfflineMapPackResolver()

        val runtime = kotlinx.coroutines.runBlocking {
            resolver.resolvePack(
                packState(
                    id = "resolver-style-missing",
                    descriptor = OfflineMapValidationDescriptor(
                        stylePath = "/tmp/does-not-exist-style.json",
                        resolvedStyleJson = """{"version":8,"sources":{},"layers":[]}""",
                        tileSourceType = MapTileSourceType.STYLE_BUNDLE,
                        isRenderable = true,
                    ),
                ),
            )
        }

        assertTrue(runtime.isRenderable)
        assertTrue(runtime.validationErrors.isEmpty())
    }

    @Test
    fun `resolver rejects missing style path when no resolved style bundle exists`() {
        val resolver = OfflineMapPackResolver()

        val runtime = kotlinx.coroutines.runBlocking {
            resolver.resolvePack(
                packState(
                    id = "resolver-style-missing-without-bundle",
                    descriptor = OfflineMapValidationDescriptor(
                        stylePath = "/tmp/does-not-exist-style.json",
                        tileSourceType = MapTileSourceType.STYLE_BUNDLE,
                        isRenderable = true,
                    ),
                ),
            )
        }

        assertFalse(runtime.isRenderable)
        assertTrue(runtime.validationErrors.contains("The resolved style file is missing from local storage."))
    }

    @Test
    fun `resolver rejects invalid resolved style bundle`() {
        val resolver = OfflineMapPackResolver()

        val runtime = kotlinx.coroutines.runBlocking {
            resolver.resolvePack(
                packState(
                    id = "resolver-invalid-style-bundle",
                    descriptor = OfflineMapValidationDescriptor(
                        resolvedStyleJson = "not-json",
                        tileSourceType = MapTileSourceType.STYLE_BUNDLE,
                        isRenderable = true,
                    ),
                ),
            )
        }

        assertFalse(runtime.isRenderable)
        assertTrue(runtime.validationErrors.contains("The resolved style bundle is not a valid MapLibre style JSON at runtime."))
    }

    @Test
    fun `resolver rejects missing renderable overlay path`() {
        val resolver = OfflineMapPackResolver()

        val runtime = kotlinx.coroutines.runBlocking {
            resolver.resolvePack(
                packState(
                    id = "resolver-missing-overlay",
                    descriptor = OfflineMapValidationDescriptor(
                        overlayPath = "/tmp/does-not-exist-overlay.geojson",
                        tileSourceType = MapTileSourceType.GEOJSON_OVERLAY,
                        isRenderable = true,
                    ),
                ),
            )
        }

        assertFalse(runtime.isRenderable)
        assertTrue(runtime.validationErrors.contains("The resolved GeoJSON overlay is missing from local storage."))
    }

    private fun packState(
        id: String,
        descriptor: OfflineMapValidationDescriptor,
        lifecycleStatus: OfflineMapPackLifecycleStatus = OfflineMapPackLifecycleStatus.Available,
    ): OfflineMapPackState = OfflineMapPackState(
        pack = PackSummary(
            id = id,
            title = id,
            fileName = "$id.geojson",
            category = PackCategory.Maps,
            status = PackStatus.Installed,
            sizeBytes = 1_024L,
            source = PackSource.UserImport,
            description = "Offline overlay",
            formatSpec = "GeoJSON",
            hardwareFit = "Storage bound",
            tags = listOf("Maps"),
            localPath = "/tmp/$id.geojson",
        ),
        descriptor = descriptor,
        lifecycleStatus = lifecycleStatus,
    )
}
