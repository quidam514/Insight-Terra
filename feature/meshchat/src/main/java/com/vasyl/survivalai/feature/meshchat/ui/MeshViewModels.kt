package com.vasyl.survivalai.feature.meshchat.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vasyl.survivalai.feature.meshchat.MeshRoutes
import com.vasyl.survivalai.feature.meshchat.data.MeshConversationSummary
import com.vasyl.survivalai.feature.meshchat.data.MeshContactSummary
import com.vasyl.survivalai.feature.meshchat.data.MeshMessageSummary
import com.vasyl.survivalai.feature.meshchat.data.MeshPeerSummary
import com.vasyl.survivalai.feature.meshchat.data.MeshPresentationRepository
import com.vasyl.survivalai.feature.meshchat.data.MeshSettingsSummary
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportAvailability
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MeshChatUiState(
    val conversations: List<MeshConversationSummary> = emptyList(),
    val contacts: List<MeshContactSummary> = emptyList(),
    val nearbyPeers: List<MeshPeerSummary> = emptyList(),
    val availability: MeshTransportAvailability = MeshTransportAvailability.Unsupported,
    val localQrPayload: String = "",
    val message: String? = null,
)

data class MeshConversationUiState(
    val title: String = "Insight Mesh",
    val peerNearby: Boolean = false,
    val contactCount: Int = 0,
    val conversationType: String = "DIRECT",
    val transportType: String? = null,
    val messages: List<MeshMessageSummary> = emptyList(),
    val availability: MeshTransportAvailability = MeshTransportAvailability.Unsupported,
)

data class NearbyPeersUiState(
    val peers: List<MeshPeerSummary> = emptyList(),
    val availability: MeshTransportAvailability = MeshTransportAvailability.Unsupported,
)

data class MeshSettingsUiState(
    val settings: MeshSettingsSummary = MeshSettingsSummary("", "", true, true, false, false, 30),
    val nearbyPeerCount: Int = 0,
    val availability: MeshTransportAvailability = MeshTransportAvailability.Unsupported,
)

