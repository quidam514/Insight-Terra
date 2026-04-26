package com.vasyl.survivalai.feature.maps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocationComponentEnablementPolicyTest {
    @Test
    fun `returns null when permission missing and component is not activated`() {
        val enabledState = resolveLocationComponentEnabledState(
            hasLocationPermission = false,
            isLocationComponentActivated = false,
        )

        assertNull(enabledState)
    }

    @Test
    fun `returns false when permission missing and component is activated`() {
        val enabledState = resolveLocationComponentEnabledState(
            hasLocationPermission = false,
            isLocationComponentActivated = true,
        )

        assertEquals(false, enabledState)
    }

    @Test
    fun `returns true when permission is granted and component is not activated`() {
        val enabledState = resolveLocationComponentEnabledState(
            hasLocationPermission = true,
            isLocationComponentActivated = false,
        )

        assertEquals(true, enabledState)
    }

    @Test
    fun `returns true when permission is granted and component is activated`() {
        val enabledState = resolveLocationComponentEnabledState(
            hasLocationPermission = true,
            isLocationComponentActivated = true,
        )

        assertEquals(true, enabledState)
    }

    @Test
    fun `permission granted after style load requests activation before enabling`() {
        val action = resolveLocationComponentAction(
            hasLocationPermission = true,
            isLocationComponentActivated = false,
        )

        assertEquals(LocationComponentAction.ActivateAndEnable, action)
    }
}
