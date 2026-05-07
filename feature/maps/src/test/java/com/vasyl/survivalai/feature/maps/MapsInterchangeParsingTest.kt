package com.vasyl.survivalai.feature.maps

import com.vasyl.survivalai.core.common.model.LocationSnapshot
import com.vasyl.survivalai.core.common.model.SavedLocationSummary
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class MapsInterchangeParsingTest {
    @Test
    fun `geojson parser imports point features`() {
        val places = parseImportedMapPlaces(
            fileName = "waypoints.geojson",
            content =
                """
                {
                  "type": "FeatureCollection",
                  "features": [
                    {
                      "type": "Feature",
                      "geometry": {
                        "type": "Point",
                        "coordinates": [-123.1207, 49.2827]
                      },
                      "properties": {
                        "title": "Ridge Camp",
                        "note": "Tree line above creek crossing",
                        "category": "Shelters"
                      }
                    }
                  ]
                }
                """.trimIndent(),
        )

        assertEquals(1, places.size)
        assertEquals("Ridge Camp", places.single().title)
        assertEquals("Shelters", places.single().category)
    }

    @Test
    fun `gpx parser imports waypoint nodes`() {
        val places = parseImportedMapPlaces(
            fileName = "track.gpx",
            content =
                """
                <gpx version="1.1" creator="test">
                  <wpt lat="49.2827" lon="-123.1207">
                    <name>Cache Site</name>
                    <desc>Water nearby</desc>
                    <type>Caches</type>
                  </wpt>
                </gpx>
                """.trimIndent(),
        )

        assertEquals(1, places.size)
        assertEquals("Cache Site", places.single().title)
        assertEquals("Water nearby", places.single().note)
        assertEquals("Caches", places.single().category)
    }

    @Test
    fun `kml parser imports placemark points`() {
        val places = parseImportedMapPlaces(
            fileName = "points.kml",
            content =
                """
                <kml>
                  <Document>
                    <Placemark>
                      <name>North Ridge</name>
                      <description>Primary shelter</description>
                      <Point>
                        <coordinates>-123.1207,49.2827,0</coordinates>
                      </Point>
                    </Placemark>
                  </Document>
                </kml>
                """.trimIndent(),
        )

        assertEquals(1, places.size)
        assertEquals("North Ridge", places.single().title)
    }

    @Test
    fun `kmz extractor loads embedded kml document`() {
        val kmzBytes = ByteArrayOutputStream().use { output ->
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry("doc.kml"))
                zip.write(
                    """
                    <kml>
                      <Document>
                        <Placemark>
                          <name>North Ridge</name>
                          <Point>
                            <coordinates>-123.1207,49.2827,0</coordinates>
                          </Point>
                        </Placemark>
                      </Document>
                    </kml>
                    """.trimIndent().toByteArray(),
                )
                zip.closeEntry()
            }
            output.toByteArray()
        }

        val content = extractKmzDocument(kmzBytes)

        assertTrue(checkNotNull(content).contains("<Placemark>"))
        assertEquals(1, parseImportedMapPlaces("archive.kmz", content).size)
    }

    @Test
    fun `bounded import reader rejects oversized files`() {
        val exception = assertThrows(IllegalStateException::class.java) {
            readBoundedInterchangeBytes(
                input = ByteArrayInputStream(ByteArray(6)),
                maxBytes = 5,
            )
        }

        assertTrue(exception.message.orEmpty().contains("too large"))
    }

    @Test
    fun `kmz extractor rejects oversized embedded kml document`() {
        val kmzBytes = ByteArrayOutputStream().use { output ->
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry("doc.kml"))
                zip.write("<kml><Document>".toByteArray())
                zip.write(ByteArray(32) { 'x'.code.toByte() })
                zip.write("</Document></kml>".toByteArray())
                zip.closeEntry()
            }
            output.toByteArray()
        }

        val exception = assertThrows(IllegalStateException::class.java) {
            extractKmzDocument(kmzBytes, maxExtractedBytes = 16)
        }

        assertTrue(exception.message.orEmpty().contains("too large"))
    }

    @Test
    fun `geojson export writes feature collection with titles`() {
        val payload = buildSavedPlacesGeoJson(
            listOf(
                SavedLocationSummary(
                    id = 1,
                    title = "Ridge Camp",
                    note = "Primary shelter",
                    category = "Shelters",
                    latitude = 49.2827,
                    longitude = -123.1207,
                    capturedAtEpochMillis = 100L,
                ),
            ),
        )

        assertTrue(payload.contains("\"FeatureCollection\""))
        assertTrue(payload.contains("\"Ridge Camp\""))
        assertTrue(payload.contains("\"category\": \"Shelters\""))
    }

    @Test
    fun `gpx place export writes waypoint entries`() {
        val payload = buildSavedPlacesGpx(
            listOf(
                SavedLocationSummary(
                    id = 1,
                    title = "Ridge Camp",
                    note = "Primary shelter",
                    category = "Shelters",
                    latitude = 49.2827,
                    longitude = -123.1207,
                    capturedAtEpochMillis = 100L,
                ),
            ),
        )

        assertTrue(payload.contains("<wpt lat=\"49.2827\" lon=\"-123.1207\">"))
        assertTrue(payload.contains("<name>Ridge Camp</name>"))
        assertTrue(payload.contains("<type>Shelters</type>"))
    }

    @Test
    fun `kml place export round trips through the place parser`() {
        val payload = buildSavedPlacesKml(
            listOf(
                SavedLocationSummary(
                    id = 1,
                    title = "Ridge Camp",
                    note = "Primary shelter",
                    category = "Shelters",
                    latitude = 49.2827,
                    longitude = -123.1207,
                    capturedAtEpochMillis = 100L,
                ),
            ),
        )

        val places = parseImportedMapPlaces(fileName = "waypoints.kml", content = payload)

        assertEquals(1, places.size)
        assertEquals("Ridge Camp", places.single().title)
    }

    @Test
    fun `gpx track parser imports track points`() {
        val points = parseImportedTrackPoints(
            fileName = "backtrack.gpx",
            content =
                """
                <gpx version="1.1" creator="test">
                  <trk>
                    <trkseg>
                      <trkpt lat="49.2827" lon="-123.1207">
                        <ele>12.0</ele>
                        <time>2026-04-18T12:00:00Z</time>
                      </trkpt>
                      <trkpt lat="49.2830" lon="-123.1210">
                        <time>2026-04-18T12:00:05Z</time>
                      </trkpt>
                    </trkseg>
                  </trk>
                </gpx>
                """.trimIndent(),
        )

        assertEquals(2, points.size)
        assertEquals(49.2827, points.first().latitude, 0.0)
        assertEquals(-123.1210, points.last().longitude, 0.0)
        assertEquals(12.0, points.first().altitudeMeters ?: 0.0, 0.0)
    }

    @Test
    fun `geojson track parser imports line string points`() {
        val points = parseImportedTrackPoints(
            fileName = "backtrack.geojson",
            content =
                """
                {
                  "type": "Feature",
                  "geometry": {
                    "type": "LineString",
                    "coordinates": [
                      [-123.1207, 49.2827],
                      [-123.1210, 49.2830, 15.0]
                    ]
                  }
                }
                """.trimIndent(),
        )

        assertEquals(2, points.size)
        assertEquals(49.2830, points.last().latitude, 0.0)
        assertEquals(15.0, points.last().altitudeMeters ?: 0.0, 0.0)
    }

    @Test
    fun `kml track parser imports line string coordinates`() {
        val points = parseImportedTrackPoints(
            fileName = "backtrack.kmz",
            content =
                """
                <kml>
                  <Document>
                    <Placemark>
                      <LineString>
                        <coordinates>
                          -123.1207,49.2827,0 -123.1210,49.2830,15
                        </coordinates>
                      </LineString>
                    </Placemark>
                  </Document>
                </kml>
                """.trimIndent(),
        )

        assertEquals(2, points.size)
        assertEquals(49.2830, points.last().latitude, 0.0)
        assertEquals(15.0, points.last().altitudeMeters ?: 0.0, 0.0)
    }

    @Test
    fun `gpx track export writes track segments`() {
        val payload = buildBacktrackTrailGpx(
            listOf(
                LocationSnapshot(
                    latitude = 49.2827,
                    longitude = -123.1207,
                    accuracyMeters = 4f,
                    capturedAtEpochMillis = 1_000L,
                    altitudeMeters = 10.0,
                ),
            ),
        )

        assertTrue(payload.contains("<trkseg>"))
        assertTrue(payload.contains("<trkpt lat=\"49.2827\" lon=\"-123.1207\">"))
        assertTrue(payload.contains("<ele>10.0</ele>"))
    }

    @Test
    fun `kml track export round trips through the track parser`() {
        val payload = buildBacktrackTrailKml(
            listOf(
                LocationSnapshot(
                    latitude = 49.2827,
                    longitude = -123.1207,
                    accuracyMeters = 4f,
                    capturedAtEpochMillis = 1_000L,
                    altitudeMeters = 10.0,
                ),
                LocationSnapshot(
                    latitude = 49.2830,
                    longitude = -123.1210,
                    accuracyMeters = 4f,
                    capturedAtEpochMillis = 2_000L,
                    altitudeMeters = 11.0,
                ),
            ),
        )

        val points = parseImportedTrackPoints(fileName = "trail.kml", content = payload)

        assertEquals(2, points.size)
        assertEquals(49.2830, points.last().latitude, 0.0)
    }

    @Test
    fun `kmz archive builder wraps kml content`() {
        val bytes = buildKmzArchive(
            entryName = "doc.kml",
            content = "<kml><Document /></kml>",
        )

        assertTrue(checkNotNull(extractKmzDocument(bytes)).contains("<Document"))
    }
}
