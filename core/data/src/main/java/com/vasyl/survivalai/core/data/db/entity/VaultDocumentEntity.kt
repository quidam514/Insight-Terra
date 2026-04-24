package com.vasyl.survivalai.core.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vault_documents")
data class VaultDocumentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val mimeType: String,
    val status: String,
    val importedAt: Long,
    val sizeBytes: Long,
    val tags: String,
    val ragEnabled: Boolean,
    val sourceUri: String,
    val localPath: String,
    val excerpt: String,
)
