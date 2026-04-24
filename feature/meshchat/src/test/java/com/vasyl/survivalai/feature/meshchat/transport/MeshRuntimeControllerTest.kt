package com.vasyl.survivalai.feature.meshchat.transport

import com.vasyl.survivalai.feature.meshchat.protocol.MeshEnvelope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Test

class MeshRuntimeControllerTest {
    @Test
    fun `starting runtime enables transport and scanning`() {
        val transport = RecordingTransportManager()
        val controller = MeshRuntimeController(transport)

        controller.start()

        assertEquals(1, transport.startRuntimeCalls)
        assertEquals(1, transport.resumeScanningCalls)
    }

    @Test
    fun `stopping runtime pauses scanning and stops transport`() {
        val transport = RecordingTransportManager()
        val controller = MeshRuntimeController(transport)

        controller.stop()

        assertEquals(1, transport.pauseScanningCalls)
        assertEquals(1, transport.stopRuntimeCalls)
    }
}

private class RecordingTransportManager : MeshTransportManager {
    override val availability: StateFlow<MeshTransportAvailability> =
        MutableStateFlow(MeshTransportAvailability.Ready(isScanning = false))
    override val events: Flow<MeshTransportEvent> = MutableSharedFlow()

    var startRuntimeCalls = 0
    var stopRuntimeCalls = 0
    var resumeScanningCalls = 0
    var pauseScanningCalls = 0

    override suspend fun send(peerId: String, envelope: MeshEnvelope): Result<Unit> = Result.success(Unit)

    override suspend fun broadcast(envelope: MeshEnvelope, excludingPeerIds: Set<String>): Result<Unit> =
        Result.success(Unit)

    override suspend fun publishToInternet(envelope: MeshEnvelope): Result<Unit> = Result.success(Unit)

    override fun startRuntime() {
        startRuntimeCalls += 1
    }

    override fun stopRuntime() {
        stopRuntimeCalls += 1
    }

    override fun registerThread(conversationType: String, threadKey: String) = Unit

    override fun clearRegisteredThreads() = Unit

    override fun resumeScanning() {
        resumeScanningCalls += 1
    }

    override fun pauseScanning() {
        pauseScanningCalls += 1
    }
}
