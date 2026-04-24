package com.vasyl.survivalai.feature.meshchat.data

import com.vasyl.survivalai.core.data.db.dao.MeshConversationDao
import com.vasyl.survivalai.core.data.db.dao.MeshMessageDao
import com.vasyl.survivalai.core.data.db.dao.MeshPeerDao
import com.vasyl.survivalai.core.data.db.entity.MeshConversationEntity
import com.vasyl.survivalai.core.data.db.entity.MeshPeerEntity
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportAvailability
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportManager
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

data class MeshConversationSummary(
    val conversationId: String,
    val peerId: String?,
    val title: String,
    val preview: String?,
    val lastMessageAtMs: Long?,
    val unreadCount: Int,
    val transportType: String?,
    val isNearby: Boolean,
    val conversationType: String,
    val threadKey: String?,
)

data class MeshPeerSummary(
    val peerId: String,
    val title: String,
    val lastSeenAtMs: Long,
    val transportType: String,
    val isNearby: Boolean,
)

data class MeshMessageSummary(
    val id: Long,
    val messageId: String,
    val body: String,
    val createdAtMs: Long,
    val status: String,
    val direction: String,
)

data class MeshSettingsSummary(
    val localPeerId: String,
    val displayName: String,
    val scanningEnabled: Boolean,
    val discoverableEnabled: Boolean,
    val retentionDays: Int,
)

@Singleton
class MeshPresentationRepository @Inject constructor(
    private val peerDao: MeshPeerDao,
    private val conversationDao: MeshConversationDao,
    private val messageDao: MeshMessageDao,
    private val preferencesRepository: AppPreferencesRepository,
    private val transportManager: MeshTransportManager,
    private val actions: DefaultMeshChatRepository,
) {
    fun observeConversations(): Flow<List<MeshConversationSummary>> = combine(
        conversationDao.observeConversations(),
        peerDao.observeAllPeers(),
    ) { conversations, peers ->
        val peerMap = peers.associateBy { it.peerId }
        conversations.map { conversation -> conversation.toSummary(peerMap[conversation.peerId]) }
    }

    fun observeMessages(conversationId: String): Flow<List<MeshMessageSummary>> =
        messageDao.observeMessages(conversationId).map { rows ->
            rows.map { row ->
                MeshMessageSummary(
                    id = row.id,
                    messageId = row.messageId,
                    body = row.body,
                    createdAtMs = row.createdAtMs,
                    status = row.status,
                    direction = row.direction,
                )
            }
        }

    fun observeNearbyPeers(): Flow<List<MeshPeerSummary>> =
        peerDao.observeNearbyPeers().map { peers ->
            peers.map { peer ->
                MeshPeerSummary(
                    peerId = peer.peerId,
                    title = peer.alias ?: peer.displayName,
                    lastSeenAtMs = peer.lastSeenAtMs,
                    transportType = peer.transportType,
                    isNearby = peer.isNearby,
                )
            }
        }

    fun observeAvailability() = transportManager.availability

    fun observeSettings(): Flow<MeshSettingsSummary> =
        preferencesRepository.observePreferences().map { prefs ->
            MeshSettingsSummary(
                localPeerId = prefs.meshLocalPeerId,
                displayName = prefs.meshDisplayName,
                scanningEnabled = prefs.meshScanningEnabled,
                discoverableEnabled = prefs.meshDiscoverableEnabled,
                retentionDays = prefs.meshRetentionDays,
            )
        }

    suspend fun ensureConversation(peerId: String): String = actions.ensureConversation(peerId)

    suspend fun ensureChannelConversation(channelKey: String, displayLabel: String): String =
        actions.ensureChannelConversation(channelKey = channelKey, displayLabel = displayLabel)

    suspend fun ensureLocationConversation(geohash: String, displayLabel: String): String =
        actions.ensureLocationConversation(geohash = geohash, displayLabel = displayLabel)

    suspend fun sendMessage(conversationId: String, body: String): Result<Unit> =
        actions.sendMessage(conversationId, body)

    suspend fun markConversationRead(conversationId: String) {
        actions.markConversationRead(conversationId)
    }

    fun resumeScanning() = transportManager.resumeScanning()

    fun pauseScanning() = transportManager.pauseScanning()

    suspend fun updateDisplayName(value: String) {
        preferencesRepository.setMeshProfile(displayName = value)
    }

    suspend fun updateScanningEnabled(enabled: Boolean) {
        preferencesRepository.setMeshProfile(scanningEnabled = enabled)
        if (enabled) transportManager.resumeScanning() else transportManager.pauseScanning()
    }

    suspend fun updateDiscoverableEnabled(enabled: Boolean) {
        preferencesRepository.setMeshProfile(discoverableEnabled = enabled)
    }

    suspend fun clearAllData() {
        messageDao.clearAll()
        conversationDao.clearAll()
        peerDao.clearAll()
        actions.resetRuntimeState()
    }
}

internal fun MeshConversationEntity.toSummary(peer: MeshPeerEntity?): MeshConversationSummary =
    MeshConversationSummary(
        conversationId = conversationId,
        peerId = peerId,
        title = peer?.alias ?: peer?.displayName ?: displayLabel,
        preview = lastMessagePreview,
        lastMessageAtMs = lastMessageAtMs,
        unreadCount = unreadCount,
        transportType = peer?.transportType ?: transportHint,
        isNearby = peer?.isNearby == true,
        conversationType = conversationType,
        threadKey = threadKey,
    )
