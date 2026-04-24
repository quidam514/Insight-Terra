package com.vasyl.survivalai.feature.maps
import com.vasyl.survivalai.core.common.model.GpsTelemetry
import com.vasyl.survivalai.core.common.model.LocationSnapshot
import com.vasyl.survivalai.core.common.model.RecentMapPlaceSummary
import com.vasyl.survivalai.core.common.model.SavedLocationSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon

class MapExperienceModelsTest {
    @Test
    fun `search results include coordinate pin when coordinates are entered`() {
        val results = buildSearchResults(
            query = "49.2827, -123.1207",
            savedLocations = listOf(
                SavedLocationSummary(
                    id = 7,
                    title = "Harbor lookout",
                    note = "Emergency cache",
                    category = "Watchpoints",
                    latitude = 49.28,
                    longitude = -123.11,
                    capturedAtEpochMillis = 100L,
                ),
            ),
            telemetry = GpsTelemetry(
                latitude = 49.281,
                longitude = -123.119,
                lastFixEpochMillis = 200L,
            ),
        )

        assertTrue(results.any { it.place.source == MapPlaceSource.SearchResult })
    }

    @Test
    fun `search results include matching saved place`() {
        val results = buildSearchResults(
            query = "harbor",
            savedLocations = listOf(
                SavedLocationSummary(
                    id = 7,
                    title = "Harbor lookout",
                    note = "Emergency cache",
                    latitude = 49.28,
                    longitude = -123.11,
                    capturedAtEpochMillis = 100L,
                ),
            ),
            telemetry = GpsTelemetry(),
        )

        assertTrue(results.any { it.place.title == "Harbor lookout" })
    }

    @Test
    fun `search results match saved place category`() {
        val results = buildSearchResults(
            query = "watchpoints",
            savedLocations = listOf(
                SavedLocationSummary(
                    id = 7,
                    title = "Harbor lookout",
                    note = "Emergency cache",
                    category = "Watchpoints",
                    latitude = 49.28,
                    longitude = -123.11,
                    capturedAtEpochMillis = 100L,
                ),
            ),
            telemetry = GpsTelemetry(),
        )

        assertTrue(results.any { it.place.title == "Harbor lookout" })
    }

    @Test
    fun `route preview computes distance eta and bearing from current fix`() {
        val preview = buildRoutePreview(
            routeMode = MapRouteMode.Cycle,
            currentFix = LocationSnapshot(
                latitude = 49.2827,
                longitude = -123.1207,
                accuracyMeters = 4f,
                capturedAtEpochMillis = 1_000L,
            ),
            destination = MapPlaceSelection(
                title = "Trailhead",
                latitude = 49.294,
                longitude = -123.136,
                source = MapPlaceSource.DroppedPin,
            ),
        )

        assertNotNull(preview)
        assertTrue(checkNotNull(preview).distanceMeters > 0.0)
        assertTrue(preview.etaMinutes >= 1)
        assertNotNull(preview.bearingDegrees)
    }

    @Test
    fun `saved place selection retains source and note`() {
        val selection = SavedLocationSummary(
            id = 42,
            title = "North Ridge",
            note = "Shelter nearby",
            category = "Shelters",
            latitude = 51.0,
            longitude = -115.0,
            capturedAtEpochMillis = 500L,
        ).toMapPlaceSelection()

        assertEquals(MapPlaceSource.SavedLocation, selection.source)
        assertEquals("Shelter nearby", selection.note)
        assertEquals("Shelters", selection.category)
        assertEquals("Saved place • Shelters", selection.subtitle)
        assertEquals(42L, selection.id)
    }

    @Test
    fun `recent search results render saved place metadata`() {
        val results = buildRecentSearchResults(
            recentSearches = listOf(
                RecentMapPlaceSummary(
                    id = 42,
                    title = "North Ridge",
                    subtitle = "Saved place • Shelters",
                    note = "Shelter nearby",
                    category = "Shelters",
                    latitude = 51.0,
                    longitude = -115.0,
                    source = MapPlaceSource.SavedLocation.name,
                ),
            ),
            telemetry = GpsTelemetry(
                latitude = 51.1,
                longitude = -115.1,
                lastFixEpochMillis = 500L,
            ),
        )

        assertEquals(1, results.size)
        assertEquals(MapPlaceSource.SavedLocation, results.single().place.source)
        assertTrue(results.single().supportingText.contains("Collection: Shelters"))
    }

