package com.vasyl.survivalai.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.vasyl.survivalai.core.data.db.entity.MeshMessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MeshMessageDao {
    @Query("SELECT * FROM mesh_messages WHERE conversationId = :conversationId ORDER BY createdAtMs ASC")
    fun observeMessages(conversationId: String): Flow<List<MeshMessageEntity>>

    @Query("SELECT * FROM mesh_messages WHERE messageId = :messageId")
    suspend fun getByMessageId(messageId: String): MeshMessageEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMessage(message: MeshMessageEntity): Long

    @Query("UPDATE mesh_messages SET status = :status, errorMessage = :error WHERE messageId = :messageId")
    suspend fun updateStatus(messageId: String, status: String, error: String? = null)

    @Query(
        "UPDATE mesh_messages SET retryCount = :retryCount, status = :status, errorMessage = :error WHERE messageId = :messageId",
    )
    suspend fun updateDeliveryAttempt(
        messageId: String,
        retryCount: Int,
        status: String,
        error: String? = null,
    )

    @Query("SELECT * FROM mesh_messages WHERE status = 'QUEUED' AND recipientId = :peerId")
    suspend fun getQueuedMessagesForPeer(peerId: String): List<MeshMessageEntity>

    @Query("SELECT * FROM mesh_messages WHERE status = 'QUEUED' AND recipientId IS NULL")
    suspend fun getQueuedBroadcastMessages(): List<MeshMessageEntity>

    @Query("DELETE FROM mesh_messages")
    suspend fun clearAll()
}
