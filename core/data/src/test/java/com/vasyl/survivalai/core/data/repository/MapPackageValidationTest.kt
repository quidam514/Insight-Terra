package com.vasyl.survivalai.core.data.repository

import com.vasyl.survivalai.core.common.model.PackUploadType
import java.io.File
import java.nio.file.Files
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MapPackageValidationTest {

    @Test
    fun `accepts valid geojson overlays`() {
        val file = tempFile(".geojson")
        file.writeText("""{"type":"FeatureCollection","features":[]}""")

        assertNull(renderableMapValidationErrorOrNull(file))
        assertTrue(isGeoJsonPayload(file))

        file.delete()
    }

    @Test
    fun `rejects invalid geojson overlays`() {
        val file = tempFile(".geojson")
        file.writeText("""{"type":"NotGeoJson"}""")

        assertEquals("Map overlay is not valid GeoJSON.", renderableMapValidationErrorOrNull(file))
        assertFalse(isGeoJsonPayload(file))

        file.delete()
    }

    @Test
    fun `accepts style bundles only when local assets resolve`() {
        val directory = tempDirectory()
        File(directory, "glyphs").mkdirs()
        File(directory, "tiles").mkdirs()
        File(directory, "sprites").mkdirs()
        File(directory, "sprites/sprite.json").writeText("""{}""")
        File(directory, "sprites/sprite.png").writeText("png")
        File(directory, "style.json").writeText(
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

        assertNull(renderableMapValidationErrorOrNull(directory))
        assertTrue(containsRenderableMapPayload(directory))
        assertTrue(isMapStyleJson(File(directory, "style.json")))

        directory.deleteRecursively()
    }

    @Test
    fun `rejects style bundles that still point at remote sources`() {
        val directory = tempDirectory()
        File(directory, "style.json").writeText(
            """
            {
              "version": 8,
              "sources": {
                "remote": {
                  "type": "vector",
                  "url": "https://example.com/tiles.json"
                }
              },
              "layers": [
                {
                  "id": "remote-lines",
                  "type": "line",
                  "source": "remote",
                  "source-layer": "terrain"
                }
              ]
            }
            """.trimIndent(),
        )

        val validationError = renderableMapValidationErrorOrNull(directory)

        assertTrue(validationError?.contains("remote URL") == true)
        assertFalse(containsRenderableMapPayload(directory))

        directory.deleteRecursively()
    }

    @Test
    fun `rejects styles missing required local sprite assets`() {
        val directory = tempDirectory()
        File(directory, "glyphs").mkdirs()
        File(directory, "tiles").mkdirs()
        File(directory, "style.json").writeText(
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

        val validationError = renderableMapValidationErrorOrNull(directory)

        assertTrue(validationError?.contains("sprite reference could not be resolved locally") == true)
        directory.deleteRecursively()
    }

    @Test
    fun `rewrites local style references into file uris for runtime loading`() {
        val directory = tempDirectory()
        File(directory, "glyphs").mkdirs()
        File(directory, "tiles").mkdirs()
        File(directory, "sprites").mkdirs()
        File(directory, "sprites/sprite.json").writeText("""{}""")
        File(directory, "sprites/sprite.png").writeText("png")
        File(directory, "style.json").writeText(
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

        val descriptor = inspectOfflineMapTarget(directory)
        val resolvedStyle = JSONObject(descriptor.resolvedStyleJson.orEmpty())
        val sourceTiles = resolvedStyle
            .getJSONObject("sources")
            .getJSONObject("offline")
            .getJSONArray("tiles")

        assertTrue(descriptor.isRenderable)
        assertTrue(resolvedStyle.getString("glyphs").startsWith("file:"))
        assertTrue(resolvedStyle.getString("sprite").startsWith("file:"))
        assertTrue(sourceTiles.getString(0).startsWith("file:"))

        directory.deleteRecursively()
    }

    @Test
    fun `package store map install infers json payload when published extension is zip`() {
        val file = tempFile(".zip")
        file.writeText("""{"type":"FeatureCollection","features":[]}""")

        val extension = resolvePackageStoreInstallExtension(
            uploadType = PackUploadType.Maps,
            requestedFileName = "generated-overlay.zip",
            sourceFile = file,
        )

        assertEquals("json", extension)
        file.delete()
    }

    @Test
    fun `package store map install preserves zip extension for actual archives`() {
        val file = tempFile(".zip")
        file.outputStream().use { output ->
            output.write(byteArrayOf(0x50, 0x4B, 0x03, 0x04))
        }

        val extension = resolvePackageStoreInstallExtension(
            uploadType = PackUploadType.Maps,
            requestedFileName = "offline-pack.zip",
            sourceFile = file,
        )

        assertEquals("zip", extension)
        file.delete()
    }

    private fun tempFile(suffix: String): File = File.createTempFile("map-validation-", suffix)

    private fun tempDirectory(): File = Files.createTempDirectory("map-validation-dir-").toFile()
}
