package com.vasyl.survivalai.feature.meshchat.ui

import org.junit.Assert.assertEquals
import com.vasyl.survivalai.feature.meshchat.data.MeshContactSummary
import org.junit.Test

class MeshVisualRulesTest {

    @Test
    fun `mesh minimalist palette uses requested values`() {
        assertEquals(0xFF0E1117, MeshMinimalPalette.backgroundValue)
        assertEquals(0xFF161B22, MeshMinimalPalette.surfaceValue)
        assertEquals(0xFF1C2330, MeshMinimalPalette.surfaceRaisedValue)
        assertEquals(0xFF00E5A0, MeshMinimalPalette.accentValue)
        assertEquals(0xFFE6EDF3, MeshMinimalPalette.textPrimaryValue)
        assertEquals(0xFF7D8590, MeshMinimalPalette.textMutedValue)
        assertEquals(0xFFF85149, MeshMinimalPalette.dangerValue)
        assertEquals(0xFFD29922, MeshMinimalPalette.warningValue)
    }

    @Test
    fun `contact metadata is split into individual chips`() {
        val contact = MeshContactSummary(
            peerId = "peer-alpha-123456789",
            username = "mesha",
            displayLabel = "MeshA",
            lastSeenAtMs = 1L,
            signalQuality = "Unknown",
            signalRssi = null,
            isNearby = true,
            isPending = false,
            locationSharingEnabled = false,
            pathTrackingEnabled = false,
            hasLastKnownLocation = false,
            addedVia = "QR",
            color = "#00E5A0",
        )

        assertEquals(
            listOf("In reach", "Signal Unknown", "Path off", "Loc off"),
            contactStatusChips(contact).map(MeshStatusChipModel::label),
        )
    }
}
