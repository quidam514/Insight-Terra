package com.vasyl.survivalai.feature.meshchat.transport

import com.vasyl.survivalai.feature.meshchat.protocol.MeshEnvelope
import com.vasyl.survivalai.feature.meshchat.transport.ble.BleMeshTransportManager
import com.vasyl.survivalai.feature.meshchat.transport.nostr.NostrInternetTransportManager
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.merge

@Singleton
class HybridMeshTransportManager @Inject constructor(
    private val bleTransportManager: BleMeshTransportManager,
    private val nostrTransportManager: NostrInternetTransportManager,
) : MeshTransportManager {
    override val availability: StateFlow<MeshTransportAvailability>
        get() = bleTransportManager.availability

    override val events: Flow<MeshTransportEvent> = merge(
        bleTransportManager.events,
        nostrTransportManager.events,
    )

    override suspend fun send(peerId: String, envelope: MeshEnvelope): Result<Unit> =
        when (envelope.transportScope) {
            "NOSTR" -> nostrTransportManager.send(peerId, envelope)
            else -> bleTransportManager.send(peerId, envelope)
        }

    override suspend fun broadcast(envelope: MeshEnvelope, excludingPeerIds: Set<String>): Result<Unit> =
        bleTransportManager.broadcast(envelope, excludingPeerIds)

    override suspend fun publishToInternet(envelope: MeshEnvelope): Result<Unit> =
        nostrTransportManager.publishToInternet(envelope)

    override fun startRuntime() {
        bleTransportManager.startRuntime()
        nostrTransportManager.startRuntime()
    }

    override fun stopRuntime() {
        bleTransportManager.stopRuntime()
        nostrTransportManager.stopRuntime()
    }

    override fun registerThread(conversationType: String, threadKey: String) {
        bleTransportManager.registerThread(conversationType, threadKey)
        nostrTransportManager.registerThread(conversationType, threadKey)
    }

    override fun clearRegisteredThreads() {
        bleTransportManager.clearRegisteredThreads()
        nostrTransportManager.clearRegisteredThreads()
    }

    override fun resumeScanning() {
        bleTransportManager.resumeScanning()
        nostrTransportManager.resumeScanning()
    }

    override fun pauseScanning() {
        bleTransportManager.pauseScanning()
        nostrTransportManager.pauseScanning()
    }
}
