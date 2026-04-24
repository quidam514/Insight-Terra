package com.vasyl.survivalai.core.common.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoMathAndPackModelsTest {

    @Test
    fun `calculateNavigationVector returns expected distance and bearing`() {
        val vector = calculateNavigationVector(
            latitudeA = 43.6532,
            longitudeA = -79.3832,
            latitudeB = 45.5017,
            longitudeB = -73.5673,
        )

        assertEquals(504_000.0, vector.distanceMeters, 5_000.0)
        assertEquals(66.0, vector.bearingDegrees, 5.0)
    }

    @Test
    fun `totalTrailDistanceMeters returns zero for fewer than two points`() {
        val trail = listOf(
            LocationSnapshot(
                latitude = 43.6532,
                longitude = -79.3832,
                accuracyMeters = 5f,
                capturedAtEpochMillis = 1L,
            ),
        )

        assertEquals(0.0, totalTrailDistanceMeters(trail), 0.0)
    }

    @Test
    fun `totalTrailDistanceMeters sums segment distances`() {
        val trail = listOf(
            LocationSnapshot(43.6532, -79.3832, 5f, 1L),
            LocationSnapshot(43.7000, -79.4000, 5f, 2L),
            LocationSnapshot(43.7615, -79.4111, 5f, 3L),
        )

        val totalDistance = totalTrailDistanceMeters(trail)

        assertTrue(totalDistance > 12_000.0)
        assertTrue(totalDistance < 13_500.0)
    }

    @Test
    fun `map source option conversion preserves source metadata`() {
        val sourceOption = MapSourceOptionSummary(
            id = "geofabrik-ontario",
            generatedPackId = "maps-geofabrik-ontario-pbf",
            sourcePackId = "maps-geofabrik-regional-extracts",
            title = "Ontario Raw Extract",
            regionLabel = "Ontario",
            groupLabel = "North America",
            fileName = "ontario-latest.osm.pbf",
            sizeBytes = 123_456L,
            description = "Province extract",
            formatSpec = "OSM PBF",
            providerLabel = "Geofabrik",
            downloadUrl = "https://download.example/ontario.osm.pbf",
            sourceUrl = "https://source.example/ontario.html",
            tags = listOf("Maps", "Raw Extract"),
            warning = "Raw source file",
        )

        val generatedJob = sourceOption.toGeneratedMapDownloadJob()
        val generatedPack = generatedJob.toPackStoreSummary()

        assertEquals(sourceOption.generatedPackId, generatedJob.packId)
        assertEquals(sourceOption.sourceUrl, generatedPack.sourceUrl)
        assertEquals(PackCategory.Maps, generatedPack.category)
        assertEquals(PackStoreDeliveryMode.DirectDownload, generatedPack.deliveryMode)
        assertEquals("Storage bound", generatedPack.hardwareFit)
    }

    @Test
    fun `generated map job falls back to download url when source metadata is blank`() {
        val generatedPack = GeneratedMapDownloadJob(
            packId = "maps-boundary-overlay-custom",
            sourcePackId = "maps-custom-catalog",
            title = "Custom Overlay",
            fileName = "custom-overlay.geojson",
            sizeBytes = 42L,
            description = "custom",
            formatSpec = "GeoJSON",
            providerLabel = "Custom",
            downloadUrl = "https://download.example/custom-overlay.geojson",
            sourceUrl = "",
            tags = listOf("Maps"),
            warning = "",
        ).toPackStoreSummary()

        assertEquals("https://download.example/custom-overlay.geojson", generatedPack.sourceUrl)
        assertEquals(PackCategory.Maps, generatedPack.category)
    }

    @Test
    fun `geoboundaries map conversion keeps metadata source url for overlay rendering`() {
        val sourceOption = MapSourceOptionSummary(
            id = "maps-boundary-overlay-ontario",
            generatedPackId = "maps-boundary-overlay-ontario",
            sourcePackId = "maps-boundary-overlay-catalog",
            title = "Ontario",
            regionLabel = "Province",
            groupLabel = "Canada",
            fileName = "ontario-boundary-overlay.geojson",
            sizeBytes = 0L,
            description = "Ontario boundary overlay",
            formatSpec = "GeoJSON boundary overlay",
            providerLabel = "geoBoundaries",
            downloadUrl = "https://www.geoboundaries.org/gbOpen/CAN/ADM1/ontario.geojson",
            sourceUrl = "https://www.geoboundaries.org/api/current/gbOpen/CAN/ADM1/",
            tags = listOf("Maps", "GeoJSON", "Boundary", "Overlay"),
            warning = "Boundary overlay",
        )

        val generatedPack = sourceOption.toGeneratedMapDownloadJob().toPackStoreSummary()

        assertEquals(sourceOption.sourceUrl, generatedPack.sourceUrl)
    }

    @Test
    fun `knowledge vault source option conversion produces direct download pack`() {
        val sourceOption = KnowledgeVaultSourceOptionSummary(
            id = "wikipedia-en-all-mini",
            generatedPackId = "vault-wikipedia-en-all-mini-2026-03",
            sourcePackId = "vault-wikipedia-catalog",
            title = "English Wikipedia All Articles (Mini)",
            languageLabel = "English",
            groupLabel = "Full Encyclopedias",
            variantLabel = "Mini",
            fileName = "wikipedia_en_all_mini_2026-03.zim",
            sizeBytes = 12_345L,
            description = "Compact English Wikipedia package",
            formatSpec = "ZIM",
            providerLabel = "Wikimedia / Kiwix",
            downloadUrl = "https://dumps.wikimedia.org/kiwix/zim/wikipedia/wikipedia_en_all_mini_2026-03.zim",
            sourceUrl = "https://dumps.wikimedia.org/kiwix/zim/wikipedia/",
            tags = listOf("Wikipedia", "English", "Mini"),
            warning = "Large download",
        )

        val generatedPack = sourceOption.toPackStoreSummary()

        assertEquals(PackCategory.KnowledgeVault, generatedPack.category)
        assertEquals(PackStoreDeliveryMode.DirectDownload, generatedPack.deliveryMode)
        assertEquals(sourceOption.downloadUrl, generatedPack.sourceUrl)
        assertEquals("Storage bound", generatedPack.hardwareFit)
    }

    @Test
    fun `geo bounds contains supports antimeridian crossing ranges`() {
        val bounds = GeoBounds(
            north = 65.0,
            south = 45.0,
            west = 170.0,
            east = -170.0,
        )

        assertTrue(bounds.contains(latitude = 55.0, longitude = 179.5))
        assertTrue(bounds.contains(latitude = 55.0, longitude = -179.5))
        assertFalse(bounds.contains(latitude = 55.0, longitude = -150.0))
        assertFalse(bounds.contains(latitude = 30.0, longitude = 179.5))
    }

    @Test
    fun `geo bounds center longitude wraps correctly across antimeridian`() {
        val bounds = GeoBounds(
            north = 70.0,
            south = 50.0,
            west = 170.0,
            east = -170.0,
        )

        assertEquals(180.0, kotlin.math.abs(bounds.centerLongitude()), 0.0001)
    }

    @Test
    fun `geo bounds preserve global extents around zero longitude`() {
        val bounds = GeoBounds(
            north = 85.0,
            south = -85.0,
            west = -180.0,
            east = 180.0,
        )

        assertTrue(bounds.contains(latitude = 0.0, longitude = 0.0))
        assertTrue(bounds.contains(latitude = 12.0, longitude = 140.0))
        assertTrue(bounds.contains(latitude = -12.0, longitude = -140.0))
        assertEquals(0.0, bounds.centerLongitude(), 0.0001)
    }
}
