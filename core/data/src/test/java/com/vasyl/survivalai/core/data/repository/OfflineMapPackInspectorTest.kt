package com.vasyl.survivalai.core.data.repository

import com.vasyl.survivalai.core.common.model.MapTileSourceType
import com.vasyl.survivalai.core.common.model.PackUploadType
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
    fun `inspect rejects mbtiles archive directory with invalid archive container`() {
        val bundle = tempStyleBundle("archive-primary")
        File(bundle, "offline.mbtiles").writeText("not-a-renderable-maplibre-source")

        val descriptor = inspectOfflineMapTarget(bundle)

        assertFalse(descriptor.isRenderable)
        assertTrue(descriptor.validationErrors.first().contains("SQLite", ignoreCase = true))
        bundle.deleteRecursively()
    }

    @Test
    fun `inspect accepts style directory backed by valid mbtiles archive`() {
        val bundle = tempArchiveStyleBundle("archive-backed")
        createMinimalMbtiles(File(bundle, "offline.mbtiles"))

        val descriptor = inspectOfflineMapTarget(bundle)

        assertTrue("errors: ${descriptor.validationErrors}", descriptor.isRenderable)
        assertEquals(MapTileSourceType.MBTILES, descriptor.tileSourceType)
        assertEquals(File(bundle, "offline.mbtiles").absolutePath, descriptor.archivePath)
        val template = descriptor.archiveTileTemplate.orEmpty()
        assertTrue(template.startsWith("https://insight-offline.local/tiles/"))
        assertTrue(template.contains("{z}/{x}/{y}"))
        val styleJson = org.json.JSONObject(descriptor.resolvedStyleJson.orEmpty())
        val tiles = styleJson
            .getJSONObject("sources")
            .getJSONObject("offline")
            .getJSONArray("tiles")
        assertEquals(template, tiles.getString(0))
        assertTrue(descriptor.validationWarnings.any { it.contains("offline MBTILES archive", ignoreCase = true) })
        bundle.deleteRecursively()
    }

    @Test
    fun `inspect accepts direct mbtiles archive with synthesized raster style`() {
        val archive = File.createTempFile("offline-map", ".mbtiles").apply { delete() }
        createMinimalMbtiles(archive)

        val descriptor = inspectOfflineMapTarget(archive)

        assertTrue("errors: ${descriptor.validationErrors}", descriptor.isRenderable)
        assertTrue(descriptor.isPrimaryMapRenderable)
        assertEquals(MapTileSourceType.MBTILES, descriptor.tileSourceType)
        assertEquals(archive.absolutePath, descriptor.archivePath)
        val styleJson = org.json.JSONObject(descriptor.resolvedStyleJson.orEmpty())
        val sourceNames = styleJson.getJSONObject("sources").keys().asSequence().toList()
        assertEquals(1, sourceNames.size)
        val source = styleJson.getJSONObject("sources").getJSONObject(sourceNames.first())
        assertEquals("raster", source.getString("type"))
        val tiles = source.getJSONArray("tiles")
        assertEquals(descriptor.archiveTileTemplate, tiles.getString(0))
        assertTrue(tiles.getString(0).contains("{z}/{x}/{y}"))
        assertTrue(descriptor.validationWarnings.any { it.contains("vector", ignoreCase = true) })
        archive.delete()
    }

    @Test
    fun `inspect accepts direct pmtiles archive as renderable basemap`() {
        val expected = byteArrayOf(9, 8, 7)
        val archive = File.createTempFile("offline-map", ".pmtiles").apply {
            writeBytes(minimalPmtilesBytes(expected))
        }

        val descriptor = inspectOfflineMapTarget(archive)

        assertTrue("errors: ${descriptor.validationErrors}", descriptor.isRenderable)
        assertTrue(descriptor.isPrimaryMapRenderable)
        assertEquals(MapTileSourceType.PMTILES, descriptor.tileSourceType)
        assertEquals(archive.absolutePath, descriptor.archivePath)
        val template = descriptor.archiveTileTemplate.orEmpty()
        assertTrue(template.startsWith("https://insight-offline.local/tiles/"))
        assertTrue(template.contains("{z}/{x}/{y}"))
        archive.delete()
    }

    @Test
    fun `inspect rejects invalid direct pmtiles archive with actionable error`() {
        val archive = File.createTempFile("offline-map", ".pmtiles").apply {
            writeText("not-a-renderable-maplibre-source")
        }

        val descriptor = inspectOfflineMapTarget(archive)

        assertFalse(descriptor.isRenderable)
        assertEquals(MapTileSourceType.PMTILES, descriptor.tileSourceType)
        assertTrue(descriptor.validationErrors.first().contains("PMTiles", ignoreCase = true))
        archive.delete()
    }

    @Test
    fun `inspect rejects direct mbtiles archive that is not a sqlite database`() {
        val archive = File.createTempFile("offline-map", ".mbtiles").apply {
            writeText("not-a-renderable-maplibre-source")
        }

        val descriptor = inspectOfflineMapTarget(archive)

        assertFalse(descriptor.isRenderable)
        assertEquals(MapTileSourceType.MBTILES, descriptor.tileSourceType)
        assertTrue(descriptor.validationErrors.first().contains("SQLite", ignoreCase = true))
        archive.delete()
    }

    @Test
    fun `inspect treats removed directories as missing pack files`() {
        val descriptor = inspectOfflineMapTarget(
            DisappearingDirectory(File(System.getProperty("java.io.tmpdir"), "removed-map-pack").absolutePath),
        )

        assertFalse(descriptor.isRenderable)
        assertTrue(descriptor.validationErrors.single().contains("missing", ignoreCase = true))
    }

    @Test
    fun `map upload type accepts archive map packages for validation`() {
        assertTrue(PackUploadType.Maps.allowedExtensions.contains("mbtiles"))
        assertTrue(PackUploadType.Maps.allowedExtensions.contains("pmtiles"))
    }

    @Test
    fun `inspect detects local topography capabilities from style bundle`() {
        val bundle = tempTopographicStyleBundle("topographic-primary")

        val descriptor = inspectOfflineMapTarget(bundle)

        assertTrue("errors: ${descriptor.validationErrors}", descriptor.isRenderable)
        assertTrue(descriptor.capabilities.hasTerrain)
        assertTrue(descriptor.capabilities.hasHillshade)
        assertTrue(descriptor.capabilities.hasContours)
        assertTrue(descriptor.capabilities.hasLandcover)
        assertTrue(descriptor.capabilities.hasWater)
        assertTrue(descriptor.capabilities.hasRoads)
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

    private fun tempTopographicStyleBundle(name: String): File = Files.createTempDirectory(name).toFile().apply {
        File(this, "glyphs").mkdirs()
        File(this, "tiles").mkdirs()
        File(this, "dem").mkdirs()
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
                "terrain-dem": {
                  "type": "raster-dem",
                  "tiles": ["dem/{z}/{x}/{y}.png"]
                },
                "offline": {
                  "type": "vector",
                  "tiles": ["tiles/{z}/{x}/{y}.pbf"]
                }
              },
              "layers": [
                {
                  "id": "terrain-hillshade",
                  "type": "hillshade",
                  "source": "terrain-dem"
                },
                {
                  "id": "contour-lines",
                  "type": "line",
                  "source": "offline",
                  "source-layer": "contour"
                },
                {
                  "id": "landcover-fill",
                  "type": "fill",
                  "source": "offline",
                  "source-layer": "landcover"
                },
                {
                  "id": "water-fill",
                  "type": "fill",
                  "source": "offline",
                  "source-layer": "water"
                },
                {
                  "id": "road-lines",
                  "type": "line",
                  "source": "offline",
                  "source-layer": "transportation"
                }
              ]
            }
            """.trimIndent(),
        )
    }

    private fun tempArchiveStyleBundle(name: String): File = Files.createTempDirectory(name).toFile().apply {
        File(this, "glyphs").mkdirs()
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
                  "tiles": ["offline.mbtiles"]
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

    private class DisappearingDirectory(path: String) : File(path) {
        private var directoryChecks = 0

        override fun exists(): Boolean = true

        override fun isDirectory(): Boolean = directoryChecks++ == 0
    }

    private fun createMinimalMbtiles(file: File) {
        android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE metadata (name TEXT, value TEXT)")
            db.execSQL("CREATE TABLE tiles (zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_data BLOB)")
            db.execSQL("INSERT INTO metadata (name, value) VALUES ('format', 'pbf')")
            db.execSQL(
                "INSERT INTO tiles (zoom_level, tile_column, tile_row, tile_data) VALUES (0, 0, 0, ?)",
                arrayOf(byteArrayOf(1, 2, 3)),
            )
        }
    }

    private fun minimalPmtilesBytes(tileBytes: ByteArray): ByteArray {
        val directory = encodePmtilesDirectory(
            tileId = 0,
            runLength = 1,
            length = tileBytes.size,
            offset = 0,
        )
        val header = ByteArray(127)
        "PMTiles".toByteArray(Charsets.UTF_8).copyInto(header, 0)
        header[7] = 3
        header.writeLittleEndianLong(8, 127L)
        header.writeLittleEndianLong(16, directory.size.toLong())
        header.writeLittleEndianLong(56, 127L + directory.size.toLong())
        header.writeLittleEndianLong(64, tileBytes.size.toLong())
        header[97] = 1
        header[98] = 1
        header[99] = 1
        return header + directory + tileBytes
    }

    private fun encodePmtilesDirectory(
        tileId: Long,
        runLength: Long,
        length: Int,
        offset: Long,
    ): ByteArray = buildList {
        addAll(encodeVarint(1L))
        addAll(encodeVarint(tileId))
        addAll(encodeVarint(runLength))
        addAll(encodeVarint(length.toLong()))
        addAll(encodeVarint(offset + 1))
    }.toByteArray()

    private fun encodeVarint(value: Long): List<Byte> {
        var remaining = value
        val bytes = mutableListOf<Byte>()
        while (remaining >= 0x80) {
            bytes += (((remaining and 0x7F) or 0x80).toByte())
            remaining = remaining ushr 7
        }
        bytes += remaining.toByte()
        return bytes
    }

    private fun ByteArray.writeLittleEndianLong(offset: Int, value: Long) {
        java.nio.ByteBuffer.wrap(this, offset, Long.SIZE_BYTES)
            .order(java.nio.ByteOrder.LITTLE_ENDIAN)
            .putLong(value)
    }
}
