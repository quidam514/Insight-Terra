package com.vasyl.survivalai.core.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "mesh_peers")
data class MeshPeerEntity(
    @PrimaryKey val peerId: String,
    val displayName: String,
    val alias: String?,
    val transportType: String,
    val publicKeyBytes: ByteArray?,
    val firstSeenAtMs: Long,
    val lastSeenAtMs: Long,
    val trustState: String,
    val isNearby: Boolean = false,
    val capabilities: String?,
)
