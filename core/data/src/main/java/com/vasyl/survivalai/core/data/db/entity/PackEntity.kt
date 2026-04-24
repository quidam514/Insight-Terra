package com.vasyl.survivalai.core.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "packs")
data class PackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val fileName: String,
    val category: String,
    val status: String,
    val sizeBytes: Long,
    val source: String,
    val description: String,
    val formatSpec: String,
    val hardwareFit: String,
    val tags: String,
    val localPath: String,
    val metadataJson: String = "",
)
