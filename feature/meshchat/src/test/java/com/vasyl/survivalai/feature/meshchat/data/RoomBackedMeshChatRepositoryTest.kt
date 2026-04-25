package com.vasyl.survivalai.feature.meshchat.data

import androidx.room.Room
import com.vasyl.survivalai.core.data.db.SurvivalDatabase
import com.vasyl.survivalai.feature.meshchat.identity.MeshIdentityManager
import com.vasyl.survivalai.feature.meshchat.protocol.MeshDuplicateFilter
import com.vasyl.survivalai.feature.meshchat.protocol.MeshEnvelope
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportAvailability
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportEvent
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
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
class RoomBackedMeshChatRepositoryTest {
    private lateinit var database: SurvivalDatabase
    private lateinit var repository: DefaultMeshChatRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            SurvivalDatabase::class.java,
        ).allowMainThreadQueries().build()
        repository = DefaultMeshChatRepository(
            peerStore = RoomMeshPeerStore(database.meshPeerDao()),
            conversationStore = RoomMeshConversationStore(database.meshConversationDao()),
            messageStore = RoomMeshMessageStore(database.meshMessageDao()),
            transportManager = AcceptingMeshTransportManager(),
            identityManager = object : MeshIdentityManager {
                override val localPeerId: String = "local-alpha"
                override val displayName: String = "Alpha"
                override val publicKey: ByteArray = "sig-local-alpha".encodeToByteArray()

                override fun sign(payload: ByteArray): ByteArray = "sig-local-alpha".encodeToByteArray()

                override fun verify(payload: ByteArray, signature: ByteArray?, publicKey: ByteArray?): Boolean = true
            },
            duplicateFilter = MeshDuplicateFilter(windowSize = 32),
            scope = CoroutineScope(Dispatchers.Unconfined),
            sendTimeoutMs = 15_000L,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `sendMessage keeps room-backed channel messages after updating conversation preview`() = runBlocking {
        val conversationId = repository.ensureChannelConversation(channelKey = "ops", displayLabel = "#ops")

        repository.sendMessage(conversationId = conversationId, body = "status green")

        val messages = database.meshMessageDao().observeMessages(conversationId).first()
        assertEquals(listOf("status green"), messages.map { it.body })
    }
}

private class AcceptingMeshTransportManager : MeshTransportManager {
    override val availability = MutableStateFlow<MeshTransportAvailability>(MeshTransportAvailability.Ready(isScanning = true))
    override val events = MutableSharedFlow<MeshTransportEvent>(extraBufferCapacity = 8)

    override suspend fun send(peerId: String, envelope: MeshEnvelope): Result<Unit> = Result.success(Unit)

    override suspend fun broadcast(envelope: MeshEnvelope, excludingPeerIds: Set<String>): Result<Unit> = Result.success(Unit)

    override suspend fun publishToInternet(envelope: MeshEnvelope): Result<Unit> = Result.success(Unit)

    override fun startRuntime() = Unit

    override fun stopRuntime() = Unit

    override fun resumeScanning() = Unit

    override fun pauseScanning() = Unit
    override fun registerThread(conversationType: String, threadKey: String) = Unit
    override fun clearRegisteredThreads() = Unit
}
