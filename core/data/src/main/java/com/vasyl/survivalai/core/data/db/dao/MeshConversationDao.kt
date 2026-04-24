package com.vasyl.survivalai.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.vasyl.survivalai.core.data.db.entity.MeshConversationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MeshConversationDao {
    @Query("SELECT * FROM mesh_conversations WHERE isArchived = 0 ORDER BY updatedAtMs DESC")
    fun observeConversations(): Flow<List<MeshConversationEntity>>

    @Query("SELECT * FROM mesh_conversations WHERE conversationId = :id")
    fun observeConversation(id: String): Flow<MeshConversationEntity?>

    @Query("SELECT * FROM mesh_conversations WHERE conversationId = :id")
    suspend fun getConversation(id: String): MeshConversationEntity?

    @Query("SELECT * FROM mesh_conversations WHERE peerId = :peerId LIMIT 1")
    suspend fun getConversationByPeer(peerId: String): MeshConversationEntity?

    @Query(
        "SELECT * FROM mesh_conversations WHERE conversationType = :conversationType AND threadKey = :threadKey LIMIT 1",
    )
    suspend fun getConversationByThread(
        conversationType: String,
        threadKey: String,
    ): MeshConversationEntity?

    @Query("SELECT * FROM mesh_conversations WHERE conversationType IN ('CHANNEL', 'GEOHASH')")
    suspend fun getThreadConversations(): List<MeshConversationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(conversation: MeshConversationEntity)

    @Query("UPDATE mesh_conversations SET unreadCount = 0 WHERE conversationId = :id")
    suspend fun clearUnreadCount(id: String)

    @Query("DELETE FROM mesh_conversations")
    suspend fun clearAll()
}
