package com.vasyl.survivalai.feature.meshchat.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vasyl.survivalai.feature.meshchat.MeshRoutes
import com.vasyl.survivalai.feature.meshchat.data.MeshConversationSummary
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
    val availability: MeshTransportAvailability = MeshTransportAvailability.Unsupported,
)

data class MeshConversationUiState(
    val title: String = "Insight Mesh",
    val peerNearby: Boolean = false,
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
    val settings: MeshSettingsSummary = MeshSettingsSummary("", "", true, true, 30),
    val nearbyPeerCount: Int = 0,
    val availability: MeshTransportAvailability = MeshTransportAvailability.Unsupported,
)

@HiltViewModel
class MeshChatViewModel @Inject constructor(
    private val repository: MeshPresentationRepository,
) : ViewModel() {
    val uiState: StateFlow<MeshChatUiState> = combine(
        repository.observeConversations(),
        repository.observeAvailability(),
    ) { conversations, availability ->
        MeshChatUiState(
            conversations = conversations,
            availability = availability,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MeshChatUiState())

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
        repository.observeMessages(conversationId),
        repository.observeAvailability(),
    ) { conversations, messages, availability ->
        val summary = conversations.firstOrNull { it.conversationId == conversationId }
        MeshConversationUiState(
            title = summary?.title ?: "Insight Mesh",
            peerNearby = summary?.isNearby == true,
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

    fun resumeScanning() = repository.resumeScanning()

    fun pauseScanning() = repository.pauseScanning()

    fun clearAllData() {
        viewModelScope.launch { repository.clearAllData() }
    }
}
