package com.vasyl.survivalai.feature.meshchat.data

import com.vasyl.survivalai.core.data.db.dao.MeshConversationDao
import com.vasyl.survivalai.core.data.db.dao.MeshMessageDao
import com.vasyl.survivalai.core.data.db.dao.MeshPathPointDao
import com.vasyl.survivalai.core.data.db.dao.MeshPeerDao
import com.vasyl.survivalai.core.data.db.entity.MeshConversationEntity
import com.vasyl.survivalai.core.data.db.entity.MeshPeerEntity
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.core.data.preferences.normalizeMeshUsername
import com.vasyl.survivalai.core.data.repository.meshContactColor
import com.vasyl.survivalai.feature.meshchat.identity.MeshIdentityManager
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportAvailability
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportManager
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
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
    val signalQuality: String = "Unknown",
    val signalRssi: Int? = null,
    val contactState: String = "DISCOVERED",
)

data class MeshContactSummary(
    val peerId: String,
    val username: String,
    val displayLabel: String,
    val color: String,
    val lastSeenAtMs: Long,
    val isNearby: Boolean,
    val signalQuality: String,
    val signalRssi: Int?,
    val locationSharingEnabled: Boolean,
    val pathTrackingEnabled: Boolean,
    val hasLastKnownLocation: Boolean,
    val isPending: Boolean,
    val addedVia: String?,
)

data class MeshMessageSummary(
    val id: Long,
    val messageId: String,
    val body: String,
    val createdAtMs: Long,
    val status: String,
    val direction: String,
    val transportType: String?,
    val isRelayed: Boolean,
    val hopCount: Int,
    val retryCount: Int,
    val errorMessage: String?,
)

data class MeshSettingsSummary(
    val localPeerId: String,
    val displayName: String,
    val scanningEnabled: Boolean,
    val discoverableEnabled: Boolean,
    val locationSharingEnabled: Boolean,
    val pathTrackingEnabled: Boolean,
    val retentionDays: Int,
)

