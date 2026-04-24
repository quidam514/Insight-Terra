package com.vasyl.survivalai.feature.meshchat.transport

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MeshRuntimeController @Inject constructor(
    private val transportManager: MeshTransportManager,
) {
    fun start() {
        transportManager.startRuntime()
        transportManager.resumeScanning()
    }

    fun stop() {
        transportManager.pauseScanning()
        transportManager.stopRuntime()
    }
}
