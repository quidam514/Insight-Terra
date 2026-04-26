package com.vasyl.survivalai.feature.meshchat.data

import com.vasyl.survivalai.core.data.db.dao.MeshConversationDao
import com.vasyl.survivalai.core.data.db.dao.MeshMessageDao
import com.vasyl.survivalai.core.data.db.dao.MeshPathPointDao
import com.vasyl.survivalai.core.data.db.dao.MeshPeerDao
import com.vasyl.survivalai.core.data.db.entity.MeshConversationEntity
import com.vasyl.survivalai.core.data.db.entity.MeshMessageEntity
import com.vasyl.survivalai.core.data.db.entity.MeshPathPointEntity
import com.vasyl.survivalai.core.data.db.entity.MeshPeerEntity
import com.vasyl.survivalai.core.data.preferences.AppPreferences
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.feature.meshchat.protocol.MeshDuplicateFilter
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportAvailability
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportEvent
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportManager
import com.vasyl.survivalai.feature.meshchat.protocol.MeshEnvelope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class MeshPresentationRepositoryTest {
    @Test
    fun `observeNearbyPeers only returns nearby peers`() = runBlocking {
        val nearbyPeersFlow = MutableStateFlow(
            listOf(
                meshPeer(peerId = "peer-alpha", isNearby = true),
            ),
        )
        val repository = MeshPresentationRepository(
            peerDao = object : MeshPeerDao {
                override fun observeNearbyPeers(): Flow<List<MeshPeerEntity>> = nearbyPeersFlow

                override fun observeAllPeers(): Flow<List<MeshPeerEntity>> = flowOf(
                    listOf(
                        meshPeer(peerId = "peer-alpha", isNearby = true),
                        meshPeer(peerId = "peer-bravo", isNearby = false),
                    ),
                )

                override fun observeContacts(): Flow<List<MeshPeerEntity>> = flowOf(emptyList())

                override suspend fun getPeerById(peerId: String): MeshPeerEntity? = null

                override suspend fun getNearbyPeers(): List<MeshPeerEntity> = nearbyPeersFlow.value

                override suspend fun getContacts(): List<MeshPeerEntity> = emptyList()

                override suspend fun getPeersByDisplayName(displayName: String): List<MeshPeerEntity> = emptyList()

                override suspend fun getPendingByDisplayName(displayName: String): MeshPeerEntity? = null

                override suspend fun upsertPeer(peer: MeshPeerEntity) = Unit

                override suspend fun markAllPeersUnavailable() = Unit

                override suspend fun deletePeer(peerId: String) = Unit

                override suspend fun clearAll() = Unit
            },
            pathPointDao = object : MeshPathPointDao {
                override fun observeAll(): Flow<List<MeshPathPointEntity>> = flowOf(emptyList())
                override fun observeForPeer(peerId: String): Flow<List<MeshPathPointEntity>> = flowOf(emptyList())
                override suspend fun getForPeer(peerId: String): List<MeshPathPointEntity> = emptyList()
                override suspend fun insert(point: MeshPathPointEntity): Long = 0L
                override suspend fun clearPeer(peerId: String) = Unit
                override suspend fun clearAll() = Unit
                override suspend fun trimPeer(peerId: String, maxPoints: Int) = Unit
            },
            conversationDao = object : MeshConversationDao {
                override fun observeConversations(): Flow<List<MeshConversationEntity>> = flowOf(emptyList())

                override fun observeConversation(id: String): Flow<MeshConversationEntity?> = flowOf(null)

                override suspend fun getConversation(id: String): MeshConversationEntity? = null

                override suspend fun getConversationByPeer(peerId: String): MeshConversationEntity? = null

                override suspend fun getConversationByThread(
                    conversationType: String,
                    threadKey: String,
                ): MeshConversationEntity? = null

                override suspend fun getThreadConversations(): List<MeshConversationEntity> = emptyList()

                override suspend fun upsertConversation(conversation: MeshConversationEntity) = Unit

                override suspend fun clearUnreadCount(id: String) = Unit

                override suspend fun clearAll() = Unit
            },
            messageDao = object : MeshMessageDao {
                override fun observeMessages(conversationId: String): Flow<List<MeshMessageEntity>> = flowOf(emptyList())

                override suspend fun getByMessageId(messageId: String): MeshMessageEntity? = null

                override suspend fun insertMessage(message: MeshMessageEntity): Long = 0L

                override suspend fun updateStatus(messageId: String, status: String, error: String?) = Unit

                override suspend fun updateDeliveryAttempt(
                    messageId: String,
                    retryCount: Int,
                    status: String,
                    error: String?,
                ) = Unit

                override suspend fun getQueuedMessagesForPeer(peerId: String): List<MeshMessageEntity> = emptyList()

                override suspend fun getQueuedBroadcastMessages(): List<MeshMessageEntity> = emptyList()

                override suspend fun clearAll() = Unit
            },
            preferencesRepository = object : AppPreferencesRepository {
                override fun observePreferences() = flowOf(AppPreferences())
                override suspend fun setOnboardingComplete(complete: Boolean) = Unit
                override suspend fun setLastChatMode(mode: String) = Unit
                override suspend fun setLocationContextEnabled(enabled: Boolean) = Unit
                override suspend fun setRetrievalContextEnabled(enabled: Boolean) = Unit
                override suspend fun consumeLegacyAgentConfiguration() = null
                override suspend fun setSelectedVisionSupportPackId(packId: String) = Unit
                override suspend fun setSelectedMapPackId(packId: String) = Unit
                override suspend fun setPlantIdEnabled(enabled: Boolean) = Unit
                override suspend fun setPlantIdToolEnabled(enabled: Boolean) = Unit
                override suspend fun setPlantIdAssetState(
                    installState: com.vasyl.survivalai.core.common.model.PlantAssetInstallState,
                    assetVersion: String,
                    checksum: String,
                    sourceChannel: String,
                    installedAt: Long?,
                    lastVerifiedAt: Long?,
                ) = Unit
                override suspend fun clearPlantIdAssetState() = Unit
                override suspend fun setActiveNavigationTargetId(locationId: Long?) = Unit
                override suspend fun setBacktrackEnabled(enabled: Boolean) = Unit
                override suspend fun setSavedMapViewport(viewport: com.vasyl.survivalai.core.common.model.SavedMapViewport?) = Unit
                override suspend fun setFollowGpsOnMaps(enabled: Boolean) = Unit
                override suspend fun setHeadingUpOnMaps(enabled: Boolean) = Unit
                override suspend fun setShowGridOnMaps(enabled: Boolean) = Unit
                override suspend fun setMapLabelLocaleCode(code: String) = Unit
                override suspend fun setMeshProfile(
                    localPeerId: String?,
                    displayName: String?,
                    scanningEnabled: Boolean?,
                    discoverableEnabled: Boolean?,
                    locationSharingEnabled: Boolean?,
                    pathTrackingEnabled: Boolean?,
                    retentionDays: Int?,
                ) = Unit
                override suspend fun setLlmRuntimeSettings(settings: com.vasyl.survivalai.core.common.model.LlmRuntimeSettings) = Unit
                override suspend fun setChatDraftState(
                    activeSessionId: Long?,
                    draftInput: String,
                    draftAttachments: List<com.vasyl.survivalai.core.common.model.DraftChatAttachment>,
                ) = Unit
            },
            transportManager = object : MeshTransportManager {
                override val availability: StateFlow<MeshTransportAvailability> =
                    MutableStateFlow(MeshTransportAvailability.Ready(isScanning = true))
                override val events: Flow<MeshTransportEvent> = MutableSharedFlow()
                override suspend fun send(peerId: String, envelope: MeshEnvelope) = Result.success(Unit)
                override suspend fun broadcast(envelope: MeshEnvelope, excludingPeerIds: Set<String>) = Result.success(Unit)
                override suspend fun publishToInternet(envelope: MeshEnvelope) = Result.success(Unit)
                override fun startRuntime() = Unit
                override fun stopRuntime() = Unit
                override fun registerThread(conversationType: String, threadKey: String) = Unit
                override fun clearRegisteredThreads() = Unit
                override fun resumeScanning() = Unit
                override fun pauseScanning() = Unit
            },
            actions = DefaultMeshChatRepository(
                peerStore = InMemoryMeshPeerStore(mutableMapOf()),
                conversationStore = InMemoryMeshConversationStore(mutableMapOf()),
                messageStore = InMemoryMeshMessageStore(mutableListOf()),
                transportManager = object : MeshTransportManager {
                    override val availability: StateFlow<MeshTransportAvailability> =
                        MutableStateFlow(MeshTransportAvailability.Ready(isScanning = true))
                    override val events: Flow<MeshTransportEvent> = MutableSharedFlow()
                    override suspend fun send(peerId: String, envelope: MeshEnvelope) = Result.success(Unit)
                    override suspend fun broadcast(envelope: MeshEnvelope, excludingPeerIds: Set<String>) = Result.success(Unit)
                    override suspend fun publishToInternet(envelope: MeshEnvelope) = Result.success(Unit)
                    override fun startRuntime() = Unit
                    override fun stopRuntime() = Unit
                    override fun registerThread(conversationType: String, threadKey: String) = Unit
                    override fun clearRegisteredThreads() = Unit
                    override fun resumeScanning() = Unit
                    override fun pauseScanning() = Unit
                },
                identityManager = object : com.vasyl.survivalai.feature.meshchat.identity.MeshIdentityManager {
                    override val localPeerId: String = "local-alpha"
                    override val displayName: String = "Alpha"
                    override val publicKey: ByteArray = byteArrayOf()
                    override fun sign(payload: ByteArray): ByteArray = byteArrayOf()
                    override fun verify(payload: ByteArray, signature: ByteArray?, publicKey: ByteArray?) = true
                },
                duplicateFilter = MeshDuplicateFilter(),
                scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined),
                sendTimeoutMs = 1_000L,
            ),
            identityManager = object : com.vasyl.survivalai.feature.meshchat.identity.MeshIdentityManager {
                override val localPeerId: String = "local-alpha"
                override val displayName: String = "Alpha"
                override val publicKey: ByteArray = byteArrayOf(1, 2, 3)
                override fun sign(payload: ByteArray): ByteArray = byteArrayOf()
                override fun verify(payload: ByteArray, signature: ByteArray?, publicKey: ByteArray?) = true
            },
        )

        val peers = repository.observeNearbyPeers().first()

        assertEquals(listOf("peer-alpha"), peers.map { it.peerId })
    }
}

private fun meshPeer(peerId: String, isNearby: Boolean): MeshPeerEntity = MeshPeerEntity(
    peerId = peerId,
    displayName = peerId,
    alias = null,
    transportType = "BLE",
    publicKeyBytes = null,
    firstSeenAtMs = 1L,
    lastSeenAtMs = 1L,
    trustState = "UNKNOWN",
    isNearby = isNearby,
    capabilities = null,
)
