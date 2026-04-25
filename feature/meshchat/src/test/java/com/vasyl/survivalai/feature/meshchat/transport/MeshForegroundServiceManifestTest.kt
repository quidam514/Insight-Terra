package com.vasyl.survivalai.feature.meshchat.transport

import android.Manifest
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.RobolectricTestRunner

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
}
