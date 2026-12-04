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
class MapsRepositorySavedTracksTest {

    @Test
    fun `saved tracks persist summaries and points across repository recreation`() {
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            val storageManager = StorageManager(context)
            storageManager.mapsDirectory().deleteRecursively()
            storageManager.mapsDirectory().mkdirs()

            val firstRepository = MapsRepository(FakeMapsDao(), storageManager)
            val summary = firstRepository.saveTrack(
                title = "Patrol Loop",
                points = listOf(
                    LocationSnapshot(49.2829, -123.1205, 4.0f, 3_000L),
                    LocationSnapshot(49.2827, -123.1207, 5.0f, 1_000L),
                    LocationSnapshot(49.2828, -123.1206, 4.5f, 2_000L),
                ),
                sourceLabel = "Import",
            )

            val firstSummaries = firstRepository.observeSavedTracks().first()
            assertEquals(listOf("Patrol Loop"), firstSummaries.map { it.title })
            assertEquals(3, firstSummaries.first().pointCount)
            assertTrue(firstSummaries.first().distanceMeters > 0.0)

            val restoredRepository = MapsRepository(FakeMapsDao(), storageManager)
            restoredRepository.awaitStartupSeed()
            val restoredSummary = restoredRepository.observeSavedTracks().first().single()
            val restoredTrack = restoredRepository.loadSavedTrack(summary.id)

            assertEquals("Patrol Loop", restoredSummary.title)
            assertEquals("Import", restoredSummary.sourceLabel)
            assertEquals(3, restoredTrack?.points?.size)
            assertEquals(1_000L, restoredTrack?.points?.first()?.capturedAtEpochMillis)
            assertEquals(3_000L, restoredTrack?.points?.last()?.capturedAtEpochMillis)

            val renamed = restoredRepository.updateSavedTrackTitle(summary.id, "Renamed Loop")
            assertEquals("Renamed Loop", renamed?.title)
            assertEquals("Renamed Loop", restoredRepository.observeSavedTracks().first().single().title)

            assertTrue(restoredRepository.deleteSavedTrack(summary.id))
            assertTrue(restoredRepository.observeSavedTracks().first().isEmpty())
        }
    }
}

private class FakeMapsDao : MapsDao {
    private val locations = MutableStateFlow<List<SavedLocationEntity>>(emptyList())

    override suspend fun insert(location: SavedLocationEntity): Long = location.id

    override fun observeAll(): Flow<List<SavedLocationEntity>> = locations

    override suspend fun updateLocation(
        locationId: Long,
        title: String,
        note: String,
        category: String,
    ) = Unit

    override suspend fun deleteById(locationId: Long) = Unit
}
