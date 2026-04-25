package com.vasyl.survivalai.feature.meshchat.transport

import com.vasyl.survivalai.feature.meshchat.protocol.MeshEnvelope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

sealed interface MeshTransportAvailability {
    data class Ready(val isScanning: Boolean) : MeshTransportAvailability
    data object Unsupported : MeshTransportAvailability
    data object BluetoothDisabled : MeshTransportAvailability
    data class PermissionRequired(val permissions: List<String>) : MeshTransportAvailability
    data class Error(val message: String) : MeshTransportAvailability
}

sealed interface MeshTransportEvent {
    data class PeerObserved(
        val peerId: String,
        val transportType: String,
        val displayName: String? = null,
        val isNearby: Boolean = true,
        val rssi: Int? = null,
    ) : MeshTransportEvent

    data class PeerLost(
        val peerId: String,
    ) : MeshTransportEvent

    data class EnvelopeReceived(
        val peerId: String,
        val transportType: String,
        val envelope: MeshEnvelope,
    ) : MeshTransportEvent

    data class AckReceived(
        val messageId: String,
    ) : MeshTransportEvent
}

interface MeshTransportManager {
    val availability: StateFlow<MeshTransportAvailability>
    val events: Flow<MeshTransportEvent>

    suspend fun send(peerId: String, envelope: MeshEnvelope): Result<Unit>
    suspend fun broadcast(envelope: MeshEnvelope, excludingPeerIds: Set<String> = emptySet()): Result<Unit>
    suspend fun publishToInternet(envelope: MeshEnvelope): Result<Unit>

    fun startRuntime()

    fun stopRuntime()

    fun registerThread(conversationType: String, threadKey: String)

    fun clearRegisteredThreads()

    fun resumeScanning()

    fun pauseScanning()
}
