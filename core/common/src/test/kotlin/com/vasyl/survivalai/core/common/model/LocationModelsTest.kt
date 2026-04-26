package com.vasyl.survivalai.core.common.model

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LocationModelsTest {
    @Test
    fun `telemetry snapshot rejects invalid coordinates`() {
        assertNull(
            GpsTelemetry(
                latitude = 91.0,
                longitude = -123.1207,
                lastFixEpochMillis = 1_000L,
            ).toLocationSnapshotOrNull(),
        )
        assertNull(
            GpsTelemetry(
                latitude = Double.NaN,
                longitude = -123.1207,
                lastFixEpochMillis = 1_000L,
            ).toLocationSnapshotOrNull(),
        )
    }

    @Test
    fun `telemetry snapshot rejects invalid fix metadata`() {
        assertNull(
            GpsTelemetry(
                latitude = 49.2827,
                longitude = -123.1207,
                accuracyMeters = -1f,
                lastFixEpochMillis = 1_000L,
            ).toLocationSnapshotOrNull(),
        )
        assertNull(
            GpsTelemetry(
                latitude = 49.2827,
                longitude = -123.1207,
                altitudeMeters = Double.POSITIVE_INFINITY,
                lastFixEpochMillis = 1_000L,
            ).toLocationSnapshotOrNull(),
        )
        assertNull(
            GpsTelemetry(
                latitude = 49.2827,
                longitude = -123.1207,
                lastFixEpochMillis = 0L,
            ).toLocationSnapshotOrNull(),
        )
    }

    @Test
    fun `telemetry snapshot accepts valid fix`() {
        assertNotNull(
            GpsTelemetry(
                latitude = 49.2827,
                longitude = -123.1207,
                accuracyMeters = 4.5f,
                altitudeMeters = 70.0,
                lastFixEpochMillis = 1_000L,
            ).toLocationSnapshotOrNull(),
        )
    }
}
