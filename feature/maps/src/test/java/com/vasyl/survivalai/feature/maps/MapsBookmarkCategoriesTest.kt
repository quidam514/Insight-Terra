package com.vasyl.survivalai.feature.maps

import com.vasyl.survivalai.core.common.model.SavedLocationSummary
import org.junit.Assert.assertEquals
import org.junit.Test

class MapsBookmarkCategoriesTest {

    @Test
    fun `build bookmark categories includes unsorted bucket and sorted collections`() {
        val categories = buildBookmarkCategories(
            listOf(
                savedLocation(title = "Alpha", category = ""),
                savedLocation(title = "Bravo", category = "Shelters"),
                savedLocation(title = "Charlie", category = "Caches"),
                savedLocation(title = "Delta", category = "Shelters"),
            ),
        )

        assertEquals(listOf("", "Caches", "Shelters"), categories)
    }

    @Test
    fun `filter saved locations by category supports all and unsorted`() {
        val savedLocations = listOf(
            savedLocation(title = "Alpha", category = ""),
            savedLocation(title = "Bravo", category = "Shelters"),
        )

        assertEquals(2, filterSavedLocationsByCategory(savedLocations, null).size)
        assertEquals(listOf("Alpha"), filterSavedLocationsByCategory(savedLocations, "").map { it.title })
        assertEquals(listOf("Bravo"), filterSavedLocationsByCategory(savedLocations, "Shelters").map { it.title })
    }

    @Test
    fun `bookmark category display labels stay user friendly`() {
        assertEquals("All", bookmarkCategoryDisplayLabel(null))
        assertEquals("Unsorted", bookmarkCategoryDisplayLabel(""))
        assertEquals("Shelters", bookmarkCategoryDisplayLabel("Shelters"))
    }

    private fun savedLocation(title: String, category: String): SavedLocationSummary = SavedLocationSummary(
        id = title.hashCode().toLong(),
        title = title,
        note = "",
        category = category,
        latitude = 0.0,
        longitude = 0.0,
        capturedAtEpochMillis = 1L,
    )
}
