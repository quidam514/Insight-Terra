package com.vasyl.survivalai.app.home

import com.vasyl.survivalai.core.common.model.GpsTelemetry
import com.vasyl.survivalai.core.common.model.LocationSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeDeviceSummaryTest {

    private fun state(
        telemetry: GpsTelemetry = GpsTelemetry(),
        location: LocationSnapshot? = null,
        free: Long? = null,
        total: Long? = null,
    ) = buildHomeUiState(
        HomeSnapshot(
            nowMillis = NOW,
            telemetry = telemetry,
            currentLocation = location,
            freeStorageBytes = free,
            totalStorageBytes = total,
        ),
    )

    private val on = GpsTelemetry(permissionGranted = true, precisePermissionGranted = true, providerEnabled = true)
    private val fix = LocationSnapshot(45.5017, -73.5673, 8f, NOW - 30_000L)

    @Test
    fun locationShowsCoordinatesWhenKnown() {
        val summary = state(on, fix).location.summary
        assertTrue(summary, summary.contains("45.5017") && summary.contains("73.5673"))
        assertTrue(summary, summary.contains("°"))
    }

    @Test
    fun locationIsOffWithoutPermissionOrProvider() {
        assertEquals("Location off", state(GpsTelemetry()).location.summary)
        assertEquals("Location off", state(on.copy(providerEnabled = false)).location.summary)
        assertEquals("Location off", state(on.copy(permissionGranted = false)).location.summary)
    }

    @Test
    fun locationIsSearchingWhenOnWithoutAFix() {
        assertEquals("Searching", state(on).location.summary)
    }

    @Test
    fun freeStorageIsOnlyKnownWhenMeasured() {
        assertNull(state().freeStorageLabel)
        assertNotNull(state(free = 9_000_000_000L, total = 12_000_000_000L).freeStorageLabel)
    }

    @Test
    fun summaryOmitsUnknownValuesAndNeverUsesPlaceholders() {
        val items = deviceSummaryItems(HomeDeviceStatus(), state())
        assertEquals(listOf("location"), items.map { it.id })
        items.forEach {
            assertFalse(it.value, it.value.contains("--"))
            assertFalse(it.value, it.value.isBlank())
        }
    }

    @Test
    fun summaryListsTimeBatteryLocationAndStorageInOrder() {
        val items = deviceSummaryItems(
            HomeDeviceStatus(timeLabel = "09:41", batteryPercent = 87),
            state(on, fix, free = 9_000_000_000L, total = 12_000_000_000L),
        )
        assertEquals(listOf("time", "battery", "location", "storage"), items.map { it.id })
        assertEquals("09:41", items[0].value)
        assertEquals("87%", items[1].value)
        assertTrue(items[3].value.endsWith("free"))
    }

    @Test
    fun outOfRangeBatteryIsTreatedAsUnknown() {
        val items = deviceSummaryItems(HomeDeviceStatus(batteryPercent = -1), state())
        assertFalse(items.any { it.id == "battery" })
        assertFalse(deviceSummaryItems(HomeDeviceStatus(batteryPercent = 101), state()).any { it.id == "battery" })
    }

    @Test
    fun storageFractionUsesRealValuesOnly() {
        assertNull(state().storageUsedFraction)
        assertNull(state(free = 5L, total = 0L).storageUsedFraction)
        assertEquals(0.25f, state(free = 75L, total = 100L).storageUsedFraction!!, 0.001f)
    }

    @Test
    fun batteryPercentIsWholeAndBoundedOrUnknown() {
        assertEquals(87, batteryPercentOf(87, 100))
        assertEquals(50, batteryPercentOf(1, 2))
        assertNull(batteryPercentOf(-1, 100))
        assertNull(batteryPercentOf(50, 0))
    }

    companion object {
        private const val NOW = 1_777_777_700_000L
    }
}
