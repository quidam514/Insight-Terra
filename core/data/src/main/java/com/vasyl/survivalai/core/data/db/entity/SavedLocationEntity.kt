package com.vasyl.survivalai.core.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_locations")
data class SavedLocationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val note: String,
    val category: String = "",
    val latitude: Double,
    val longitude: Double,
    val capturedAt: Long,
)
