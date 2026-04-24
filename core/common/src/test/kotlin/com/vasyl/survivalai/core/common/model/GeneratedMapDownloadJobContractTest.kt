package com.vasyl.survivalai.core.common.model

import org.junit.Assert.assertEquals
import org.junit.Test

class GeneratedMapDownloadJobContractTest {

    @Test
    fun `generated map pack keeps download url separate from metadata source`() {
        val pack = GeneratedMapDownloadJob(
            packId = "maps-ontario",
            sourcePackId = "maps-catalog",
            title = "Ontario",
            fileName = "ontario.geojson",
            sizeBytes = 42L,
            description = "Province overlay",
            formatSpec = "GeoJSON",
            providerLabel = "geoBoundaries",
            downloadUrl = "https://downloads.example.test/ontario.geojson",
            sourceUrl = "https://catalog.example.test/ontario",
            tags = listOf("Maps"),
            warning = "",
        ).toPackStoreSummary()

        assertEquals("https://catalog.example.test/ontario", pack.sourceUrl)
        assertEquals("https://downloads.example.test/ontario.geojson", pack.downloadUrl)
    }
}
