package com.vasyl.survivalai.core.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "mesh_path_points",
    indices = [Index("peerId"), Index(value = ["peerId", "capturedAtMs"], unique = true)],
)
data class MeshPathPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val peerId: String,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?,
    val altitudeMeters: Double?,
    val capturedAtMs: Long,
    val receivedAtMs: Long,
    val isLocalUser: Boolean,
)
