package com.vasyl.survivalai.feature.onboarding

import android.Manifest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingPermissionLogicTest {
    @Test
    fun permissionChecklistSeparatesRequiredAndOptionalRows() {
        val rows = buildPermissionChecklist(
            sdkInt = 34,
            grantedPermissions = emptySet(),
            shouldShowRationale = emptySet(),
        )

        assertEquals(listOf("Location", "Camera", "Notifications", "Nearby devices", "Offline content"), rows.map { it.label })
        assertTrue(rows.single { it.label == "Location" }.required)
        assertFalse(rows.single { it.label == "Camera" }.required)
        assertFalse(rows.single { it.label == "Notifications" }.required)
        assertFalse(rows.single { it.label == "Nearby devices" }.required)
        assertFalse(rows.single { it.label == "Offline content" }.required)
    }

    @Test
    fun permissionChecklistMarksGrantedRuntimePermissionsReady() {
        val rows = buildPermissionChecklist(
            sdkInt = 34,
            grantedPermissions = setOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.CAMERA,
                Manifest.permission.POST_NOTIFICATIONS,
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE,
            ),
            shouldShowRationale = emptySet(),
        )

        assertTrue(rows.filter { it.runtimePermissions.isNotEmpty() }.all { it.status == OnboardingPermissionStatus.Ready })
    }

    @Test
    fun runtimePermissionRequestExcludesAlreadyGrantedAndInformationalRows() {
        val rows = buildPermissionChecklist(
            sdkInt = 33,
            grantedPermissions = setOf(Manifest.permission.CAMERA),
            shouldShowRationale = emptySet(),
        )

        val request = rows.runtimePermissionRequest()

        assertFalse(request.contains(Manifest.permission.CAMERA))
        assertTrue(request.contains(Manifest.permission.ACCESS_FINE_LOCATION))
        assertTrue(request.contains(Manifest.permission.ACCESS_COARSE_LOCATION))
        assertTrue(request.contains(Manifest.permission.POST_NOTIFICATIONS))
    }

    @Test
    fun primaryPermissionRequestStopsAfterRequiredLocationIsGranted() {
        val rows = buildPermissionChecklist(
            sdkInt = 34,
            grantedPermissions = setOf(Manifest.permission.ACCESS_COARSE_LOCATION),
            shouldShowRationale = emptySet(),
        )

        assertArrayEquals(emptyArray(), rows.primaryRuntimePermissionRequest())
        assertFalse(rows.hasPrimaryPermissionAction())
    }

    @Test
    fun primaryPermissionRequestKeepsRequiredRowsWhenLocationNeedsSettings() {
        val rows = buildPermissionChecklist(
            sdkInt = 34,
            grantedPermissions = emptySet(),
            shouldShowRationale = emptySet(),
            hasRequestedPermissions = true,
        )

        assertArrayEquals(emptyArray(), rows.primaryRuntimePermissionRequest())
        assertTrue(rows.hasPrimaryPermissionAction())
    }
}
