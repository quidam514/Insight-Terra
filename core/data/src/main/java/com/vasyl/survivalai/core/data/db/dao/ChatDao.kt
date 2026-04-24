package com.vasyl.survivalai.core.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.vasyl.survivalai.core.data.db.entity.ChatMessageEntity
import com.vasyl.survivalai.core.data.db.entity.ChatSessionEntity
import kotlinx.coroutines.flow.Flow

data class ChatSessionListRow(
    val id: Long,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val lastMessagePreview: String,
    val lastMessageTimestamp: Long?,
    val messageCount: Int,
)

@Dao
interface ChatDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ChatSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestamp ASC, id ASC")
    fun observeMessages(sessionId: Long): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestamp ASC, id ASC")
    suspend fun getMessages(sessionId: Long): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_sessions ORDER BY updatedAt DESC LIMIT 1")
    suspend fun latestSession(): ChatSessionEntity?

    @Query(
        """
        SELECT
            s.id AS id,
            s.title AS title,
            s.createdAt AS createdAt,
            s.updatedAt AS updatedAt,
            COALESCE((
                SELECT content
                FROM chat_messages
                WHERE sessionId = s.id
                ORDER BY timestamp DESC, id DESC
                LIMIT 1
            ), '') AS lastMessagePreview,
            (
                SELECT timestamp
                FROM chat_messages
                WHERE sessionId = s.id
                ORDER BY timestamp DESC, id DESC
                LIMIT 1
            ) AS lastMessageTimestamp,
            (
                SELECT COUNT(*)
                FROM chat_messages
                WHERE sessionId = s.id
            ) AS messageCount
        FROM chat_sessions s
        ORDER BY s.updatedAt DESC
        """,
    )
    fun observeSessions(): Flow<List<ChatSessionListRow>>

    @Query("SELECT * FROM chat_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSession(sessionId: Long): ChatSessionEntity?

    @Query("UPDATE chat_sessions SET title = :title WHERE id = :sessionId")
    suspend fun updateSessionTitle(sessionId: Long, title: String)

    @Query("UPDATE chat_sessions SET updatedAt = :updatedAt WHERE id = :sessionId")
    suspend fun touchSession(sessionId: Long, updatedAt: Long)

    @Query("DELETE FROM chat_messages WHERE sessionId = :sessionId")
    suspend fun clearSessionMessages(sessionId: Long)

    @Query("DELETE FROM chat_messages WHERE sessionId = :sessionId AND id >= :fromMessageId")
    suspend fun deleteMessagesFrom(sessionId: Long, fromMessageId: Long)

    @Query("DELETE FROM chat_sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: Long)
}
