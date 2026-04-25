package com.vasyl.survivalai.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.vasyl.survivalai.core.data.db.dao.AgentsDao
import com.vasyl.survivalai.core.data.db.dao.ChatDao
import com.vasyl.survivalai.core.data.db.dao.MeshConversationDao
import com.vasyl.survivalai.core.data.db.dao.MeshMessageDao
import com.vasyl.survivalai.core.data.db.dao.MeshPathPointDao
import com.vasyl.survivalai.core.data.db.dao.MeshPeerDao
import com.vasyl.survivalai.core.data.db.dao.MapsDao
import com.vasyl.survivalai.core.data.db.dao.PacksDao
import com.vasyl.survivalai.core.data.db.dao.VaultDao
import com.vasyl.survivalai.core.data.db.entity.AgentEntity
import com.vasyl.survivalai.core.data.db.entity.ChatMessageEntity
import com.vasyl.survivalai.core.data.db.entity.ChatSessionEntity
import com.vasyl.survivalai.core.data.db.entity.MeshConversationEntity
import com.vasyl.survivalai.core.data.db.entity.MeshMessageEntity
import com.vasyl.survivalai.core.data.db.entity.MeshPathPointEntity
import com.vasyl.survivalai.core.data.db.entity.MeshPeerEntity
import com.vasyl.survivalai.core.data.db.entity.PackEntity
import com.vasyl.survivalai.core.data.db.entity.SavedLocationEntity
import com.vasyl.survivalai.core.data.db.entity.VaultDocumentEntity

@Database(
    entities = [
        AgentEntity::class,
        ChatSessionEntity::class,
        ChatMessageEntity::class,
        MeshPeerEntity::class,
        MeshConversationEntity::class,
        MeshMessageEntity::class,
        MeshPathPointEntity::class,
        VaultDocumentEntity::class,
        SavedLocationEntity::class,
        PackEntity::class,
    ],
    version = 12,
    exportSchema = true,
)
/**
 * Primary Room database for persisted offline user state.
 */
abstract class SurvivalDatabase : RoomDatabase() {
    abstract fun agentsDao(): AgentsDao
    abstract fun chatDao(): ChatDao
    abstract fun meshPeerDao(): MeshPeerDao
    abstract fun meshConversationDao(): MeshConversationDao
    abstract fun meshMessageDao(): MeshMessageDao
    abstract fun meshPathPointDao(): MeshPathPointDao
    abstract fun vaultDao(): VaultDao
    abstract fun mapsDao(): MapsDao
    abstract fun packsDao(): PacksDao
}
