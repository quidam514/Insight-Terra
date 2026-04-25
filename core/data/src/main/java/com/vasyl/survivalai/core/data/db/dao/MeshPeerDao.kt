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

    @Query("SELECT * FROM mesh_peers WHERE contactState IN ('CONTACT', 'PENDING') ORDER BY lastSeenAtMs DESC")
    fun observeContacts(): Flow<List<MeshPeerEntity>>

    @Query("SELECT * FROM mesh_peers WHERE peerId = :peerId")
    suspend fun getPeerById(peerId: String): MeshPeerEntity?

    @Query("SELECT * FROM mesh_peers WHERE isNearby = 1 ORDER BY lastSeenAtMs DESC")
    suspend fun getNearbyPeers(): List<MeshPeerEntity>

    @Query("SELECT * FROM mesh_peers WHERE contactState = 'CONTACT' ORDER BY lastSeenAtMs DESC")
    suspend fun getContacts(): List<MeshPeerEntity>

    @Query("SELECT * FROM mesh_peers WHERE lower(displayName) = lower(:displayName) ORDER BY isNearby DESC, lastSeenAtMs DESC")
    suspend fun getPeersByDisplayName(displayName: String): List<MeshPeerEntity>

    @Query("SELECT * FROM mesh_peers WHERE contactState = 'PENDING' AND lower(displayName) = lower(:displayName) LIMIT 1")
    suspend fun getPendingByDisplayName(displayName: String): MeshPeerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPeer(peer: MeshPeerEntity)

    @Query("UPDATE mesh_peers SET isNearby = 0")
    suspend fun markAllPeersUnavailable()

    @Query("DELETE FROM mesh_peers WHERE peerId = :peerId")
    suspend fun deletePeer(peerId: String)

    @Query("DELETE FROM mesh_peers")
    suspend fun clearAll()
}
