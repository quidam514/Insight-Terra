package com.vasyl.survivalai.feature.meshchat.transport

import android.Manifest
import android.content.pm.ServiceInfo
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class MeshForegroundServiceManifestTest {
    @Test
    fun manifestDeclaresDataSyncForegroundServicePermission() {
        val context = RuntimeEnvironment.getApplication()
        val packageInfo = context
            .packageManager
            .getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_PERMISSIONS)

        assertTrue(
            packageInfo.requestedPermissions.orEmpty().contains(Manifest.permission.FOREGROUND_SERVICE_DATA_SYNC),
        )
    }

    @Test
    fun manifestDeclaresNotificationPermissionForIncomingMeshMessages() {
        val context = RuntimeEnvironment.getApplication()
        val packageInfo = context
            .packageManager
            .getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_PERMISSIONS)

        assertTrue(
            packageInfo.requestedPermissions.orEmpty().contains(Manifest.permission.POST_NOTIFICATIONS),
        )
    }

    @Test
    fun manifestDeclaresFineLocationPermissionForPreAndroid12BleScanning() {
        val context = RuntimeEnvironment.getApplication()
        val packageInfo = context
            .packageManager
            .getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_PERMISSIONS)

        assertTrue(
            packageInfo.requestedPermissions.orEmpty().contains(Manifest.permission.ACCESS_FINE_LOCATION),
        )
    }

    @Test
    fun notificationChannelsSeparateRuntimeFromIncomingMessages() {
        assertTrue(MeshNotificationChannels.runtimeChannelId != MeshNotificationChannels.messagesChannelId)
    }

    @Test
    @Config(sdk = [34])
    fun runtimeForegroundServiceTypeUsesDataSyncOnlyForColdStartSafetyOnAndroid14() {
        assertTrue(
            MeshForegroundServiceTypes.runtimeType and ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC != 0,
        )
        assertTrue(
            MeshForegroundServiceTypes.runtimeType and ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE == 0,
        )
    }
}
