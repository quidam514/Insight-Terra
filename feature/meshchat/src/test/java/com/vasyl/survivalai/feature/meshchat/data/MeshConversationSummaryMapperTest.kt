package com.vasyl.survivalai.feature.meshchat.data

import com.vasyl.survivalai.core.data.db.entity.MeshConversationEntity
import com.vasyl.survivalai.core.data.db.entity.MeshPeerEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MeshConversationSummaryMapperTest {

    @Test
    fun `direct conversation prefers peer alias and live transport`() {
        val conversation = MeshConversationEntity(
            conversationId = "mesh-peer-alpha",
            peerId = "peer-alpha",
            conversationType = "DIRECT",
            displayLabel = "fallback",
            transportHint = "BLE",
            securityMode = "PLAINTEXT",
            createdAtMs = 1L,
            updatedAtMs = 2L,
            unreadCount = 4,
            lastMessagePreview = "hello",
            lastMessageAtMs = 2L,
        )
        val peer = MeshPeerEntity(
            peerId = "peer-alpha",
            displayName = "Alpha",
            alias = "Scout Alpha",
            transportType = "BLE",
            publicKeyBytes = null,
            firstSeenAtMs = 1L,
            lastSeenAtMs = 2L,
            trustState = "UNKNOWN",
            isNearby = true,
            capabilities = null,
        )

        val summary = conversation.toSummary(peer)

        assertEquals("Scout Alpha", summary.title)
        assertEquals("BLE", summary.transportType)
        assertEquals("DIRECT", summary.conversationType)
        assertTrue(summary.isNearby)
    }

    @Test
    fun `channel conversation uses stored label and hint when no peer exists`() {
        val conversation = MeshConversationEntity(
            conversationId = "mesh-channel-ops",
            peerId = null,
            conversationType = "CHANNEL",
            threadKey = "ops",
            displayLabel = "#ops",
            transportHint = "HYBRID",
            securityMode = "ENCRYPTED",
            createdAtMs = 1L,
            updatedAtMs = 2L,
            unreadCount = 1,
            lastMessagePreview = "mesh up",
            lastMessageAtMs = 2L,
        )

        val summary = conversation.toSummary(peer = null)

        assertEquals("#ops", summary.title)
        assertEquals("HYBRID", summary.transportType)
        assertEquals("CHANNEL", summary.conversationType)
        assertEquals("ops", summary.threadKey)
        assertFalse(summary.isNearby)
    }
}
