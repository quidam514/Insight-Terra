package com.vasyl.survivalai.feature.meshchat.data

import com.vasyl.survivalai.core.data.db.dao.MeshConversationDao
import com.vasyl.survivalai.core.data.db.dao.MeshMessageDao
import com.vasyl.survivalai.core.data.db.dao.MeshPeerDao
import com.vasyl.survivalai.core.data.db.entity.MeshConversationEntity
import com.vasyl.survivalai.core.data.db.entity.MeshMessageEntity
import com.vasyl.survivalai.core.data.db.entity.MeshPeerEntity
import javax.inject.Inject

class RoomMeshPeerStore @Inject constructor(
    private val dao: MeshPeerDao,
) : MeshPeerStore {
    override suspend fun get(peerId: String): MeshPeerEntity? = dao.getPeerById(peerId)

    override suspend fun getNearbyPeers(): List<MeshPeerEntity> = dao.getNearbyPeers()

    override suspend fun getContacts(): List<MeshPeerEntity> = dao.getContacts()

    override suspend fun getPeersByDisplayName(displayName: String): List<MeshPeerEntity> =
        dao.getPeersByDisplayName(displayName)

    override suspend fun getPendingByDisplayName(displayName: String): MeshPeerEntity? =
        dao.getPendingByDisplayName(displayName)

    override suspend fun upsert(peer: MeshPeerEntity) {
        dao.upsertPeer(peer)
    }

    override suspend fun delete(peerId: String) {
        dao.deletePeer(peerId)
    }
}

class RoomMeshConversationStore @Inject constructor(
    private val dao: MeshConversationDao,
) : MeshConversationStore {
    override suspend fun get(conversationId: String): MeshConversationEntity? =
        dao.getConversation(conversationId)

    override suspend fun getByPeerId(peerId: String): MeshConversationEntity? =
        dao.getConversationByPeer(peerId)

    override suspend fun getByTypeAndThreadKey(
        conversationType: String,
        threadKey: String,
    ): MeshConversationEntity? = dao.getConversationByThread(
        conversationType = conversationType,
        threadKey = threadKey,
    )

    override suspend fun getThreadConversations(): List<MeshConversationEntity> =
        dao.getThreadConversations()

    override suspend fun upsert(conversation: MeshConversationEntity) {
        dao.upsertConversation(conversation)
    }

    override suspend fun clearUnreadCount(conversationId: String) {
        dao.clearUnreadCount(conversationId)
    }
}

class RoomMeshMessageStore @Inject constructor(
    private val dao: MeshMessageDao,
) : MeshMessageStore {
    override suspend fun insert(message: MeshMessageEntity): Boolean = dao.insertMessage(message) != -1L

    override suspend fun getByMessageId(messageId: String): MeshMessageEntity? =
        dao.getByMessageId(messageId)

    override suspend fun getQueuedMessagesForPeer(peerId: String): List<MeshMessageEntity> =
        dao.getQueuedMessagesForPeer(peerId)

    override suspend fun getQueuedBroadcastMessages(): List<MeshMessageEntity> =
        dao.getQueuedBroadcastMessages()

    override suspend fun updateStatus(messageId: String, status: String, errorMessage: String?) {
        dao.updateStatus(messageId, status, errorMessage)
    }

    override suspend fun updateDeliveryAttempt(
        messageId: String,
        retryCount: Int,
        status: String,
        errorMessage: String?,
    ) {
        dao.updateDeliveryAttempt(messageId, retryCount, status, errorMessage)
    }
}
