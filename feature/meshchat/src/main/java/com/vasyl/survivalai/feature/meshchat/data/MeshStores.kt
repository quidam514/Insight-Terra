package com.vasyl.survivalai.feature.meshchat.data

import com.vasyl.survivalai.core.data.db.entity.MeshConversationEntity
import com.vasyl.survivalai.core.data.db.entity.MeshMessageEntity
import com.vasyl.survivalai.core.data.db.entity.MeshPeerEntity

interface MeshPeerStore {
    suspend fun get(peerId: String): MeshPeerEntity?
    suspend fun getNearbyPeers(): List<MeshPeerEntity>
    suspend fun getContacts(): List<MeshPeerEntity>
    suspend fun getPeersByDisplayName(displayName: String): List<MeshPeerEntity>
    suspend fun getPendingByDisplayName(displayName: String): MeshPeerEntity?
    suspend fun upsert(peer: MeshPeerEntity)
    suspend fun delete(peerId: String)
}

interface MeshConversationStore {
    suspend fun get(conversationId: String): MeshConversationEntity?
    suspend fun getByPeerId(peerId: String): MeshConversationEntity?
    suspend fun getByTypeAndThreadKey(conversationType: String, threadKey: String): MeshConversationEntity?
    suspend fun getThreadConversations(): List<MeshConversationEntity>
    suspend fun upsert(conversation: MeshConversationEntity)
    suspend fun clearUnreadCount(conversationId: String)
}

interface MeshMessageStore {
    suspend fun insert(message: MeshMessageEntity): Boolean
    suspend fun getByMessageId(messageId: String): MeshMessageEntity?
    suspend fun getQueuedMessagesForPeer(peerId: String): List<MeshMessageEntity>
    suspend fun getQueuedBroadcastMessages(): List<MeshMessageEntity>
    suspend fun updateStatus(messageId: String, status: String, errorMessage: String? = null)
    suspend fun updateDeliveryAttempt(
        messageId: String,
        retryCount: Int,
        status: String,
        errorMessage: String? = null,
    )
}

class InMemoryMeshPeerStore(
    private val peers: MutableMap<String, MeshPeerEntity>,
) : MeshPeerStore {
    override suspend fun get(peerId: String): MeshPeerEntity? = peers[peerId]

    override suspend fun getNearbyPeers(): List<MeshPeerEntity> =
        peers.values.filter(MeshPeerEntity::isNearby)

    override suspend fun getContacts(): List<MeshPeerEntity> =
        peers.values.filter { it.contactState == "CONTACT" }

    override suspend fun getPeersByDisplayName(displayName: String): List<MeshPeerEntity> =
        peers.values.filter { it.displayName.equals(displayName, ignoreCase = true) }

    override suspend fun getPendingByDisplayName(displayName: String): MeshPeerEntity? =
        peers.values.firstOrNull { it.contactState == "PENDING" && it.displayName.equals(displayName, ignoreCase = true) }

    override suspend fun upsert(peer: MeshPeerEntity) {
        peers[peer.peerId] = peer
    }

    override suspend fun delete(peerId: String) {
        peers.remove(peerId)
    }
}

class InMemoryMeshConversationStore(
    private val conversations: MutableMap<String, MeshConversationEntity>,
) : MeshConversationStore {
    override suspend fun get(conversationId: String): MeshConversationEntity? = conversations[conversationId]

    override suspend fun getByPeerId(peerId: String): MeshConversationEntity? =
        conversations.values.firstOrNull { it.peerId == peerId }

    override suspend fun getByTypeAndThreadKey(
        conversationType: String,
        threadKey: String,
    ): MeshConversationEntity? =
        conversations.values.firstOrNull {
            it.conversationType == conversationType && it.threadKey == threadKey
        }

    override suspend fun getThreadConversations(): List<MeshConversationEntity> =
        conversations.values.filter { conversation ->
            conversation.conversationType == "CHANNEL" || conversation.conversationType == "GEOHASH"
        }

    override suspend fun upsert(conversation: MeshConversationEntity) {
        conversations[conversation.conversationId] = conversation
    }

    override suspend fun clearUnreadCount(conversationId: String) {
        val conversation = conversations[conversationId] ?: return
        conversations[conversationId] = conversation.copy(unreadCount = 0)
    }
}

class InMemoryMeshMessageStore(
    private val messages: MutableList<MeshMessageEntity>,
) : MeshMessageStore {
    override suspend fun insert(message: MeshMessageEntity): Boolean {
        if (messages.any { it.messageId == message.messageId }) return false
        messages += message.copy(id = (messages.maxOfOrNull(MeshMessageEntity::id) ?: 0L) + 1L)
        return true
    }

    override suspend fun getByMessageId(messageId: String): MeshMessageEntity? =
        messages.firstOrNull { it.messageId == messageId }

    override suspend fun getQueuedMessagesForPeer(peerId: String): List<MeshMessageEntity> =
        messages.filter { it.status == "QUEUED" && it.recipientId == peerId }

    override suspend fun getQueuedBroadcastMessages(): List<MeshMessageEntity> =
        messages.filter { it.status == "QUEUED" && it.recipientId == null }

    override suspend fun updateStatus(messageId: String, status: String, errorMessage: String?) {
        val index = messages.indexOfFirst { it.messageId == messageId }
        if (index >= 0) {
            messages[index] = messages[index].copy(
                status = status,
                errorMessage = errorMessage,
            )
        }
    }

    override suspend fun updateDeliveryAttempt(
        messageId: String,
        retryCount: Int,
        status: String,
        errorMessage: String?,
    ) {
        val index = messages.indexOfFirst { it.messageId == messageId }
        if (index >= 0) {
            messages[index] = messages[index].copy(
                retryCount = retryCount,
                status = status,
                errorMessage = errorMessage,
            )
        }
    }
}
