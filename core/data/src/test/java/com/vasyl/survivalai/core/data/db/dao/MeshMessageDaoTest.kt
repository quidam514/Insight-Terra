package com.vasyl.survivalai.core.data.db.dao

import androidx.room.Room
import com.vasyl.survivalai.core.data.db.SurvivalDatabase
import com.vasyl.survivalai.core.data.db.entity.MeshConversationEntity
import com.vasyl.survivalai.core.data.db.entity.MeshMessageEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class MeshMessageDaoTest {
    private lateinit var database: SurvivalDatabase

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            SurvivalDatabase::class.java,
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `insertMessage auto-generates ids for outgoing conversation messages`() = runBlocking {
        database.meshConversationDao().upsertConversation(
            MeshConversationEntity(
                conversationId = "mesh-channel-ops",
                conversationType = "CHANNEL",
                threadKey = "ops",
                displayLabel = "#ops",
                transportHint = "HYBRID",
                securityMode = "SIGNED",
                createdAtMs = 1L,
                updatedAtMs = 1L,
                lastMessagePreview = null,
                lastMessageAtMs = null,
            ),
        )

        val firstInsertId = database.meshMessageDao().insertMessage(
            meshMessage(messageId = "message-1", body = "first"),
        )
        val secondInsertId = database.meshMessageDao().insertMessage(
            meshMessage(messageId = "message-2", body = "second"),
        )

        val messages = database.meshMessageDao().observeMessages("mesh-channel-ops").first()
        assertEquals(listOf("first", "second"), messages.map { it.body })
        assertEquals(listOf(firstInsertId, secondInsertId), messages.map { it.id })
    }

    private fun meshMessage(
        messageId: String,
        body: String,
    ) = MeshMessageEntity(
        messageId = messageId,
        conversationId = "mesh-channel-ops",
        senderId = "local-peer",
        recipientId = null,
        body = body,
        createdAtMs = 2L,
        receivedAtMs = null,
        status = "SENDING",
        direction = "OUTGOING",
        transportType = "HYBRID",
        errorMessage = null,
    )
}
