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
    private val debugLocalTransportManager: DebugLocalMeshTransportManager,
) : MeshTransportManager {
    override val availability: StateFlow<MeshTransportAvailability>
        get() = if (debugLocalTransportManager.isEnabled) {
            debugLocalTransportManager.availability
        } else {
            bleTransportManager.availability
        }

    override val events: Flow<MeshTransportEvent> = merge(
        bleTransportManager.events,
        nostrTransportManager.events,
        debugLocalTransportManager.events,
    )

    override suspend fun send(peerId: String, envelope: MeshEnvelope): Result<Unit> =
        when (envelope.transportScope) {
            DebugLocalMeshTransportManager.transportScope -> debugLocalTransportManager.send(peerId, envelope)
            "NOSTR" -> nostrTransportManager.send(peerId, envelope)
            else -> bleTransportManager.send(peerId, envelope)
        }

    override suspend fun broadcast(envelope: MeshEnvelope, excludingPeerIds: Set<String>): Result<Unit> {
        val debugResult = if (debugLocalTransportManager.isEnabled) {
            debugLocalTransportManager.broadcast(envelope, excludingPeerIds)
        } else {
            Result.failure(IllegalStateException("Debug local mesh transport is disabled."))
        }
        val bleResult = bleTransportManager.broadcast(envelope, excludingPeerIds)
        return when {
            debugResult.isSuccess -> debugResult
            bleResult.isSuccess -> bleResult
            else -> bleResult
        }
    }

    override suspend fun publishToInternet(envelope: MeshEnvelope): Result<Unit> =
        nostrTransportManager.publishToInternet(envelope)

    override fun startRuntime() {
        bleTransportManager.startRuntime()
        nostrTransportManager.startRuntime()
        debugLocalTransportManager.startRuntime()
    }

    override fun stopRuntime() {
        bleTransportManager.stopRuntime()
        nostrTransportManager.stopRuntime()
        debugLocalTransportManager.stopRuntime()
    }

    override fun registerThread(conversationType: String, threadKey: String) {
        bleTransportManager.registerThread(conversationType, threadKey)
        nostrTransportManager.registerThread(conversationType, threadKey)
        debugLocalTransportManager.registerThread(conversationType, threadKey)
    }

    override fun clearRegisteredThreads() {
        bleTransportManager.clearRegisteredThreads()
        nostrTransportManager.clearRegisteredThreads()
        debugLocalTransportManager.clearRegisteredThreads()
    }

    override fun resumeScanning() {
        bleTransportManager.resumeScanning()
        nostrTransportManager.resumeScanning()
        debugLocalTransportManager.resumeScanning()
    }

    override fun pauseScanning() {
        bleTransportManager.pauseScanning()
        nostrTransportManager.pauseScanning()
        debugLocalTransportManager.pauseScanning()
    }
}
