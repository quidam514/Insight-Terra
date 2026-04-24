package com.vasyl.survivalai.core.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "mesh_messages",
    foreignKeys = [
        ForeignKey(
            entity = MeshConversationEntity::class,
            parentColumns = ["conversationId"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("conversationId"),
        Index("messageId", unique = true),
    ],
)
data class MeshMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val messageId: String,
    val conversationId: String,
    val senderId: String,
    val recipientId: String?,
    val body: String,
    val createdAtMs: Long,
    val receivedAtMs: Long?,
    val status: String,
    val direction: String,
    val transportType: String?,
    val isRelayed: Boolean = false,
    val hopCount: Int = 0,
    val retryCount: Int = 0,
    val errorMessage: String?,
)
