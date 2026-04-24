package com.vasyl.survivalai.core.data.repository

import com.vasyl.survivalai.core.data.db.dao.ChatDao
import com.vasyl.survivalai.core.data.db.dao.ChatSessionListRow
import com.vasyl.survivalai.core.data.db.entity.ChatMessageEntity
import com.vasyl.survivalai.core.data.db.entity.ChatSessionEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatRepositorySessionHistoryTest {
    @Test
    fun `session history exposes preview count and most recent ordering`() = runBlocking {
        val chatDao = FakeChatDao()
        val repository = ChatRepository(chatDao)

        val alphaId = repository.createSession(title = "Alpha")
        repository.appendMessage(alphaId, role = "user", content = "First prompt")
        repository.appendMessage(alphaId, role = "assistant", content = "First answer")
        chatDao.touchSession(alphaId, 100L)

        val bravoId = repository.createSession(title = "Bravo")
        repository.appendMessage(bravoId, role = "user", content = "Second prompt")
        chatDao.touchSession(bravoId, 200L)

        val sessions = repository.observeSessions().first()

        assertEquals(listOf(bravoId, alphaId), sessions.map(ChatSessionHistoryItem::id))
        assertEquals("Second prompt", sessions.first().lastMessagePreview)
        assertEquals(1, sessions.first().messageCount)
        assertEquals("First answer", sessions.last().lastMessagePreview)
        assertEquals(2, sessions.last().messageCount)
    }

    @Test
    fun `clear current session only removes that session and delete removes it entirely`() = runBlocking {
        val chatDao = FakeChatDao()
        val repository = ChatRepository(chatDao)

        val alphaId = repository.createSession(title = "Alpha")
        val bravoId = repository.createSession(title = "Bravo")
        repository.appendMessage(alphaId, role = "user", content = "alpha message")
        repository.appendMessage(bravoId, role = "user", content = "bravo message")

        repository.clearSession(alphaId)

        assertTrue(repository.getMessages(alphaId).isEmpty())
        assertEquals(listOf("bravo message"), repository.getMessages(bravoId).map(ChatMessage::content))

        repository.deleteSession(alphaId)

        assertNull(repository.getSessionSummary(alphaId))
        assertEquals(listOf(bravoId), repository.observeSessions().first().map(ChatSessionHistoryItem::id))
    }

    @Test
    fun `delete messages from truncates the selected turn and everything after it`() = runBlocking {
        val chatDao = FakeChatDao()
        val repository = ChatRepository(chatDao)

        val sessionId = repository.createSession(title = "Alpha")
        val firstUserId = repository.appendMessage(sessionId, role = "user", content = "First prompt")
        repository.appendMessage(sessionId, role = "assistant", content = "First answer")
        repository.appendMessage(sessionId, role = "user", content = "Second prompt")

        repository.deleteMessagesFrom(sessionId, firstUserId)

        assertTrue(repository.getMessages(sessionId).isEmpty())
    }

    @Test
    fun `session history preview summarizes attachment only prompts`() = runBlocking {
        val chatDao = FakeChatDao()
        val repository = ChatRepository(chatDao)

        val sessionId = repository.createSession(title = "Attachments")
        repository.appendMessage(
            sessionId = sessionId,
            role = "user",
            content = """
                [Attachment-driven prompt]

                Attachments:
                - Current location (Location): lat=49.2827, lon=-123.1207
                - moss.jpg (Image): Green ground cover
            """.trimIndent(),
        )

        val session = repository.observeSessions().first().single()

        assertEquals(
            "Attachment: Current location (Location): lat=49.2827, lon=-123.1207",
            session.lastMessagePreview,
        )
    }
}

private class FakeChatDao : ChatDao {
    private val sessions = MutableStateFlow<List<ChatSessionEntity>>(emptyList())
    private val messages = MutableStateFlow<List<ChatMessageEntity>>(emptyList())
    private var nextSessionId = 1L
    private var nextMessageId = 1L

    override suspend fun insertSession(session: ChatSessionEntity): Long {
        val persisted = session.copy(id = nextSessionId++)
        sessions.value = sessions.value + persisted
        return persisted.id
    }

    override suspend fun insertMessage(message: ChatMessageEntity): Long {
        val persisted = message.copy(id = nextMessageId++)
        messages.value = messages.value + persisted
        return persisted.id
    }

    override fun observeMessages(sessionId: Long): Flow<List<ChatMessageEntity>> =
        messages.map { current ->
            current.filter { it.sessionId == sessionId }
                .sortedWith(compareBy(ChatMessageEntity::timestamp, ChatMessageEntity::id))
        }

    override suspend fun getMessages(sessionId: Long): List<ChatMessageEntity> =
        messages.value.filter { it.sessionId == sessionId }
            .sortedWith(compareBy(ChatMessageEntity::timestamp, ChatMessageEntity::id))

    override suspend fun latestSession(): ChatSessionEntity? =
        sessions.value.maxByOrNull(ChatSessionEntity::updatedAt)

    override fun observeSessions(): Flow<List<ChatSessionListRow>> = combine(sessions, messages) { sessions, messages ->
        sessions.map { session ->
            val sessionMessages = messages.filter { it.sessionId == session.id }
                .sortedWith(compareBy(ChatMessageEntity::timestamp, ChatMessageEntity::id))
            val lastMessage = sessionMessages.lastOrNull()
            ChatSessionListRow(
                id = session.id,
                title = session.title,
                createdAt = session.createdAt,
                updatedAt = session.updatedAt,
                lastMessagePreview = lastMessage?.content.orEmpty(),
                lastMessageTimestamp = lastMessage?.timestamp,
                messageCount = sessionMessages.size,
            )
        }.sortedByDescending(ChatSessionListRow::updatedAt)
    }

    override suspend fun getSession(sessionId: Long): ChatSessionEntity? =
        sessions.value.firstOrNull { it.id == sessionId }

    override suspend fun updateSessionTitle(sessionId: Long, title: String) {
        sessions.value = sessions.value.map { session ->
            if (session.id == sessionId) session.copy(title = title) else session
        }
    }

    override suspend fun touchSession(sessionId: Long, updatedAt: Long) {
        sessions.value = sessions.value.map { session ->
            if (session.id == sessionId) session.copy(updatedAt = updatedAt) else session
        }
    }

    override suspend fun clearSessionMessages(sessionId: Long) {
        messages.value = messages.value.filterNot { it.sessionId == sessionId }
    }

    override suspend fun deleteMessagesFrom(sessionId: Long, fromMessageId: Long) {
        messages.value = messages.value.filterNot { it.sessionId == sessionId && it.id >= fromMessageId }
    }

    override suspend fun deleteSession(sessionId: Long) {
        sessions.value = sessions.value.filterNot { it.id == sessionId }
        messages.value = messages.value.filterNot { it.sessionId == sessionId }
    }
}
