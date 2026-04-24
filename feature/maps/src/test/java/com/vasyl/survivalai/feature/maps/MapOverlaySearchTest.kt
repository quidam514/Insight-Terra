package com.vasyl.survivalai.feature.maps

import com.vasyl.survivalai.core.common.model.GpsTelemetry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon

class MapOverlaySearchTest {

    @Test
    fun `overlay search returns matching annotated feature`() {
        val feature = Feature.fromGeometry(Point.fromLngLat(-123.1207, 49.2827)).apply {
            addStringProperty("name", "Cache Site")
            addStringProperty("category", "Supply")
            addStringProperty("description", "Emergency waypoint cache")
        }

        val results = buildOverlaySearchResults(
            query = "cache",
            overlayFeatures = FeatureCollection.fromFeatures(listOf(feature)),
            telemetry = GpsTelemetry(
                latitude = 49.2801,
                longitude = -123.1171,
            ),
        )

        assertEquals(1, results.size)
        assertEquals("Cache Site", results.single().place.title)
        assertEquals("Supply", results.single().place.category)
        assertTrue(results.single().supportingText.contains("Collection: Supply"))
        assertTrue(results.single().supportingText.contains("49.28270, -123.12070"))
    }

    @Test
    fun `overlay selection falls back to polygon anchor point`() {
        val polygon = Feature.fromGeometry(
            Polygon.fromLngLats(
                listOf(
                    listOf(
                        Point.fromLngLat(-123.1210, 49.2820),
                        Point.fromLngLat(-123.1190, 49.2820),
                        Point.fromLngLat(-123.1190, 49.2840),
                        Point.fromLngLat(-123.1210, 49.2840),
                        Point.fromLngLat(-123.1210, 49.2820),
                    ),
                ),
            ),
        ).apply {
            addStringProperty("title", "Observation Sector")
            addStringProperty("group", "North Ridge")
        }

        val place = polygon.toOverlayPlaceSelectionOrNull()

        assertNotNull(place)
        assertEquals("Observation Sector", place?.title)
        assertEquals("North Ridge", place?.category)
        assertEquals(49.2828, place?.latitude ?: 0.0, 0.0001)
        assertEquals(-123.1202, place?.longitude ?: 0.0, 0.0001)
    }

    @Test
    fun `merge overlay feature collections combines supporting overlays`() {
        val first = Feature.fromGeometry(Point.fromLngLat(-123.1207, 49.2827)).apply {
            addStringProperty("name", "Cache Site")
        }
        val second = Feature.fromGeometry(Point.fromLngLat(-123.1180, 49.2810)).apply {
            addStringProperty("name", "Ridge Camp")
        }

        val merged = mergeOverlayFeatureCollections(
            listOf(
                FeatureCollection.fromFeatures(listOf(first)),
                FeatureCollection.fromFeatures(listOf(second)),
            ),
        )

        assertNotNull(merged)
        assertEquals(2, merged?.features()?.size)
    }
}
