package com.vasyl.survivalai.core.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "mesh_conversations")
data class MeshConversationEntity(
    @PrimaryKey val conversationId: String,
    val peerId: String? = null,
    val conversationType: String = "DIRECT",
    val threadKey: String? = null,
    val displayLabel: String,
    val transportHint: String? = null,
    val securityMode: String = "PLAINTEXT",
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val unreadCount: Int = 0,
    val lastMessagePreview: String?,
    val lastMessageAtMs: Long?,
    val isArchived: Boolean = false,
    val isMuted: Boolean = false,
)
