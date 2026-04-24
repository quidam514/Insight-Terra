package com.vasyl.survivalai.feature.onboarding

import androidx.work.workDataOf
import org.junit.Assert.assertEquals
import org.junit.Test

class OnboardingWorkerProgressMappingTest {

    @Test
    fun `worker progress payload maps to downloading snapshot`() {
        val snapshot = workDataOf(
            KEY_STAGE to PackProvisionStage.Downloading.name,
            KEY_DOWNLOADED_BYTES to 256L,
            KEY_TOTAL_BYTES to 1024L,
        ).toPackProvisionSnapshot()

        assertEquals(PackProvisionStage.Downloading, snapshot.stage)
        assertEquals(256L, snapshot.downloadedBytes)
        assertEquals(1024L, snapshot.totalBytes)
        assertEquals(0.25f, snapshot.progress, 0.0001f)
    }

    @Test
    fun `worker failure payload maps to failed snapshot`() {
        val snapshot = workDataOf(
            KEY_STAGE to PackProvisionStage.Failed.name,
            KEY_MESSAGE to "Checksum mismatch",
        ).toPackProvisionSnapshot()

        assertEquals(PackProvisionStage.Failed, snapshot.stage)
        assertEquals("Checksum mismatch", snapshot.message)
    }
}