    @Test
    fun `runtime search results merge after local results without duplicates`() {
        val localResult = MapSearchResultUi(
            place = MapPlaceSelection(
                id = 7L,
                title = "Harbor lookout",
                latitude = 49.28,
                longitude = -123.11,
                source = MapPlaceSource.SavedLocation,
            ),
            supportingText = "Local",
        )
        val duplicateRuntimeResult = MapSearchResultUi(
            place = MapPlaceSelection(
                id = 7L,
                title = "Harbor lookout",
                latitude = 49.28,
                longitude = -123.11,
                source = MapPlaceSource.SearchResult,
            ),
            supportingText = "Runtime",
        )
        val runtimeOnlyResult = MapSearchResultUi(
            place = MapPlaceSelection(
                title = "Field hospital",
                latitude = 49.281,
                longitude = -123.115,
                source = MapPlaceSource.SearchResult,
            ),
            supportingText = "Runtime",
        )

        val merged = mergeSearchResults(
            primary = listOf(localResult),
            secondary = listOf(duplicateRuntimeResult, runtimeOnlyResult),
        )

        assertEquals(2, merged.size)
        assertEquals("Harbor lookout", merged.first().place.title)
        assertEquals("Field hospital", merged.last().place.title)
    }

    @Test
    fun `overlay merge filters unlabeled point noise but keeps intentional features`() {
        val namedPoint = Feature.fromGeometry(Point.fromLngLat(-79.3832, 43.6532)).apply {
            addStringProperty("name", "Trail marker")
        }
        val noisyPoint = Feature.fromGeometry(Point.fromLngLat(-79.38, 43.65))
        val debugPoint = Feature.fromGeometry(Point.fromLngLat(-79.381, 43.651)).apply {
            addStringProperty("layer", "debug-sample")
        }

        val merged = mergeOverlayFeatureCollections(
            listOf(
                FeatureCollection.fromFeatures(listOf(namedPoint, noisyPoint, debugPoint)),
            ),
        )

        assertNotNull(merged)
        assertEquals(1, merged?.features()?.size)
        assertEquals("Trail marker", merged?.features()?.single()?.getStringProperty("name"))
    }

    @Test
    fun `overlay merge filters debug labeled non point features`() {
        val debugLine = Feature.fromGeometry(
            LineString.fromLngLats(
                listOf(
                    Point.fromLngLat(-79.40, 43.64),
                    Point.fromLngLat(-79.39, 43.65),
                ),
            ),
        ).apply {
            addStringProperty("layer", "debug-sample")
            addStringProperty("title", "Internal QA segment")
        }
        val routeLine = Feature.fromGeometry(
            LineString.fromLngLats(
                listOf(
                    Point.fromLngLat(-79.41, 43.66),
                    Point.fromLngLat(-79.38, 43.68),
                ),
            ),
        ).apply {
            addStringProperty("title", "North access route")
        }

        val merged = mergeOverlayFeatureCollections(
            listOf(
                FeatureCollection.fromFeatures(listOf(debugLine, routeLine)),
            ),
        )

        assertNotNull(merged)
        assertEquals(1, merged?.features()?.size)
        assertEquals("North access route", merged?.features()?.single()?.getStringProperty("title"))
    }

    @Test
    fun `overlay merge keeps legitimate feature names that include test terminology`() {
        val rangePoint = Feature.fromGeometry(Point.fromLngLat(-123.1207, 49.2827)).apply {
            addStringProperty("name", "Test Range")
            addStringProperty("category", "Training")
        }

        val merged = mergeOverlayFeatureCollections(
            listOf(
                FeatureCollection.fromFeatures(listOf(rangePoint)),
            ),
        )

        assertNotNull(merged)
        assertEquals(1, merged?.features()?.size)
        assertEquals("Test Range", merged?.features()?.single()?.getStringProperty("name"))
    }

    @Test
    fun `overlay selection anchor stays near antimeridian for dateline crossing polygon`() {
        val polygon = Feature.fromGeometry(
            Polygon.fromLngLats(
                listOf(
                    listOf(
                        Point.fromLngLat(179.8, 10.0),
                        Point.fromLngLat(-179.8, 10.0),
                        Point.fromLngLat(-179.8, 11.0),
                        Point.fromLngLat(179.8, 11.0),
                        Point.fromLngLat(179.8, 10.0),
                    ),
                ),
            ),
        ).apply {
            addStringProperty("title", "Dateline sector")
            addStringProperty("group", "Boundary")
        }

        val place = polygon.toOverlayPlaceSelectionOrNull()

        assertNotNull(place)
        assertTrue(kotlin.math.abs(checkNotNull(place).longitude) > 170.0)
    }
}
