package com.vasyl.survivalai.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.vasyl.survivalai.core.data.db.entity.SavedLocationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MapsDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(location: SavedLocationEntity): Long

    @Query("SELECT * FROM saved_locations ORDER BY capturedAt DESC")
    fun observeAll(): Flow<List<SavedLocationEntity>>

    @Query(
        """
        UPDATE saved_locations
        SET title = :title,
            note = :note,
            category = :category
        WHERE id = :locationId
        """,
    )
    suspend fun updateLocation(
        locationId: Long,
        title: String,
        note: String,
        category: String,
    )

    @Query("DELETE FROM saved_locations WHERE id = :locationId")
    suspend fun deleteById(locationId: Long)
}
