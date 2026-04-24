package com.vasyl.survivalai.core.data.repository

import com.vasyl.survivalai.core.common.model.RecentMapPlaceSummary
import org.junit.Assert.assertEquals
import org.junit.Test

class MapsRepositoryRecentSearchesTest {

    @Test
    fun `recent searches move duplicates to the front`() {
        val first = recentPlace(title = "North Ridge", latitude = 51.0, longitude = -115.0)
        val second = recentPlace(title = "Cache Site", latitude = 49.2, longitude = -123.1)
        val duplicate = recentPlace(title = "North Ridge", latitude = 51.0, longitude = -115.0)
            .copy(recordedAtEpochMillis = 999L)

        val updated = updateRecentMapSearches(
            existing = listOf(first, second),
            candidate = duplicate,
        )

        assertEquals(listOf("North Ridge", "Cache Site"), updated.map { it.title })
        assertEquals(999L, updated.first().recordedAtEpochMillis)
    }

    @Test
    fun `recent searches keep only the latest eight entries`() {
        val existing = (1..8).map { index ->
            recentPlace(
                title = "Place $index",
                latitude = index.toDouble(),
                longitude = -index.toDouble(),
            )
        }

        val updated = updateRecentMapSearches(
            existing = existing,
            candidate = recentPlace(title = "Newest", latitude = 99.0, longitude = -99.0),
        )

        assertEquals(8, updated.size)
        assertEquals("Newest", updated.first().title)
        assertEquals("Place 7", updated.last().title)
    }

    private fun recentPlace(
        title: String,
        latitude: Double,
        longitude: Double,
    ): RecentMapPlaceSummary = RecentMapPlaceSummary(
        title = title,
        latitude = latitude,
        longitude = longitude,
        source = "SearchResult",
        recordedAtEpochMillis = title.hashCode().toLong(),
    )
}
