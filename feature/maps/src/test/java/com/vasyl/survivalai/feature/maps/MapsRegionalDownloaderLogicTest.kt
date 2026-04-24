package com.vasyl.survivalai.feature.maps

import com.vasyl.survivalai.core.common.model.MapSourceOptionSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapsRegionalDownloaderLogicTest {

    @Test
    fun `regional selector groups options by pack group and summarizes subdivisions`() {
        val groups = listOf(
            option(id = "can-full", groupLabel = "Canada", regionLabel = "Country"),
            option(id = "can-bc", groupLabel = "Canada", regionLabel = "Province"),
            option(id = "usa-full", groupLabel = "United States", regionLabel = "Country"),
            option(id = "usa-wa", groupLabel = "United States", regionLabel = "State"),
        ).groupOptionsForRegionalSelector()

        assertEquals(2, groups.size)
        assertTrue(groups.first { it.label == "Canada" }.summary.contains("province"))
        assertTrue(groups.first { it.label == "United States" }.summary.contains("state"))
    }

    @Test
    fun `regional selector resolves first option id for group`() {
        val options = listOf(
            option(id = "can-full", groupLabel = "Canada", regionLabel = "Country"),
            option(id = "can-bc", groupLabel = "Canada", regionLabel = "Province"),
        )

        assertEquals("can-full", options.firstOptionIdForGroup("Canada"))
    }

    private fun option(
        id: String,
        groupLabel: String,
        regionLabel: String,
    ): MapSourceOptionSummary = MapSourceOptionSummary(
        id = id,
        generatedPackId = id,
        sourcePackId = "source-$groupLabel",
        title = id,
        regionLabel = regionLabel,
        groupLabel = groupLabel,
        fileName = "$id.zip",
        sizeBytes = 1024L,
        description = "Test option",
        formatSpec = "MapLibre package",
        providerLabel = "Test",
        downloadUrl = "https://example.com/$id.zip",
        sourceUrl = "https://example.com/$id",
        tags = emptyList(),
        warning = "",
    )
}
