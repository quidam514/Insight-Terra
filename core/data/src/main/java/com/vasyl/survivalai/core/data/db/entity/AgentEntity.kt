package com.vasyl.survivalai.core.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "agents")
data class AgentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val packId: String,
    val personaPreset: String,
    val personaDetails: String,
    val customInstructions: String,
    val isActive: Boolean,
    val createdAt: Long,
)
