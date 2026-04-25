package com.vasyl.survivalai.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.vasyl.survivalai.core.data.db.entity.MeshPathPointEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MeshPathPointDao {
    @Query("SELECT * FROM mesh_path_points ORDER BY capturedAtMs ASC")
    fun observeAll(): Flow<List<MeshPathPointEntity>>

    @Query("SELECT * FROM mesh_path_points WHERE peerId = :peerId ORDER BY capturedAtMs ASC")
    fun observeForPeer(peerId: String): Flow<List<MeshPathPointEntity>>

    @Query("SELECT * FROM mesh_path_points WHERE peerId = :peerId ORDER BY capturedAtMs ASC")
    suspend fun getForPeer(peerId: String): List<MeshPathPointEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(point: MeshPathPointEntity): Long

    @Query("DELETE FROM mesh_path_points WHERE peerId = :peerId")
    suspend fun clearPeer(peerId: String)

    @Query("DELETE FROM mesh_path_points")
    suspend fun clearAll()

    @Query(
        """
        DELETE FROM mesh_path_points
        WHERE peerId = :peerId
          AND id NOT IN (
              SELECT id FROM mesh_path_points
              WHERE peerId = :peerId
              ORDER BY capturedAtMs DESC
              LIMIT :maxPoints
          )
        """,
    )
    suspend fun trimPeer(peerId: String, maxPoints: Int)
}
