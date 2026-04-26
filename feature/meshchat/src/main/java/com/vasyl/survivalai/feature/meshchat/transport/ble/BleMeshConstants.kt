package com.vasyl.survivalai.feature.meshchat.transport.ble

import java.util.UUID

object BleMeshConstants {
    val serviceUuid: UUID = UUID.fromString("1dd2ee60-95a6-4bf0-8a87-cd0374d6d601")
    val inboundCharacteristicUuid: UUID = UUID.fromString("1dd2ee60-95a6-4bf0-8a87-cd0374d6d602")
    val identityCharacteristicUuid: UUID = UUID.fromString("1dd2ee60-95a6-4bf0-8a87-cd0374d6d603")
    val ackCharacteristicUuid: UUID = UUID.fromString("1dd2ee60-95a6-4bf0-8a87-cd0374d6d604")
    const val maxChunkPayloadBytes: Int = 180
    const val maxChunkCount: Int = 255
    const val maxEnvelopeBytes: Int = 32 * 1024
    const val maxActiveReassemblies: Int = 64
    const val reassemblyTimeoutMs: Long = 30_000L
    const val gattOperationTimeoutMs: Long = 15_000L
}
