package com.vasyl.survivalai.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.vasyl.survivalai.core.data.db.entity.MeshPeerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MeshPeerDao {
    @Query("SELECT * FROM mesh_peers WHERE isNearby = 1 ORDER BY lastSeenAtMs DESC")
    fun observeNearbyPeers(): Flow<List<MeshPeerEntity>>

    @Query("SELECT * FROM mesh_peers ORDER BY lastSeenAtMs DESC")
    fun observeAllPeers(): Flow<List<MeshPeerEntity>>

    @Query("SELECT * FROM mesh_peers WHERE peerId = :peerId")
    suspend fun getPeerById(peerId: String): MeshPeerEntity?

    @Query("SELECT * FROM mesh_peers WHERE isNearby = 1 ORDER BY lastSeenAtMs DESC")
    suspend fun getNearbyPeers(): List<MeshPeerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPeer(peer: MeshPeerEntity)

    @Query("UPDATE mesh_peers SET isNearby = 0")
    suspend fun markAllPeersUnavailable()

    @Query("DELETE FROM mesh_peers")
    suspend fun clearAll()
}