@Singleton
class MeshPresentationRepository @Inject constructor(
    private val peerDao: MeshPeerDao,
    private val pathPointDao: MeshPathPointDao,
    private val conversationDao: MeshConversationDao,
    private val messageDao: MeshMessageDao,
    private val preferencesRepository: AppPreferencesRepository,
    private val transportManager: MeshTransportManager,
    private val actions: DefaultMeshChatRepository,
    private val identityManager: MeshIdentityManager,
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
                    transportType = row.transportType,
                    isRelayed = row.isRelayed,
                    hopCount = row.hopCount,
                    retryCount = row.retryCount,
                    errorMessage = row.errorMessage,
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
                    signalQuality = peer.signalQuality,
                    signalRssi = peer.signalRssi,
                    contactState = peer.contactState,
                )
            }
        }

    fun observeContacts(): Flow<List<MeshContactSummary>> =
        peerDao.observeContacts().map { peers ->
            val duplicateNames = peers.groupingBy { it.displayName.lowercase() }.eachCount()
            peers.map { peer ->
                val username = peer.alias ?: peer.displayName
                MeshContactSummary(
                    peerId = peer.peerId,
                    username = username,
                    displayLabel = if ((duplicateNames[peer.displayName.lowercase()] ?: 0) > 1 && !peer.peerId.startsWith("pending-")) {
                        "$username (${peer.peerId.takeLast(4)})"
                    } else {
                        username
                    },
                    color = peer.contactColor ?: meshContactColor(peer.peerId),
                    lastSeenAtMs = peer.lastSeenAtMs,
                    isNearby = peer.isNearby,
                    signalQuality = peer.signalQuality,
                    signalRssi = peer.signalRssi,
                    locationSharingEnabled = peer.locationSharingEnabled,
                    pathTrackingEnabled = peer.pathTrackingEnabled,
                    hasLastKnownLocation = peer.lastLatitude != null && peer.lastLongitude != null,
                    isPending = peer.contactState == "PENDING",
                    addedVia = peer.addedVia,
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
                locationSharingEnabled = prefs.meshLocationSharingEnabled,
                pathTrackingEnabled = prefs.meshPathTrackingEnabled,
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

    suspend fun updateLocationSharingEnabled(enabled: Boolean) {
        preferencesRepository.setMeshProfile(locationSharingEnabled = enabled)
    }

    suspend fun updatePathTrackingEnabled(enabled: Boolean) {
        preferencesRepository.setMeshProfile(pathTrackingEnabled = enabled)
    }

    fun setConversationVisible(conversationId: String, visible: Boolean) {
        actions.setConversationVisible(conversationId, visible)
    }

    suspend fun resetCurrentPath() {
        val peerId = preferencesRepository.observePreferences().map { it.meshLocalPeerId }.first()
        if (peerId.isNotBlank()) {
            pathPointDao.clearPeer(peerId)
        }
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
        pathPointDao.clearAll()
        peerDao.clearAll()
        actions.resetRuntimeState()
    }

    suspend fun addContactFromPeer(peerId: String): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val peer = peerDao.getPeerById(peerId) ?: error("Peer is not currently known.")
        peerDao.upsertPeer(
            peer.copy(
                contactState = "CONTACT",
                contactColor = peer.contactColor ?: meshContactColor(peer.peerId),
                addedVia = peer.addedVia ?: "NEARBY",
                lastSeenAtMs = now.coerceAtLeast(peer.lastSeenAtMs),
            ),
        )
    }

    suspend fun addContactByUsername(username: String): Result<Unit> = runCatching {
        val normalized = normalizeMeshUsername(username).getOrThrow()
        val matches = peerDao.getPeersByDisplayName(normalized)
        if (matches.any { it.contactState in setOf("CONTACT", "PENDING") }) {
            error("A contact named $normalized already exists on this device.")
        }
        val nearbyMatch = matches.firstOrNull { it.isNearby }
        if (nearbyMatch != null) {
            peerDao.upsertPeer(
                nearbyMatch.copy(
                    contactState = "CONTACT",
                    contactColor = nearbyMatch.contactColor ?: meshContactColor(nearbyMatch.peerId),
                    addedVia = nearbyMatch.addedVia ?: "USERNAME",
                ),
            )
        } else {
            val now = System.currentTimeMillis()
            val peerId = "pending-${normalized.lowercase().filter(Char::isLetterOrDigit).ifBlank { "contact" }}"
            peerDao.upsertPeer(
                MeshPeerEntity(
                    peerId = peerId,
                    displayName = normalized,
                    alias = null,
                    transportType = "PENDING",
                    publicKeyBytes = null,
                    firstSeenAtMs = now,
                    lastSeenAtMs = now,
                    trustState = "PENDING",
                    isNearby = false,
                    capabilities = null,
                    contactState = "PENDING",
                    contactColor = meshContactColor(peerId),
                    addedVia = "USERNAME",
                ),
            )
        }
    }

    suspend fun addContactFromQr(payload: String): Result<Unit> = runCatching {
        val qr = parseMeshContactQrPayload(payload).getOrThrow()
        val now = System.currentTimeMillis()
        val peerId = qr.peerId ?: "pending-${qr.username.lowercase().filter(Char::isLetterOrDigit).ifBlank { "qr" }}"
        val existing = peerDao.getPeerById(peerId)
        peerDao.upsertPeer(
            existing?.copy(
                displayName = qr.username,
                contactState = if (qr.peerId == null) "PENDING" else "CONTACT",
                contactColor = existing.contactColor ?: meshContactColor(peerId),
                addedVia = existing.addedVia ?: "QR",
                publicKeyBytes = qr.publicKeyBytes ?: existing.publicKeyBytes,
                lastSeenAtMs = now.coerceAtLeast(existing.lastSeenAtMs),
            ) ?: MeshPeerEntity(
                peerId = peerId,
                displayName = qr.username,
                alias = null,
                transportType = if (qr.peerId == null) "PENDING" else "QR",
                publicKeyBytes = qr.publicKeyBytes,
                firstSeenAtMs = now,
                lastSeenAtMs = now,
                trustState = if (qr.peerId == null) "PENDING" else "UNKNOWN",
                isNearby = false,
                capabilities = null,
                contactState = if (qr.peerId == null) "PENDING" else "CONTACT",
                contactColor = meshContactColor(peerId),
                addedVia = "QR",
            ),
        )
    }

    suspend fun buildLocalQrPayload(): String {
        val prefs = preferencesRepository.observePreferences().first()
        return buildMeshContactQrPayload(
            username = prefs.meshDisplayName,
            peerId = prefs.meshLocalPeerId,
            publicKeyBytes = identityManager.publicKey,
        )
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