@HiltViewModel
class MeshChatViewModel @Inject constructor(
    private val repository: MeshPresentationRepository,
) : ViewModel() {
    private val message = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    private val qrPayload = kotlinx.coroutines.flow.MutableStateFlow("")

    private data class MeshPrimaryState(
        val conversations: List<MeshConversationSummary>,
        val contacts: List<MeshContactSummary>,
        val nearbyPeers: List<MeshPeerSummary>,
        val availability: MeshTransportAvailability,
    )

    private val primaryState = combine(
        repository.observeConversations(),
        repository.observeContacts(),
        repository.observeNearbyPeers(),
        repository.observeAvailability(),
    ) { conversations, contacts, nearbyPeers, availability ->
        MeshPrimaryState(conversations, contacts, nearbyPeers, availability)
    }

    val uiState: StateFlow<MeshChatUiState> = combine(
        primaryState,
        qrPayload,
        message,
    ) { primary, localQrPayload, message ->
        MeshChatUiState(
            conversations = primary.conversations,
            contacts = primary.contacts,
            nearbyPeers = primary.nearbyPeers,
            availability = primary.availability,
            localQrPayload = localQrPayload,
            message = message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MeshChatUiState())

    init {
        refreshQrPayload()
    }

    fun resumeScanning() = repository.resumeScanning()

    fun pauseScanning() = repository.pauseScanning()

    fun ensureChannelConversation(channelKey: String, onReady: (String) -> Unit) {
        viewModelScope.launch {
            val normalizedKey = channelKey.trim().trimStart('#')
            if (normalizedKey.isNotEmpty()) {
                onReady(repository.ensureChannelConversation(normalizedKey, "#$normalizedKey"))
            }
        }
    }

    fun ensureLocationConversation(geohash: String, onReady: (String) -> Unit) {
        viewModelScope.launch {
            val normalizedGeohash = geohash.trim().lowercase()
            if (normalizedGeohash.isNotEmpty()) {
                onReady(
                    repository.ensureLocationConversation(
                        geohash = normalizedGeohash,
                        displayLabel = "block #$normalizedGeohash",
                    ),
                )
            }
        }
    }

    fun ensureConversation(peerId: String, onReady: (String) -> Unit) {
        viewModelScope.launch {
            onReady(repository.ensureConversation(peerId))
        }
    }

    fun addContactFromPeer(peerId: String) {
        viewModelScope.launch {
            message.value = repository.addContactFromPeer(peerId).fold(
                onSuccess = { "Contact added." },
                onFailure = { it.message ?: "Unable to add contact." },
            )
        }
    }

    fun addContactByUsername(username: String) {
        viewModelScope.launch {
            message.value = repository.addContactByUsername(username).fold(
                onSuccess = { "Contact saved." },
                onFailure = { it.message ?: "Unable to add contact." },
            )
        }
    }

    fun addContactFromQr(payload: String) {
        viewModelScope.launch {
            message.value = repository.addContactFromQr(payload).fold(
                onSuccess = { "QR contact saved." },
                onFailure = { it.message ?: "QR code is not a valid Insight Mesh contact." },
            )
        }
    }

    fun refreshQrPayload() {
        viewModelScope.launch {
            qrPayload.value = runCatching { repository.buildLocalQrPayload() }.getOrDefault("")
        }
    }

    fun dismissMessage() {
        message.value = null
    }

    fun reportCameraPermissionDenied() {
        message.value = "Camera permission is required to scan Insight Mesh QR codes."
    }
}

@HiltViewModel
class NearbyPeersViewModel @Inject constructor(
    private val repository: MeshPresentationRepository,
) : ViewModel() {
    val uiState: StateFlow<NearbyPeersUiState> = combine(
        repository.observeNearbyPeers(),
        repository.observeAvailability(),
    ) { peers, availability ->
        NearbyPeersUiState(peers = peers, availability = availability)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NearbyPeersUiState())

    fun resumeScanning() = repository.resumeScanning()

    fun pauseScanning() = repository.pauseScanning()

    fun ensureConversation(peerId: String, onReady: (String) -> Unit) {
        viewModelScope.launch {
            onReady(repository.ensureConversation(peerId))
        }
    }
}

@HiltViewModel
class MeshConversationViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: MeshPresentationRepository,
) : ViewModel() {
    private val conversationId: String = checkNotNull(savedStateHandle[MeshRoutes.conversationArgument])

    init {
        viewModelScope.launch {
            repository.markConversationRead(conversationId)
        }
    }

    val uiState: StateFlow<MeshConversationUiState> = combine(
        repository.observeConversations(),
        repository.observeContacts(),
        repository.observeMessages(conversationId),
        repository.observeAvailability(),
    ) { conversations, contacts, messages, availability ->
        val summary = conversations.firstOrNull { it.conversationId == conversationId }
        MeshConversationUiState(
            title = summary?.title ?: "Insight Mesh",
            peerNearby = summary?.isNearby == true,
            contactCount = contacts.count { !it.isPending },
            conversationType = summary?.conversationType ?: "DIRECT",
            transportType = summary?.transportType,
            messages = messages,
            availability = availability,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MeshConversationUiState())

    fun send(body: String) {
        viewModelScope.launch {
            repository.sendMessage(conversationId, body)
        }
    }

    fun setVisible(visible: Boolean) {
        repository.setConversationVisible(conversationId, visible)
        if (visible) {
            viewModelScope.launch { repository.markConversationRead(conversationId) }
        }
    }

    fun resumeScanning() = repository.resumeScanning()

    fun pauseScanning() = repository.pauseScanning()
}

@HiltViewModel
class MeshSettingsViewModel @Inject constructor(
    private val repository: MeshPresentationRepository,
) : ViewModel() {
    val uiState: StateFlow<MeshSettingsUiState> = combine(
        repository.observeSettings(),
        repository.observeNearbyPeers(),
        repository.observeAvailability(),
    ) { settings, nearbyPeers, availability ->
        MeshSettingsUiState(
            settings = settings,
            nearbyPeerCount = nearbyPeers.size,
            availability = availability,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MeshSettingsUiState())

    fun updateDisplayName(value: String) {
        viewModelScope.launch { repository.updateDisplayName(value) }
    }

    fun setScanningEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.updateScanningEnabled(enabled) }
    }

    fun setDiscoverableEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.updateDiscoverableEnabled(enabled) }
    }

    fun setLocationSharingEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.updateLocationSharingEnabled(enabled) }
    }

    fun setPathTrackingEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.updatePathTrackingEnabled(enabled) }
    }

    fun resetCurrentPath() {
        viewModelScope.launch { repository.resetCurrentPath() }
    }

    fun resumeScanning() = repository.resumeScanning()

    fun pauseScanning() = repository.pauseScanning()

    fun clearAllData() {
        viewModelScope.launch { repository.clearAllData() }
    }
}
