package com.vasyl.survivalai.core.data.repository

import com.vasyl.survivalai.core.common.model.LocationSnapshot
import com.vasyl.survivalai.core.data.db.dao.MapsDao
import com.vasyl.survivalai.core.data.db.entity.SavedLocationEntity
import com.vasyl.survivalai.core.storage.StorageManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class MapsRepositorySavedLocationsTest {
    @Test
    fun `saved locations normalize blank and duplicate titles`() {
        runBlocking {
            val repository = MapsRepository(
                mapsDao = SavedLocationsDao(),
                storageManager = StorageManager(RuntimeEnvironment.getApplication()),
            )

            repository.saveLocation(
                title = "  ",
                note = "  note  ",
                snapshot = LocationSnapshot(49.2827, -123.1207, 5f, 1_000L),
                category = "  Camps  ",
            )
            repository.saveLocation(
                title = "Untitled waypoint",
                note = "Second",
                snapshot = LocationSnapshot(49.2828, -123.1208, 5f, 2_000L),
            )

            val titles = repository.observeSavedLocations().first().map { it.title }.sorted()

            assertEquals(listOf("Untitled waypoint", "Untitled waypoint (2)"), titles)
        }
    }

    @Test
    fun `saved locations ignore corrupted coordinate rows`() {
        runBlocking {
            val dao = SavedLocationsDao(
                initial = listOf(
                    SavedLocationEntity(
                        id = 1L,
                        title = "Broken",
                        note = "Invalid latitude",
                        latitude = 120.0,
                        longitude = -123.1207,
                        capturedAt = 1_000L,
                    ),
                    SavedLocationEntity(
                        id = 2L,
                        title = "Valid",
                        note = "",
                        latitude = 49.2827,
                        longitude = -123.1207,
                        capturedAt = 2_000L,
                    ),
                ),
            )
            val repository = MapsRepository(dao, StorageManager(RuntimeEnvironment.getApplication()))

            val locations = repository.observeSavedLocations().first()

            assertEquals(listOf("Valid"), locations.map { it.title })
        }
    }

    @Test
    fun `saving locations rejects invalid coordinates and capture time`() {
        runBlocking {
            val repository = MapsRepository(
                mapsDao = SavedLocationsDao(),
                storageManager = StorageManager(RuntimeEnvironment.getApplication()),
            )

            val invalidLatitude = runCatching {
                repository.saveLocation("Bad latitude", "", latitude = Double.NaN, longitude = -123.1207, capturedAtEpochMillis = 1_000L)
            }
            val invalidLongitude = runCatching {
                repository.saveLocation("Bad longitude", "", latitude = 49.2827, longitude = 181.0, capturedAtEpochMillis = 1_000L)
            }
            val invalidCaptureTime = runCatching {
                repository.saveLocation("Bad time", "", latitude = 49.2827, longitude = -123.1207, capturedAtEpochMillis = 0L)
            }

            assertTrue(invalidLatitude.exceptionOrNull() is IllegalArgumentException)
            assertTrue(invalidLongitude.exceptionOrNull() is IllegalArgumentException)
            assertTrue(invalidCaptureTime.exceptionOrNull() is IllegalArgumentException)
            assertEquals(emptyList<String>(), repository.observeSavedLocations().first().map { it.title })
        }
    }

    @Test
    fun `updating saved locations trims metadata and avoids duplicate titles`() {
        runBlocking {
            val dao = SavedLocationsDao(
                initial = listOf(
                    SavedLocationEntity(
                        id = 1L,
                        title = "Base Camp",
                        note = "",
                        latitude = 49.2827,
                        longitude = -123.1207,
                        capturedAt = 1_000L,
                    ),
                    SavedLocationEntity(
                        id = 2L,
                        title = "Ridge",
                        note = "",
                        latitude = 49.3,
                        longitude = -123.1,
                        capturedAt = 2_000L,
                    ),
                ),
            )
            val repository = MapsRepository(dao, StorageManager(RuntimeEnvironment.getApplication()))

            repository.updateLocation(
                locationId = 2L,
                title = " base camp ",
                note = "  marked from map  ",
                category = "  Camps  ",
            )

            val updated = repository.observeSavedLocations().first().first { it.id == 2L }
            assertEquals("base camp (2)", updated.title)
            assertEquals("marked from map", updated.note)
            assertEquals("Camps", updated.category)
        }
    }

    @Test
    fun `saved locations ignore corrupted longitude and capture time rows`() {
        runBlocking {
            val dao = SavedLocationsDao(
                initial = listOf(
                    SavedLocationEntity(
                        id = 1L,
                        title = "Bad longitude",
                        note = "",
                        latitude = 49.2827,
                        longitude = -181.0,
                        capturedAt = 1_000L,
                    ),
                    SavedLocationEntity(
                        id = 2L,
                        title = "Bad time",
                        note = "",
                        latitude = 49.2827,
                        longitude = -123.1207,
                        capturedAt = 0L,
                    ),
                    SavedLocationEntity(
                        id = 3L,
                        title = "Valid",
                        note = "",
                        latitude = 49.2827,
                        longitude = -123.1207,
                        capturedAt = 2_000L,
                    ),
                ),
            )
            val repository = MapsRepository(dao, StorageManager(RuntimeEnvironment.getApplication()))

            val locations = repository.observeSavedLocations().first()

            assertEquals(listOf("Valid"), locations.map { it.title })
        }
    }

    @Test
    fun `corrupted hidden rows do not reserve saved location titles`() {
        runBlocking {
            val dao = SavedLocationsDao(
                initial = listOf(
                    SavedLocationEntity(
                        id = 1L,
                        title = "Base Camp",
                        note = "Invalid latitude",
                        latitude = 120.0,
                        longitude = -123.1207,
                        capturedAt = 1_000L,
                    ),
                ),
            )
            val repository = MapsRepository(dao, StorageManager(RuntimeEnvironment.getApplication()))

            repository.saveLocation(
                title = "Base Camp",
                note = "Visible",
                latitude = 49.2827,
                longitude = -123.1207,
                capturedAtEpochMillis = 2_000L,
            )

            val locations = repository.observeSavedLocations().first()
            assertEquals(listOf("Base Camp"), locations.map { it.title })
        }
    }
}

private class SavedLocationsDao(
    initial: List<SavedLocationEntity> = emptyList(),
) : MapsDao {
    private var nextId = (initial.maxOfOrNull(SavedLocationEntity::id) ?: 0L) + 1L
    private val locations = MutableStateFlow(initial)

    override suspend fun insert(location: SavedLocationEntity): Long {
        val resolvedId = location.id.takeIf { it != 0L } ?: nextId++
        locations.value = listOf(location.copy(id = resolvedId)) + locations.value.filterNot { it.id == resolvedId }
        return resolvedId
    }

    override fun observeAll(): Flow<List<SavedLocationEntity>> = locations

    override suspend fun updateLocation(
        locationId: Long,
        title: String,
        note: String,
        category: String,
    ) {
        locations.value = locations.value.map { location ->
            if (location.id == locationId) {
                location.copy(title = title, note = note, category = category)
            } else {
                location
            }
        }
    }

    override suspend fun deleteById(locationId: Long) {
        locations.value = locations.value.filterNot { it.id == locationId }
    }
}
