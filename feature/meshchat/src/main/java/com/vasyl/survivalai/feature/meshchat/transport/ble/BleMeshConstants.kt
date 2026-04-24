package com.vasyl.survivalai.feature.meshchat.transport.ble

import java.util.UUID

object BleMeshConstants {
    val serviceUuid: UUID = UUID.fromString("1dd2ee60-95a6-4bf0-8a87-cd0374d6d601")
    val inboundCharacteristicUuid: UUID = UUID.fromString("1dd2ee60-95a6-4bf0-8a87-cd0374d6d602")
    val identityCharacteristicUuid: UUID = UUID.fromString("1dd2ee60-95a6-4bf0-8a87-cd0374d6d603")
    val ackCharacteristicUuid: UUID = UUID.fromString("1dd2ee60-95a6-4bf0-8a87-cd0374d6d604")
    const val maxChunkPayloadBytes: Int = 180
}
